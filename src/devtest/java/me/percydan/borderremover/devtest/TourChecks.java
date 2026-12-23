package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 往四個方向走向石頭、柵欄、樓梯，聽四周動物的叫聲，存檔重進之後整套再做一次。 */
final class TourChecks {
    private static final Direction[] SIDES = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};
    private static final String[] ANIMALS = {"cow", "pig", "sheep", "chicken"};

    private TourChecks() {
    }

    static void run(String world, long seed, int x, int z) {
        createWorld(world, seed);
        BorderChecks.widenBorder();
        BorderChecks.teleport(x + "," + z, x, z);
        BorderChecks.platform(x, z, 10);
        for (int i = 0; i < SIDES.length; i++) {
            command("summon minecraft:" + ANIMALS[i] + " " + (x + SIDES[i].getStepX() * 7) + " 200 " + (z + SIDES[i].getStepZ() * 7) + " {NoAI:1b,PersistenceRequired:1b}");
        }
        round(x, z, "");

        command("tp @s " + plain(x + 0.3) + " 200 " + plain(z + 0.7) + " 30 10");
        sleep(500);
        Vec3 before = server(() -> serverPlayer().position());
        leaveWorld();
        openWorld(world);
        BorderChecks.waitForChunk(x, z);
        sleep(1000);
        Vec3 client = client(() -> player().position());
        Vec3 server = server(() -> serverPlayer().position());
        check("reopened: standing where the player left", client.equals(before) && server.equals(before), before + " -> client " + client + ", server " + server);
        check("reopened: blocks are still there", server(() -> serverLevel().getBlockState(at(x, 199, z)).is(Blocks.STONE))
                && client(() -> clientLevel().getBlockState(at(x, 199, z)).is(Blocks.STONE)), "platform");
        double border = server(() -> serverLevel().getWorldBorder().getSize());
        check("reopened: border is still there", border == BorderChecks.EDGE * 2.0, border);
        round(x, z, "reopened: ");
    }

    private static void round(int x, int z, String when) {
        fly(false);
        obstacle(x, z, when + "stone", 2.2, 200, () -> ring(x, z, 3, 200, 203, side -> "stone"));
        obstacle(x, z, when + "fence", 2.575, 200, () -> ring(x, z, 3, 200, 203, side -> "oak_fence"
                + (side.getAxis() == Direction.Axis.X ? "[north=true,south=true]" : "[east=true,west=true]")));
        // 較高的那一面朝向玩家，走不上去
        obstacle(x, z, when + "back of stairs", 2.2, 200, () -> ring(x, z, 3, 200, 200, side -> "oak_stairs[facing=" + side.getOpposite() + "]"));
        // 走上樓梯、踏上後面的平台，再被平台後面的牆擋住
        obstacle(x, z, when + "up the stairs", 4.2, 201, () -> {
            ring(x, z, 5, 200, 204, side -> "stone");
            ring(x, z, 4, 200, 200, side -> "stone");
            ring(x, z, 3, 200, 200, side -> "oak_stairs[facing=" + side + "]");
        });
        clear(x, z);
        listen(x, z, when);
    }

    private static void obstacle(int x, int z, String name, double reach, double height, Runnable build) {
        clear(x, z);
        build.run();
        for (Direction side : SIDES) {
            command("tp @s " + x + " 200 " + z + " " + side.toYRot() + " 0");
            waitFor(3000, () -> client(() -> player().onGround()));
            walkUntilStopped();
            Vec3 stopped = client(() -> player().position()).subtract(x + 0.5, 0, z + 0.5);
            double moved = stopped.x * side.getStepX() + stopped.z * side.getStepZ();
            double aside = Math.abs(stopped.x * side.getStepZ()) + Math.abs(stopped.z * side.getStepX());
            double lag = client(() -> player().position()).distanceTo(server(() -> serverPlayer().position()));
            String poses = client(() -> player().getPose()) + "/" + server(() -> serverPlayer().getPose());
            check(name + ", towards " + sign(side), Math.abs(moved - reach) < 0.01 && Math.abs(stopped.y - height) < 0.01 && aside < 0.01 && lag < 0.1 && poses.equals("STANDING/STANDING"),
                    String.format("stopped after %.4f (should be %.4f) at height %.2f, server differs by %.4f, %s", moved, reach, stopped.y, lag, poses));
        }
    }

    /** 按住前進鍵直到不再移動，最多五秒。穿過去的話會一路走到平台邊緣。 */
    private static void walkUntilStopped() {
        clientRun(() -> MC.options.keyUp.setDown(true));
        sleep(400);
        Vec3 last = null;
        int still = 0;
        for (int i = 0; i < 100 && still < 6; i++) {
            sleep(50);
            Vec3 now = client(() -> player().position());
            still = now.equals(last) ? still + 1 : 0;
            last = now;
        }
        clientRun(() -> MC.options.keyUp.setDown(false));
        sleep(250);
    }

    private static void listen(int x, int z, String when) {
        command("tp @s " + x + " 200 " + z + " 0 0");
        double volume = client(() -> MC.options.getSoundSourceOptionInstance(SoundSource.MASTER).get());
        clientRun(() -> MC.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.02));
        sleep(500);
        for (int i = 0; i < SIDES.length; i++) {
            String animal = ANIMALS[i];
            AtomicReference<SoundInstance> caught = new AtomicReference<>();
            SoundEventListener listener = (sound, weighed, range) -> {
                if (sound.getLocation().getPath().equals("entity." + animal + ".ambient")) {
                    caught.set(sound);
                }
            };
            clientRun(() -> MC.getSoundManager().addListener(listener));
            AtomicReference<Double> tall = new AtomicReference<>(0.0);
            Vec3 feet = server(() -> {
                List<Mob> found = serverLevel().getEntitiesOfClass(Mob.class, new AABB(at(x, 200, z)).inflate(10),
                        mob -> BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath().equals(animal));
                if (found.isEmpty()) {
                    return null;
                }
                found.getFirst().playAmbientSound();
                tall.set((double) found.getFirst().getBbHeight());
                return found.getFirst().position();
            });
            waitFor(2000, () -> caught.get() != null);
            clientRun(() -> MC.getSoundManager().removeListener(listener));
            Vec3 heard = caught.get() == null ? null : SoundChecks.position(caught.get());
            Vec3 ear = client(() -> MC.gameRenderer.getMainCamera().getPosition());
            Vec3 real = feet == null ? null : feet.subtract(ear);
            // 原版從腳底發聲，Sound Physics 改從嘴邊發聲，所以高度只要在身體範圍內
            boolean inPlace = heard != null && real != null && Math.hypot(heard.x - real.x, heard.z - real.z) < 0.1
                    && heard.y > real.y - 0.15 && heard.y < real.y + tall.get();
            check(when + "hears the " + animal + " at " + sign(SIDES[i]), inPlace && heard.length() < 16,
                    "from the ear: heard at " + heard + ", its feet are at " + real + ", it is " + tall.get() + " tall");
            sleep(300);
        }
        clientRun(() -> MC.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(volume));
    }

    private static String sign(Direction side) {
        return (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? "+" : "-") + side.getAxis().getName();
    }

    private static void ring(int x, int z, int distance, int low, int high, Function<Direction, String> block) {
        for (Direction side : SIDES) {
            int dx = side.getStepX() * distance;
            int dz = side.getStepZ() * distance;
            int alongX = side.getAxis() == Direction.Axis.X ? 0 : distance;
            int alongZ = side.getAxis() == Direction.Axis.X ? distance : 0;
            command("fill " + (x + dx - alongX) + " " + low + " " + (z + dz - alongZ) + " " + (x + dx + alongX) + " " + high + " " + (z + dz + alongZ) + " minecraft:" + block.apply(side));
        }
    }

    private static void clear(int x, int z) {
        command("fill " + (x - 5) + " 200 " + (z - 5) + " " + (x + 5) + " 204 " + (z + 5) + " minecraft:air");
    }
}
