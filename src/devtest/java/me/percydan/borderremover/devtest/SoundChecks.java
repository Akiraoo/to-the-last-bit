package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import com.mojang.blaze3d.audio.Channel;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;

/** 真的播放聲音，讀 OpenAL 裡音源相對於聽者的位置，拿原點附近和遠處比。 */
final class SoundChecks {
    private static final Vec3[] OFFSETS = {new Vec3(6, 0, 0), new Vec3(0, 0, -6), new Vec3(-4, 1, 5)};

    private SoundChecks() {
    }

    static void run(String world, long seed, String spots) {
        createWorld(world, seed);
        command("worldborder set " + Long.getLong("borderremover.devtest.border", 500_000_000L));
        Vec3[][] first = null;
        for (String spot : spots.split(",")) {
            int x = Integer.parseInt(spot);
            BorderChecks.teleport("sound " + x, x, x);
            BorderChecks.platform(x, x, 10);
            command("tp @s " + x + " 200 " + x + " 0 0");
            fly(false);
            sleep(4000);
            Vec3[][] heard = {listen(x, 0), listen(x, 1), listen(x, 2), broadcast(x)};
            command("fill " + (x - 9) + " 200 " + (x - 9) + " " + (x + 9) + " 207 " + (x + 9) + " minecraft:air");
            if (first == null) {
                first = heard;
            }
            String[] kinds = {"open air", "behind walls", "over a wall under a roof", "sent by the server"};
            for (int kind = 0; kind < kinds.length; kind++) {
                double worst = 0;
                StringBuilder detail = new StringBuilder();
                for (int i = 0; i < OFFSETS.length; i++) {
                    Vec3 here = heard[kind][i];
                    Vec3 reference = first[kind][i];
                    detail.append(here == null ? "not played" : String.format("(%.2f %.2f %.2f)", here.x, here.y, here.z)).append(' ');
                    worst = Math.max(worst, here == null || reference == null ? 1.0E9 : here.distanceTo(reference));
                }
                check("sounds at " + x + ", " + kinds[kind], worst < 1.5, "relative to the ear " + detail + "| differs from near the origin by " + String.format("%.2f", worst));
            }
        }
    }

    private static Vec3[] listen(int x, int scene) {
        command("fill " + (x - 9) + " 200 " + (x - 9) + " " + (x + 9) + " 207 " + (x + 9) + " minecraft:air");
        if (scene == 1) {
            command("fill " + (x - 3) + " 200 " + (x - 3) + " " + (x + 3) + " 203 " + (x + 3) + " minecraft:stone outline");
            command("fill " + (x - 2) + " 200 " + (x - 2) + " " + (x + 2) + " 202 " + (x + 2) + " minecraft:air");
        } else if (scene == 2) {
            // 只圍四面、不封頂，上方有天花板：聲音繞過牆頂傳過來，Sound Physics 會把音源往上移
            command("fill " + (x - 3) + " 200 " + (x - 3) + " " + (x + 3) + " 202 " + (x + 3) + " minecraft:stone");
            command("fill " + (x - 2) + " 200 " + (x - 2) + " " + (x + 2) + " 202 " + (x + 2) + " minecraft:air");
            command("fill " + (x - 9) + " 207 " + (x - 9) + " " + (x + 9) + " 207 " + (x + 9) + " minecraft:stone");
        }
        sleep(1500);
        Vec3[] heard = new Vec3[OFFSETS.length];
        for (int i = 0; i < OFFSETS.length; i++) {
            Vec3 offset = OFFSETS[i];
            SoundInstance sound = client(() -> {
                Vec3 ear = MC.gameRenderer.getMainCamera().getPosition().add(offset);
                SoundInstance instance = new SimpleSoundInstance(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1, 1, RandomSource.create(1L), ear.x, ear.y, ear.z);
                MC.getSoundManager().play(instance);
                return instance;
            });
            heard[i] = position(sound);
        }
        return heard;
    }

    /** 由伺服器送出的音效，也就是別的生物、門、箱子等大部分聲音。 */
    private static Vec3[] broadcast(int x) {
        Vec3[] heard = new Vec3[OFFSETS.length];
        for (int i = 0; i < OFFSETS.length; i++) {
            Vec3 offset = OFFSETS[i];
            java.util.concurrent.atomic.AtomicReference<SoundInstance> caught = new java.util.concurrent.atomic.AtomicReference<>();
            net.minecraft.client.sounds.SoundEventListener listener = (sound, weighed, range) -> {
                if (sound.getLocation().getPath().contains("bell")) {
                    caught.set(sound);
                }
            };
            clientRun(() -> MC.getSoundManager().addListener(listener));
            Vec3 ear = client(() -> MC.gameRenderer.getMainCamera().getPosition());
            server(() -> {
                serverLevel().playSound(null, ear.x + offset.x, ear.y + offset.y, ear.z + offset.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1, 1);
                return null;
            });
            for (int wait = 0; wait < 40 && caught.get() == null; wait++) {
                sleep(50);
            }
            clientRun(() -> MC.getSoundManager().removeListener(listener));
            heard[i] = caught.get() == null ? null : position(caught.get());
        }
        return heard;
    }

    /** 音源相對於聽者的位置；兩秒內都沒有開始播放就是 null。 */
    static Vec3 position(SoundInstance sound) {
        for (int i = 0; i < 20; i++) {
            sleep(100);
            Vec3 position = positionNow(sound);
            if (position != null) {
                return position;
            }
        }
        return null;
    }

    private static Vec3 positionNow(SoundInstance sound) {
        try {
            Object engine = field(SoundManager.class, "soundEngine").get(MC.getSoundManager());
            @SuppressWarnings("unchecked")
            Map<SoundInstance, ChannelAccess.ChannelHandle> channels = (Map<SoundInstance, ChannelAccess.ChannelHandle>) field(SoundEngine.class, "instanceToChannel").get(engine);
            ChannelAccess.ChannelHandle handle = client(() -> channels.get(sound));
            if (handle == null) {
                return null;
            }
            Field source = field(Channel.class, "source");
            CompletableFuture<Vec3> result = new CompletableFuture<>();
            handle.execute(channel -> {
                try {
                    if (AL10.alGetSourcei(source.getInt(channel), AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                        result.complete(null);
                        return;
                    }
                    float[] a = new float[3];
                    float[] b = new float[3];
                    AL10.alGetSourcefv(source.getInt(channel), AL10.AL_POSITION, a);
                    AL10.alGetListenerfv(AL10.AL_POSITION, b);
                    result.complete(new Vec3((double) a[0] - b[0], (double) a[1] - b[1], (double) a[2] - b[2]));
                } catch (IllegalAccessException e) {
                    result.completeExceptionally(e);
                }
            });
            return result.get(3, TimeUnit.SECONDS);
        } catch (Exception e) {
            info("reading the sound position failed", e);
            return null;
        }
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
