package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.BorderChecks.*;
import static me.percydan.borderremover.devtest.Driver.*;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Listener;
import com.mojang.blaze3d.audio.ListenerTransform;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.LevelChunkAuxiliaryLightManager;
import org.lwjgl.openal.AL10;

/** 超過 ±33,554,432 之後，打包的座標必須能正確還原，區號換人也不能混淆兩個地方。 */
final class PageChecks {
    /** 原版的打包座標在這裡繞回另一側。 */
    private static final int SEAM = 33_554_432;
    /** 相隔這麼遠的兩個位置，原版會打包成同一個數字；區號制則是搶同一個區號。 */
    private static final int PERIOD = 67_108_864;

    private PageChecks() {
    }

    // ---- 測試流程 ----

    /** 兩區的區號不連續，光照、走路、實體都要能跨過交界。 */
    static void seam(String world, long seed, int x, int z) {
        createWorld(world, seed);
        widenBorder();
        exercise("seam", x, z);
        if (x != 0) {
            across("seam x", x, z, true);
        }
        if (z != 0) {
            across("seam z", x, z, false);
        }
    }

    static void seamEast(String world, long seed) {
        seam(world, seed, SEAM, 0);
    }

    static void seamCorner(String world, long seed) {
        seam(world, seed, -SEAM, -SEAM);
    }

    /** 這裡的兩區都搶不到原版的號碼（0 和 1023 是固定的）。 */
    static void pageBorder(String world, long seed) {
        seam(world, seed, PERIOD, -PERIOD);
    }

    /** 出生點和「原版會打包成同一個數字」的位置同時載入，光照、方塊、實體都不能互相影響。 */
    static void alias(String world, long seed) {
        createWorld(world, seed);
        widenBorder();
        BlockPos spawn = server(() -> overworld().getSharedSpawnPos());
        int x = spawn.getX();
        int z = spawn.getZ();
        exercise("spawn", x, z);
        String home = snapshot(x, z);

        exercise("alias of spawn", x + PERIOD, z);
        String away = snapshot(x + PERIOD, z);
        check("the two places have different numbers", pageId(x) != pageId(x + PERIOD), pageId(x) + " and " + pageId(x + PERIOD));
        check("both places are loaded at once", spawnLoaded(spawn), "spawn " + spawn);
        check("server and client agree at both places", !home.contains("differs") && !away.contains("differs"), home + " and " + away);
        check("each place has only its own pig", pigsNear(x, z).equals("1") && pigsNear(x + PERIOD, z).equals("1"), pigsNear(x, z) + " and " + pigsNear(x + PERIOD, z));
        command("fill " + (x + PERIOD - 9) + " 200 " + (z - 9) + " " + (x + PERIOD + 9) + " 200 " + (z + 9) + " minecraft:glowstone");
        sleep(1500);
        check("light at the alias changes", !snapshot(x + PERIOD, z).equals(away), snapshot(x + PERIOD, z));
        check("spawn does not change with it", server(() -> summary(overworld(), x, z)).equals(home), server(() -> summary(overworld(), x, z)));

        // 在這裡死亡，回到出生點重生
        command("gamerule doImmediateRespawn true");
        command("kill @s");
        waitFor(15_000, () -> client(() -> player().isAlive() && Math.abs(player().getX() - x) < 100));
        waitForChunk(x, z);
        sleep(1500);
        check("death at the alias leads back to spawn", Math.abs(client(() -> player().getX()) - x) < 100 && Math.abs(serverX() - x) < 100, clientPos());
        check("spawn looks right on the client", snapshot(x, z).equals(home), snapshot(x, z));

        String changed = server(() -> summary(overworld(), x, z));
        teleport("alias again", x + PERIOD, z);
        renumberedLight(x + PERIOD, z);
        BlockPos extra = at(x + PERIOD + 3, 203, z + 4);
        server(() -> {
            serverLevel().getAuxLightManager(extra).setLightAt(extra, 9);
            return true;
        });
        String lit = snapshot(x + PERIOD, z);
        leaveWorld();
        openWorld(world);
        waitForChunk(x + PERIOD, z);
        sleep(2000);
        int kept = server(() -> serverLevel().getAuxLightManager(extra).getLightAt(extra));
        check("NeoForge's extra light source survives save and reload", kept == 9, kept);
        check("the alias survives save and reload", snapshot(x + PERIOD, z).equals(lit), snapshot(x + PERIOD, z));
        check("spawn survives save and reload", server(() -> summary(overworld(), x, z)).equals(changed), server(() -> summary(overworld(), x, z)));
    }

    /** NeoForge 的額外光源會把打包後的數字存進區塊檔；下次開世界時號碼可能換了，光源仍要回到原位。 */
    private static void renumberedLight(int x, int z) {
        BlockPos pos = at(x + 3, 201, z + 4);
        int light = server(() -> {
            LevelChunk chunk = serverLevel().getChunkAt(pos);
            LevelChunkAuxiliaryLightManager before = new LevelChunkAuxiliaryLightManager(chunk);
            before.setLightAt(pos, 9);
            ListTag saved = before.serializeNBT(serverLevel().registryAccess());
            for (int i = 0; i < saved.size(); i++) {
                CompoundTag entry = saved.getCompound(i);
                for (String key : List.copyOf(entry.getAllKeys())) {
                    if (entry.getTagType(key) == Tag.TAG_LONG) {
                        // 把 X 和 Z 的區號各改掉幾個位元
                        entry.putLong(key, entry.getLong(key) ^ 3L << 55 ^ 5L << 29);
                    }
                }
            }
            LevelChunkAuxiliaryLightManager after = new LevelChunkAuxiliaryLightManager(chunk);
            after.deserializeNBT(serverLevel().registryAccess(), saved);
            return after.getLightAt(pos);
        });
        check("NeoForge's extra light source returns to its place under other numbers", light == 9, light);
    }

    /**
     * 不靠其他模組的高速移動：畫面不限更新率，每刻經過幾十個區。
     * NeoForge 每次移動實體都會等目的地的區塊產生完，所以只能移動幾次。
     */
    static void rush(String world, long seed) {
        createWorld(world, seed);
        clientRun(() -> {
            MC.options.enableVsync().set(false);
            MC.options.framerateLimit().set(260);
        });
        widenBorder();
        teleportFlying(0.5, 400, 0.5, " -90 0");
        Pages.Monitor pages = new Pages.Monitor();
        // 45 萬格以下照原版逐格檢查碰撞，作為對照
        rush("450,000 per tick", 450_000, 2);
        rush("2,000,000 per tick", 2_000_000, 3);
        rush("60,000,000 per tick across the world", -60_000_000, 4);
        exercise("after the rush", client(() -> player().blockPosition().getX()), 0);
        pages.stopped = true;
        info("page ids", pages.report());
        teleportFlying(0.5, 200, 0.5, "");
        sleep(2500);
        nearOrigin();
        exercise("home", 100, 0);
    }

    /** 出生點附近要和原版一樣。伺服器剛用過的號碼會保留 40 秒；查詢本身也算使用，所以要先等，再一次查完。 */
    static void nearOrigin() {
        sleep(42_000);
        List<Integer> changed = new ArrayList<>();
        for (int page : new int[] {-500, -300, -40, -3, 2, 5, 77, 400, 500}) {
            if (BlockPos.asLong(page << 16, 0, 0) >>> 54 != (page & 1023)) {
                changed.add(page);
            }
        }
        check("places near the origin have the vanilla numbers", changed.isEmpty(), changed);
    }

    private static void rush(String name, int step, int ticks) {
        AtomicInteger left = new AtomicInteger(ticks);
        Consumer<ClientTickEvent.Pre> move = event -> {
            if (left.get() > 0) {
                player().setPos(player().getX() + step, player().getY(), player().getZ());
                left.decrementAndGet();
            }
        };
        long start = System.currentTimeMillis();
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, move);
        boolean arrived = waitFor(60_000, () -> left.get() == 0);
        long flown = System.currentTimeMillis();
        NeoForge.EVENT_BUS.unregister(move);
        boolean synced = arrived && waitFor(40_000, () -> Math.abs(server(() -> serverPlayer().getX()) - client(() -> player().getX())) < 0.01);
        check("rush " + name, synced, ticks + " ticks in " + (flown - start) + " ms, the server caught up " + (System.currentTimeMillis() - flown) + " ms later at x="
                + server(() -> plain(serverPlayer().getX())));
    }

    /** 區號換給別區再換回來：前一區的光照與興趣點不能出現在新的一區，村民也要保住工作。 */
    static void recycle(String world, long seed) {
        createWorld(world, seed);
        widenBorder();
        int a = 100_000_000;
        int b = a + PERIOD;
        int z = 64;
        hire("A", a, z, "composter", VillagerProfession.FARMER);
        int id = pageId(a);
        abandon(a);
        teleport("B", b, z);
        check("B took over the number of A", pageId(b) == id, "A had " + id + ", B has " + pageId(b));
        check("no job sites of A are left at B", jobSites(b, z).isEmpty(), jobSites(b, z));
        exercise("B", b, z);
        hire("B", b, z, "lectern", VillagerProfession.LIBRARIAN);
        info("number of A while the player is at B", Pages.current(a));
        abandon(b);
        info("number of A just before going back", Pages.current(a));
        teleport("A again", a, z);
        sleep(5000);
        info("number of A after going back", "was " + id + ", now " + pageId(a));
        employed("A after recycling", a, z, "farmer", VillagerProfession.FARMER);
        leaveWorld();
        openWorld(world);
        waitForChunk(a, z);
        sleep(5000);
        employed("A after reload", a, z, "farmer", VillagerProfession.FARMER);
        teleport("B again", b, z);
        sleep(5000);
        employed("B after reload", b, z, "librarian", VillagerProfession.LIBRARIAN);
        // 工作站拆掉，村民就要失業，代表兩邊用的是同一筆資料
        command("setblock " + (b + 3) + " 200 " + (z + 3) + " minecraft:air");
        check("breaking the job site at B ends the job", waitFor(15_000, () -> server(() -> villager(b, z).getVillagerData().getProfession()) == VillagerProfession.NONE)
                && jobSites(b, z).isEmpty(), server(() -> villager(b, z).getVillagerData().getProfession()) + " " + jobSites(b, z));
    }

    /** 蓋一間小屋讓村民就業。 */
    private static void hire(String name, int x, int z, String block, VillagerProfession profession) {
        teleport(name, x, z);
        platform(x, z, 10);
        command("setblock " + (x + 3) + " 200 " + (z + 3) + " minecraft:" + block);
        command("fill " + (x + 1) + " 199 " + (z + 1) + " " + (x + 5) + " 203 " + (z + 5) + " minecraft:glass outline");
        command("summon minecraft:villager " + (x + 2) + " 200 " + (z + 2));
        waitFor(40_000, () -> server(() -> villager(x, z).getVillagerData().getProfession()) == profession);
        employed(name, x, z, profession.name(), profession);
    }

    private static void employed(String name, int x, int z, String type, VillagerProfession profession) {
        String expected = "[" + type + " at " + (x + 3) + ",200," + (z + 3) + "]";
        waitFor(5000, () -> jobSites(x, z).toString().equals(expected));
        VillagerProfession actual = server(() -> villager(x, z).getVillagerData().getProfession());
        check(name + ": the villager has the job and the job site", actual == profession && jobSites(x, z).toString().equals(expected),
                actual + ", " + jobSites(x, z));
    }

    private static Villager villager(int x, int z) {
        return serverLevel().getEntities(EntityType.VILLAGER, new AABB(at(x, 200, z)).inflate(12), e -> true).getFirst();
    }

    private static List<String> jobSites(int x, int z) {
        return server(() -> serverLevel().getPoiManager().getInRange(type -> true, at(x, 200, z), 60, PoiManager.Occupancy.ANY)
                .map(poi -> poi.getPoiType().unwrapKey().orElseThrow().location().getPath() + " at " + poi.getPos().toShortString().replace(" ", ""))
                .sorted().toList());
    }

    /** 回到出生點，等這一區閒置得夠久、號碼可以換人。 */
    private static void abandon(int x) {
        int id = pageId(x);
        teleport("home", 8, 8);
        boolean idle = waitFor(90_000, () -> Pages.idleSeconds(id) >= 41);
        check("page of " + x + " becomes idle", idle, "id " + id + " idle for " + Pages.idleSeconds(id) + " s");
    }

    private static int pageId(int x) {
        return (int) (BlockPos.asLong(x, 0, 0) >>> 54);
    }

    private static String pigsNear(int x, int z) {
        return server(() -> String.valueOf(overworld().getEntities(EntityType.PIG, new AABB(at(x, 200, z)).inflate(30), e -> true).size()));
    }

    /** 遠處的日常行為：生物、容器、流體、紅石、傳送門、其他維度、音效。 */
    static void life(String world, long seed, int x) {
        int z = -x;
        createWorld(world, seed);
        widenBorder();
        teleport("life", x, z);
        platform(x, z, 10);
        mobs(x, z);
        blocks(x, z);
        sound(x, z);
        portal(x, z);

        for (String dimension : new String[] {"the_end", "the_nether"}) {
            command("execute in minecraft:" + dimension + " run tp @s " + x + " 100 " + z);
            waitForChunk(x, z);
            sleep(1500);
            check(dimension + " at " + x, Math.abs(client(() -> player().getX()) - (x + 0.5)) < 1 && dimension().equals(dimension), dimension() + " " + clientPos());
        }
        screenshot("nether_" + x);
    }

    // ---- 單項檢查 ----

    /** 密閉的長廊跨過接縫，火把放在一側，看另一側的亮度；再把玩家與生物送過去。 */
    private static void across(String name, int x, int z, boolean alongX) {
        int dx = alongX ? 1 : 0;
        int dz = 1 - dx;
        String far = (x + 7 * dx + dz) + " 212 " + (z + 7 * dz + dx);
        teleport(name, x, z);
        command("fill " + (x - 7 * dx - dz) + " 210 " + (z - 7 * dz - dx) + " " + far + " minecraft:stone");
        command("fill " + (x - 6 * dx) + " 211 " + (z - 6 * dz) + " " + (x + 6 * dx) + " 211 " + (z + 6 * dz) + " minecraft:air");
        command("setblock " + (x - 3 * dx) + " 211 " + (z - 3 * dz) + " minecraft:torch");
        String lit = "12 14 13 12 11 10 7";
        waitFor(5000, () -> client(() -> corridor(clientLevel(), x, z, dx, dz)).equals(lit));
        String server = server(() -> corridor(serverLevel(), x, z, dx, dz));
        String client = client(() -> corridor(clientLevel(), x, z, dx, dz));
        check(name + " light crosses", server.equals(lit) && client.equals(lit), "server " + server + " | client " + client);
        command("setblock " + (x - 3 * dx) + " 211 " + (z - 3 * dz) + " minecraft:air");
        String dark = "0 0 0 0 0 0 0";
        waitFor(5000, () -> client(() -> corridor(clientLevel(), x, z, dx, dz)).equals(dark));
        String serverDark = server(() -> corridor(serverLevel(), x, z, dx, dz));
        String clientDark = client(() -> corridor(clientLevel(), x, z, dx, dz));
        check(name + " light disappears on both sides", serverDark.equals(dark) && clientDark.equals(dark), "server " + serverDark + " | client " + clientDark);

        platform(x, z, 9);
        command("tp @s " + (x - 6 * dx) + " 200 " + (z - 6 * dz));
        look(alongX ? -90 : 0, 0);
        hold(MC.options.keyUp, 2200);
        double walked = client(() -> alongX ? player().getX() - x : player().getZ() - z);
        double onServer = server(() -> alongX ? serverPlayer().getX() - x : serverPlayer().getZ() - z);
        check(name + " walk across", walked > 1.5 && Math.abs(walked - onServer) < 0.5, "client " + walked + ", server " + onServer);

        command("summon minecraft:pig " + (x - 4 * dx) + " 200 " + (z - 4 * dz) + " {NoAI:1b,Tags:[\"walker\"]}");
        sleep(600);
        command("tp @e[tag=walker] " + (x + 4 * dx) + " 200 " + (z + 4 * dz));
        sleep(800);
        AABB before = new AABB(at(x - 4 * dx, 200, z - 4 * dz)).inflate(1);
        AABB after = new AABB(at(x + 4 * dx, 200, z + 4 * dz)).inflate(1);
        String counts = server(() -> pigs(serverLevel(), before) + "," + pigs(serverLevel(), after)) + " / "
                + client(() -> pigs(clientLevel(), before) + "," + pigs(clientLevel(), after));
        check(name + " entity crosses", counts.equals("0,1 / 0,1"), counts);
        command("kill @e[tag=walker]");
    }

    private static String corridor(Level level, int x, int z, int dx, int dz) {
        StringBuilder light = new StringBuilder();
        for (int i : new int[] {-5, -3, -2, -1, 0, 1, 4}) {
            light.append(level.getBrightness(LightLayer.BLOCK, at(x + i * dx, 211, z + i * dz))).append(' ');
        }
        return light.toString().trim();
    }

    private static int pigs(Level level, AABB box) {
        return level.getEntities(EntityType.PIG, box, e -> true).size();
    }

    private static void mobs(int x, int z) {
        // 只圍牆：動物不會把玻璃地板當成散步的目的地
        command("fill " + (x - 10) + " 200 " + (z - 10) + " " + (x + 10) + " 203 " + (z + 10) + " minecraft:glass");
        command("fill " + (x - 9) + " 200 " + (z - 9) + " " + (x + 9) + " 203 " + (z + 9) + " minecraft:air");
        for (int i = 0; i < 8; i++) {
            command("summon minecraft:chicken " + (x - 7 + 2 * i) + " 200 " + (z - 7));
        }
        command("summon minecraft:husk " + (x - 8) + " 200 " + (z + 8));
        command("summon minecraft:villager " + (x + 8) + " 200 " + (z + 8));
        List<Vec3> start = server(() -> chickens(x, z));
        Vec3 huskStart = server(() -> husk(x, z).position());
        sleep(9000);
        List<Vec3> end = server(() -> chickens(x, z));
        long moved = java.util.stream.IntStream.range(0, Math.min(start.size(), end.size())).filter(i -> start.get(i).distanceTo(end.get(i)) > 0.5).count();
        check("animals wander", start.size() == 8 && end.size() == 8 && moved >= 2, moved + " of " + end.size() + " moved");
        double chased = server(() -> husk(x, z).position().distanceTo(huskStart));
        String target = server(() -> String.valueOf(husk(x, z).getTarget()));
        check("husk chases the villager", chased > 2 && !target.equals("null"), "moved " + chased + ", target " + target);
        int clientChickens = client(() -> clientLevel().getEntities(EntityType.CHICKEN, area(x, z), e -> true).size());
        check("client sees the animals", clientChickens == 8, clientChickens);
        command("kill @e[type=!minecraft:player]");
        command("kill @e[type=minecraft:item]");
        command("fill " + (x - 10) + " 200 " + (z - 10) + " " + (x + 10) + " 204 " + (z + 10) + " minecraft:air");
    }

    private static AABB area(int x, int z) {
        return new AABB(x - 12, 195, z - 12, x + 12, 210, z + 12);
    }

    private static List<Vec3> chickens(int x, int z) {
        return serverLevel().getEntities(EntityType.CHICKEN, area(x, z), e -> true).stream()
                .sorted(java.util.Comparator.comparingInt(Entity::getId)).map(Entity::position).toList();
    }

    private static Husk husk(int x, int z) {
        return serverLevel().getEntities(EntityType.HUSK, area(x, z), e -> true).getFirst();
    }

    private static void blocks(int x, int z) {
        command("setblock " + (x + 5) + " 200 " + (z - 5) + " minecraft:water");
        command("setblock " + (x - 5) + " 206 " + (z + 5) + " minecraft:sand");
        command("setblock " + (x + 2) + " 200 " + (z - 8) + " minecraft:redstone_lamp");
        command("setblock " + (x + 3) + " 200 " + (z - 8) + " minecraft:redstone_block");
        sleep(3000);
        boolean flowed = server(() -> serverLevel().getBlockState(at(x + 6, 200, z - 5)).is(Blocks.WATER))
                && client(() -> clientLevel().getBlockState(at(x + 6, 200, z - 5)).is(Blocks.WATER));
        check("water flows", flowed, "server and client");
        check("sand falls", server(() -> serverLevel().getBlockState(at(x - 5, 200, z + 5)).is(Blocks.SAND))
                && client(() -> clientLevel().getBlockState(at(x - 5, 200, z + 5)).is(Blocks.SAND)), "server and client");
        check("redstone lamp lights up", server(() -> serverLevel().getBlockState(at(x + 2, 200, z - 8)).getValue(RedstoneLampBlock.LIT))
                && client(() -> clientLevel().getBrightness(LightLayer.BLOCK, at(x + 1, 200, z - 8))) == 14, "lit, light 14 next to it");
        command("setblock " + (x + 5) + " 200 " + (z - 5) + " minecraft:air");
        command("setblock " + x + " 200 " + (z + 2) + " minecraft:chest[facing=north]");
        command("item replace entity @s weapon.mainhand with minecraft:air");
        command("tp @s " + x + " 200 " + z);
        fly(false);
        look(0, 45);
        click(MC.options.keyUse);
        boolean opened = waitFor(3000, () -> client(() -> MC.screen instanceof ContainerScreen));
        check("chest opens", opened, client(() -> String.valueOf(MC.screen)));
        clientRun(() -> player().closeContainer());
        sleep(500);
    }

    /** 直接向 OpenAL 讀回聲源與聽者的位置，兩者的差必須等於實際的距離。 */
    private static void sound(int x, int z) {
        Vec3 ear = client(() -> player().getEyePosition());
        Vec3 offset = new Vec3(3.25, 1, -2.5);
        try {
            Object engine = field(SoundManager.class, "soundEngine").get(MC.getSoundManager());
            Executor executor = (Executor) field(SoundEngine.class, "executor").get(engine);
            Listener listener = (Listener) field(SoundEngine.class, "listener").get(engine);
            Method create = Channel.class.getDeclaredMethod("create");
            create.setAccessible(true);
            Field source = field(Channel.class, "source");
            String result = CompletableFuture.supplyAsync(() -> {
                try {
                    listener.setTransform(new ListenerTransform(ear, new Vec3(0, 0, -1), new Vec3(0, 1, 0)));
                    Channel channel = (Channel) create.invoke(null);
                    channel.setSelfPosition(ear.add(offset));
                    float[] a = new float[3];
                    float[] b = new float[3];
                    AL10.alGetSourcefv(source.getInt(channel), AL10.AL_POSITION, a);
                    AL10.alGetListenerfv(AL10.AL_POSITION, b);
                    channel.setSelfPosition(new Vec3(0, 0, 0));
                    float[] c = new float[3];
                    AL10.alGetSourcefv(source.getInt(channel), AL10.AL_POSITION, c);
                    channel.destroy();
                    double error = new Vec3(a[0] - b[0], a[1] - b[1], a[2] - b[2]).distanceTo(offset);
                    return error + ";" + (c[0] == 0 && c[2] == 0);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }, executor).join();
            check("sound position is exact", Double.parseDouble(result.split(";")[0]) < 0.1, "error " + result.split(";")[0] + " blocks");
            check("interface sounds stay centred", result.endsWith("true"), result);
            net.minecraft.network.protocol.game.ClientboundSoundPacket sent = new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(net.minecraft.sounds.SoundEvents.STONE_BREAK),
                    net.minecraft.sounds.SoundSource.BLOCKS, x + 0.3, 64, z - 0.7, 1, 1, 0L);
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), client(() -> clientLevel().registryAccess()),
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            net.minecraft.network.protocol.game.ClientboundSoundPacket.STREAM_CODEC.encode(buffer, sent);
            var received = net.minecraft.network.protocol.game.ClientboundSoundPacket.STREAM_CODEC.decode(buffer);
            double error = Math.max(Math.max(Math.abs(sent.getX() - x - 0.3), Math.abs(sent.getZ() - z + 0.7)),
                    Math.max(Math.abs(received.getX() - x - 0.3), Math.abs(received.getZ() - z + 0.7)));
            command("tp @s ~0.3 ~ ~0.3");
            Vec3 bound = client(() -> {
                var entitySound = new net.minecraft.client.resources.sounds.EntityBoundSoundInstance(net.minecraft.sounds.SoundEvents.COW_AMBIENT,
                        net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1, player(), 0L);
                entitySound.tick();
                return new Vec3(entitySound.getX() - player().getX(), 0, entitySound.getZ() - player().getZ());
            });
            check("sounds bound to an entity are in place", bound.length() < 0.1, "error " + bound);
            check("sounds sent by the server are in place", error < 0.2 && buffer.readableBytes() == 0, "error " + error + " blocks");
        } catch (ReflectiveOperationException e) {
            check("sound position is exact", false, e);
        }
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** 穿過傳送門到地獄再回來，回程要找到原本那座門（用到興趣點的區段鍵值）。 */
    private static void portal(int x, int z) {
        command("fill " + (x - 1) + " 200 " + (z + 6) + " " + (x + 2) + " 204 " + (z + 6) + " minecraft:obsidian");
        command("fill " + x + " 201 " + (z + 6) + " " + (x + 1) + " 203 " + (z + 6) + " minecraft:nether_portal[axis=x]");
        command("tp @s " + (x + 1) + ".0 201 " + plain(z + 6.5));
        boolean entered = waitFor(30_000, () -> dimension().equals("the_nether"));
        sleep(3000);
        Vec3 nether = client(() -> player().position());
        check("portal leads to the nether", entered && Math.abs(nether.x - x / 8.0) < 130 && Math.abs(nether.z - z / 8.0) < 130, dimension() + " " + nether);
        command("tp @s ~3 ~5 ~3");
        fly(true);
        sleep(1500);
        command("tp @s " + plain(nether.x) + " " + plain(nether.y) + " " + plain(nether.z));
        boolean back = waitFor(30_000, () -> dimension().equals("overworld"));
        sleep(3000);
        Vec3 home = client(() -> player().position());
        check("the way back finds the same portal", back && home.distanceTo(new Vec3(x + 1, 201, z + 6.5)) < 4, dimension() + " " + home);
    }

    private static String dimension() {
        return client(() -> clientLevel() == null ? "" : clientLevel().dimension().location().getPath());
    }

    private static ServerLevel overworld() {
        return MC.getSingleplayerServer().overworld();
    }

    private static boolean spawnLoaded(BlockPos spawn) {
        return server(() -> overworld().getChunkSource().getChunkNow(spawn.getX() >> 4, spawn.getZ() >> 4) != null);
    }

    /** 平台周圍的方塊與光照摘要，伺服器和客戶端必須相同。 */
    private static String snapshot(int x, int z) {
        waitFor(8000, () -> server(() -> summary(serverLevel(), x, z)).equals(client(() -> summary(clientLevel(), x, z))));
        return server(() -> summary(serverLevel(), x, z)) + (server(() -> summary(serverLevel(), x, z)).equals(client(() -> summary(clientLevel(), x, z)))
                ? "" : " (client differs)");
    }

    private static String summary(Level level, int x, int z) {
        int blocks = 1;
        int blockLight = 1;
        int skyLight = 1;
        for (BlockPos p : BlockPos.betweenClosed(x - 9, 198, z - 9, x + 9, 206, z + 9)) {
            blocks = blocks * 31 + net.minecraft.world.level.block.Block.getId(level.getBlockState(p));
            blockLight = blockLight * 31 + level.getBrightness(LightLayer.BLOCK, p);
            skyLight = skyLight * 31 + level.getBrightness(LightLayer.SKY, p);
        }
        return Integer.toHexString(blocks) + "/" + Integer.toHexString(blockLight) + "/" + Integer.toHexString(skyLight);
    }
}
