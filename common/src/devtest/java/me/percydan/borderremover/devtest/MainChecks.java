package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.core.BlockPos;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** 邊界相關的功能，在超平坦世界裡測。{@link #run} 結束後重新啟動遊戲，再執行 {@link #afterRestart}。 */
final class MainChecks {
    private static final double VANILLA_SIZE = 5.9999968E7;
    private static final double WIDE_SIZE = 6.71E7;
    private static final double VANILLA_PLAYER_LIMIT = 29_999_999.0;
    private static final int FLOOR = 199;
    private static final String PIG = "execute if entity @e[type=minecraft:pig,x=33000004,y=200,z=0,distance=..2]";

    private MainChecks() {
    }

    static void run() {
        audit();
        TerrainChecks.options(false, false, 0);
        serverProperties();
        untouchedWorld();

        widen("");
        String tooBig = command("worldborder set 67100001");
        check("border larger than the limit is refused", server(() -> serverLevel().getWorldBorder().getSize()) == WIDE_SIZE, tooBig);
        double passed = rush(29_990_000);
        check("fast flight passes 30M after widening", passed > 30_005_000, passed);
        double edge = rush(33_540_000);
        check("fast flight stops at the new limit", edge == 33_550_015.0, edge);
        gameMode("creative");

        exercise(31_000_000, 0);
        exercise(-33_500_000, -33_500_000);
        crossing();
        edge();
        nether();
        growing();
        prepareRestart();
    }

    // ---- 流程 ----

    /** 強制載入所有 mixin 目標，任何一個套不上都會丟出錯誤。 */
    private static void audit() {
        try {
            MixinEnvironment.getCurrentEnvironment().audit();
            check("every mixin applies", true, "all targets loaded");
        } catch (Throwable t) {
            LOGGER.error("[DEVTEST] audit", t);
            // 強制載入會連帶碰到其他模組沒用到的相容程式，它們缺類別時不算我們的問題
            boolean ours = !(t instanceof NoClassDefFoundError) || t.toString().contains("borderremover");
            if (ours) {
                check("every mixin applies", false, t + " / " + t.getCause());
            } else {
                info("checking every mixin was stopped by another mod", t);
            }
        }
    }

    /** 專用伺服器的上限寫在 server.properties：新檔案用新的上限，舊檔案裡的值照舊。 */
    private static void serverProperties() {
        Properties old = new Properties();
        old.setProperty("max-world-size", "29999984");
        int fresh = new DedicatedServerProperties(new Properties()).maxWorldSize;
        int kept = new DedicatedServerProperties(old).maxWorldSize;
        check("server.properties limit", fresh == 33_550_000 && kept == 29_999_984, "new file " + fresh + ", old file " + kept);
    }

    /** 還沒下過指令的世界，一切都要和原版相同。 */
    private static void untouchedWorld() {
        String vanilla = "5.9999968E7 x -2.9999984E7..2.9999984E7 z -2.9999984E7..2.9999984E7";
        check("default border is untouched", borderState(false).equals(vanilla) && borderState(true).equals(vanilla), borderState(false) + " | client " + borderState(true));

        // 原版會把超出上限的一側裁在 ±29,999,984；整數座標會自動加 0.5
        command("worldborder center 1000 -2000");
        String moved = "5.9999968E7 x -2.99989835E7..2.9999984E7 z -2.9999984E7..2.99979845E7";
        waitFor(2000, () -> borderState(true).equals(moved));
        check("moved border keeps its vanilla edges", borderState(false).equals(moved) && borderState(true).equals(moved), borderState(false) + " | client " + borderState(true));
        command("worldborder center 0.0 0.0");

        command("tp @s 100 200 100");
        fly(true);
        String refused = command("tp @s 31000000 200 0");
        sleep(400);
        check("teleport beyond 30M is refused before widening", Math.abs(clientX() - 100.5) < 1, refused);

        // 其他模組可以跳過指令的檢查，直接把玩家傳送到更遠的地方
        server(() -> {
            serverPlayer().connection.teleport(31_000_000, 200, 0, 0, 0);
            return null;
        });
        sleep(2000);
        check("server and client agree after a forced teleport", clientX() <= 30_000_000 && Math.abs(serverX() - clientX()) < 0.01, "client " + clientX() + ", server " + serverX());

        double stopped = rush(29_990_000);
        check("fast flight stops at the vanilla limit before widening", stopped == VANILLA_PLAYER_LIMIT, stopped);
        gameMode("creative");
    }

    private static void widen(String prefix) {
        String reply = command(prefix + "worldborder set 67100000");
        waitFor(2000, () -> client(() -> clientLevel().getWorldBorder().getSize()) == WIDE_SIZE);
        WorldBorder server = server(() -> serverLevel().getWorldBorder());
        WorldBorder client = client(() -> clientLevel().getWorldBorder());
        check(prefix + "worldborder set 67100000", server.getSize() == WIDE_SIZE && server.getMaxX() == 33_550_000.0
                && client.getSize() == WIDE_SIZE && client.getMaxX() == 33_550_000.0, reply + " | edge " + server.getMaxX() + ", client " + client.getMaxX());
    }

    /** 傳送、放挖方塊、光照、走路、實體、爆炸。 */
    private static void exercise(int x, int z) {
        String name = x + "," + z;
        teleport(name, x, z);
        platform(x, z, 10);
        placeAndBreak(name);
        lighting(name, x, z);

        int height = server(() -> serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, x - 5, z - 5));
        int clientHeight = client(() -> clientLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, x - 5, z - 5));
        check(name + " heightmap", height == FLOOR + 1 && clientHeight == FLOOR + 1, "server " + height + ", client " + clientHeight);

        look(90, 0);
        walk(1000);
        double moved = x + 0.5 - clientX();
        check(name + " walking", moved > 2 && moved < 9 && Math.abs(serverX() - clientX()) < 0.5, "moved " + moved);

        command("summon minecraft:pig " + (x - 6) + " 200 " + (z - 6) + " {NoAI:1b}");
        sleep(500);
        String pig = command("execute if entity @e[type=minecraft:pig,x=" + (x - 6) + ",y=200,z=" + (z - 6) + ",distance=..2]");
        check(name + " entity stays", pig.contains("passed"), pig);

        command("tp @s " + (x + 1) + " 200 " + (z - 8));
        command("summon minecraft:tnt " + (x - 5) + " 200 " + (z + 6) + " {fuse:2,Fuse:2s}");
        sleep(1200);
        int destroyed = server(() -> missing(x, z));
        check(name + " explosion breaks blocks", destroyed > 0, destroyed + " blocks destroyed");
    }

    /** 對照用：同樣的 TNT 在原點附近、原版範圍內的遠處各炸一次，不需要正式模組。放的是舊版時，再加上放寬後的地方。 */
    static void explosions() {
        boolean widened = command("worldborder set 67100000").contains("67100000.0");
        for (int x : widened ? new int[] {1000, 29_000_000, 31_000_000} : new int[] {1000, 29_000_000}) {
            teleport(x + ",0", x, 0);
            platform(x, 0, 10);
            command("tp @s " + (x + 1) + " 200 -8");
            command("summon minecraft:tnt " + (x - 5) + " 200 6 {fuse:2,Fuse:2s}");
            for (int i = 1; i <= 4; i++) {
                sleep(500);
                int missing = server(() -> missing(x, 0));
                info("explosion at " + x + " after " + i * 500 + " ms", missing + " blocks destroyed");
            }
            info("TNT still there", command("execute if entity @e[type=minecraft:tnt]"));
        }
    }

    /** 對照用：在原點附近走路、放方塊，順便記下按鍵有沒有傳到玩家身上。不需要正式模組。 */
    static void controls() {
        teleport("1000,0", 1000, 0);
        platform(1000, 0, 10);
        placeAndBreak("1000,0");
        look(90, 0);
        clientRun(() -> MC.options.keyUp.setDown(true));
        sleep(500);
        info("while the forward key is held", client(() -> "key down " + MC.options.keyUp.isDown() + ", screen " + MC.screen + ", overlay " + MC.getOverlay() + ", camera is the player "
                + (MC.getCameraEntity() == player()) + ", input " + player().input.getClass().getName() + ", speed " + player().getDeltaMovement()));
        sleep(500);
        clientRun(() -> MC.options.keyUp.setDown(false));
        check("walks near the origin", 1000.5 - clientX() > 2, "moved " + (1000.5 - clientX()));
    }

    private static int missing(int x, int z) {
        int count = 0;
        for (int dx = -8; dx <= -2; dx++) {
            for (int dz = 3; dz <= 9; dz++) {
                count += serverLevel().getBlockState(at(x + dx, FLOOR, z + dz)).isAir() ? 1 : 0;
            }
        }
        return count;
    }

    /** 走路與騎乘跨過 3,000 萬，以及原版拿來當「無效區塊」代號的位置。 */
    private static void crossing() {
        teleport("29999990,0", 29_999_990, 0);
        platform(29_999_990, 0, 45);
        look(-90, 0);
        walk(4000);
        check("walk across 30,000,000", clientX() > 30_000_005 && Math.abs(serverX() - clientX()) < 0.5, "client " + clientX() + ", server " + serverX());

        command("tp @s 29999990 200 0");
        fly(false);
        command("summon minecraft:horse 29999990 200 0 {Tame:1b,SaddleItem:{id:\"minecraft:saddle\",count:1,Count:1b},equipment:{saddle:{id:\"minecraft:saddle\",count:1}}}");
        String mount = command("ride @s mount @e[type=minecraft:horse,limit=1,sort=nearest]");
        sleep(500);
        look(-90, 0);
        walk(4000);
        Entity vehicle = client(() -> player().getVehicle());
        check("ride across 30,000,000", vehicle != null && clientX() > 30_000_005 && Math.abs(serverX() - clientX()) < 1.5, mount + " | client " + clientX() + ", server " + serverX());
        command("ride @s dismount");
        command("kill @e[type=minecraft:horse]");

        // 也就是區塊 (1875066, 1875066)
        teleport("30001064,30001064", 30_001_064, 30_001_064);
        check("the chunk vanilla calls invalid is loaded", server(() -> serverLevel().isPositionEntityTicking(at(30_001_064, 200, 30_001_064))), "");
        command("forceload add 31000000 31000000");
        // 要先產生那個區塊才會回應，有時很慢
        boolean forced = waitFor(15_000, () -> CHAT.get(CHAT.size() - 1).contains("Marked"));
        check("forceload beyond 30M", forced, CHAT.get(CHAT.size() - 1));
        command("forceload remove all");
    }

    /** 最外圍：邊界會擋住玩家，外圍區塊不會讓遊戲出錯。 */
    private static void edge() {
        teleport("33549980,33549980", 33_549_980, 33_549_980);
        platform(33_549_980, 33_549_980, 19);
        command("tp @s 33549988 200 33549980");
        look(-90, 0);
        walk(3500);
        double x = clientX();
        check("border stops the player", Math.abs(x - 33_549_999.7) < 0.01 && Math.abs(serverX() - x) < 0.01, "client " + x + ", server " + serverX());
        String set = command("setblock 33549999 200 33549999 minecraft:diamond_block");
        check("last block is inside the world", server(() -> serverLevel().isInWorldBounds(at(33_549_999, 200, 33_549_999))
                && serverLevel().getBlockState(at(33_549_999, 200, 33_549_999)).is(Blocks.DIAMOND_BLOCK)), set);
        look(-45, 10);
        screenshot("edge");
    }

    private static void nether() {
        // 1.21.9 起每個維度有自己的邊界，之前是共用一個，共用時這個指令會說沒有改變
        String own = command("execute in minecraft:the_nether run worldborder set 67100000");
        command("execute in minecraft:the_nether run tp @s 31000000 100 31000000");
        waitFor(20_000, () -> client(() -> clientLevel() != null && clientLevel().dimension() == Level.NETHER));
        waitForChunk(31_000_000, 31_000_000);
        sleep(1000);
        check("nether beyond 30M", client(() -> clientLevel().dimension() == Level.NETHER) && Math.abs(clientX() - 31_000_000.5) < 1
                && Math.abs(serverX() - clientX()) < 0.01, own + " | " + clientPos());
        command("execute in minecraft:overworld run tp @s 0 200 0");
        waitFor(20_000, () -> client(() -> clientLevel() != null && clientLevel().dimension() == Level.OVERWORLD));
        fly(true);
        waitForChunk(0, 0);
    }

    /** 慢慢擴大時用的是另一個類別，中途與結束後的邊界都要正確。 */
    private static void growing() {
        command("worldborder set 59999968");
        waitFor(3000, () -> client(() -> clientLevel().getWorldBorder().getMaxX()) == 29_999_984.0);
        check("border can be set back", borderState(false).equals(borderState(true)) && borderState(false).startsWith("5.9999968E7 x -2.9999984E7..2.9999984E7"), borderState(false));
        // 時間的寫法從 1.21.11 起可以加單位，沒有單位時是刻
        String reply = command("worldborder set 67100000 3s");
        if (server(() -> serverLevel().getWorldBorder().getLerpTarget()) != WIDE_SIZE) {
            reply = command("worldborder set 67100000 3");
        }
        sleep(1200);
        double midway = client(() -> clientLevel().getWorldBorder().getMaxX());
        waitFor(6000, () -> client(() -> clientLevel().getWorldBorder().getMaxX()) == 33_550_000.0);
        double end = client(() -> clientLevel().getWorldBorder().getMaxX());
        check("border grows gradually", midway > 29_999_984.0 && midway < 33_550_000.0 && end == 33_550_000.0, reply + " | " + midway + " -> " + end);
    }

    /** 留下小邊界、建築、生物和玩家，重新啟動後都要在原位。 */
    private static void prepareRestart() {
        int x = 33_000_000;
        teleport(x + ",0", x, 0);
        platform(x, 0, 10);
        command("setblock " + (x + 5) + " 200 5 minecraft:torch");
        command("summon minecraft:pig " + (x + 4) + " 200 0 {NoAI:1b,PersistenceRequired:1b}");
        command("worldborder set 1000");
        command("worldborder center 33000000 0");
        waitFor(3000, () -> client(() -> clientLevel().getWorldBorder().getCenterX()) == 3.3E7);
        // 指令的中心座標是 float，33,000,000.5 會變成 33,000,000
        check("small border beyond 30M", borderState(false).equals("1000.0 x 3.29995E7..3.30005E7 z -499.5..500.5") && borderState(true).equals(borderState(false)), borderState(false));
        // 站在地上時飛行會立刻被取消，所以要到空中才開
        command("tp @s 33000000.25 203.5 0.75");
        fly(true);
        sleep(500);
        try {
            Files.writeString(expected(), borderState(false) + "\n" + clientPos());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        info("left for the restart", clientPos());
    }

    static void afterRestart() {
        String[] before;
        try {
            before = Files.readString(expected()).split("\n");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        // 重新啟動前，外部把三個地形選項都打開了。超平坦世界不受影響，只確認都套得上、讀得到
        audit();
        TerrainChecks.options(true, true, 5);
        int x = 33_000_000;
        waitForChunk(x, 0);
        sleep(2000);
        check("border survives a restart", borderState(false).equals(before[0]) && borderState(true).equals(before[0]), before[0] + " -> " + borderState(false) + " | client " + borderState(true));
        check("position survives a restart", clientPos().equals(before[1]) && Math.abs(serverX() - clientX()) < 0.01, before[1] + " -> " + clientPos());
        check("blocks survive a restart", server(() -> serverLevel().getBlockState(at(x, FLOOR, 0)).is(Blocks.STONE)
                && serverLevel().getBlockState(at(x + 5, 200, 5)).is(Blocks.TORCH)), "platform and torch");
        check("light survives a restart", server(() -> serverLevel().getBrightness(LightLayer.BLOCK, at(x + 5, 200, 5))) == 14, "");
        String pig = command(PIG);
        check("entity survives a restart", pig.contains("passed"), pig);

        command("worldborder center 0.0 0.0");
        widen("");
        teleport("31000000,0 after restart", 31_000_000, 0);
        command("worldborder set 59999968");
        waitFor(20_000, () -> clientX() <= VANILLA_PLAYER_LIMIT);
        sleep(1500);
        check("player returns when the border shrinks", clientX() == VANILLA_PLAYER_LIMIT && Math.abs(serverX() - clientX()) < 0.01, "client " + clientX() + ", server " + serverX());
        command("tp @s 29999900 200 0");
        fly(true);
        sleep(1000);
        look(90, 0);
        walk(1000);
        double moved = 29_999_900.5 - clientX();
        check("player can still move afterwards", moved > 3 && Math.abs(serverX() - clientX()) < 0.5, "moved " + moved);
    }

    // ---- 單項 ----

    private static Path expected() {
        return outputDir().resolve("expected.txt");
    }

    private static String borderState(boolean fromClient) {
        return fromClient ? client(() -> describe(clientLevel().getWorldBorder())) : server(() -> describe(serverLevel().getWorldBorder()));
    }

    private static String describe(WorldBorder border) {
        return border.getSize() + " x " + border.getMinX() + ".." + border.getMaxX() + " z " + border.getMinZ() + ".." + border.getMaxZ();
    }

    /** 讓旁觀者在一刻內衝出 20,000 格，回傳停下的位置。旁觀者不會被邊界擋住，可以模擬高速飛行。 */
    private static double rush(int from) {
        gameMode("creative");
        command("tp @s " + from + " 300 0 -90 0");
        fly(true);
        waitForChunk(from, 0);
        gameMode("spectator");
        clientRun(() -> player().setDeltaMovement(20_000, 0, 0));
        waitFor(1000, () -> clientX() > from + 5000);
        // 只衝一刻，否則速度慢慢衰減，沿途每個落點都要現場生成區塊
        clientRun(() -> player().setDeltaMovement(0, 0, 0));
        sleep(1200);
        info("rush from " + from, "client " + clientX() + ", server " + serverX());
        return clientX();
    }

    private static void teleport(String name, int x, int z) {
        // 整數座標會自動對齊到方塊中心
        String reply = command("tp @s " + x + " 200 " + z);
        fly(true);
        long start = System.currentTimeMillis();
        boolean loaded = waitForChunk(x, z);
        long took = System.currentTimeMillis() - start;
        command("tp @s " + x + " 200 " + z);
        fly(true);
        // 停留一段時間，確認不會被拉回
        sleep(1000);
        double clientZ = client(() -> player().getZ());
        double serverZ = server(() -> serverPlayer().getZ());
        check(name + " teleport is not pulled back", Math.abs(clientX() - (x + 0.5)) < 0.01 && Math.abs(clientZ - (z + 0.5)) < 0.01
                && Math.abs(serverX() - (x + 0.5)) < 0.01 && Math.abs(serverZ - (z + 0.5)) < 0.01, reply + " | client " + clientPos() + ", server x " + serverX());
        check(name + " chunk loads", loaded, took + " ms");
    }

    private static boolean waitForChunk(int x, int z) {
        BlockPos pos = at(x, 100, z);
        return waitFor(30_000, () -> client(() -> clientLevel().getChunkSource().hasChunk(x >> 4, z >> 4))
                && server(() -> serverLevel().isPositionEntityTicking(pos)));
    }

    private static void platform(int x, int z, int radius) {
        int radiusZ = Math.min(radius, 10);
        command("fill " + (x - radius) + " " + FLOOR + " " + (z - radiusZ) + " " + (x + radius) + " " + FLOOR + " " + (z + radiusZ) + " minecraft:stone");
        waitFor(3000, () -> client(() -> clientLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE)));
        check("fill at " + x + "," + z, server(() -> serverLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE))
                && client(() -> clientLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE)), "server and client agree");
        command("tp @s " + x + " 200 " + z);
        fly(false);
        waitFor(3000, () -> client(() -> player().onGround()));
        check("stands on the platform at " + x + "," + z, client(() -> player().onGround()) && Math.abs(client(() -> player().getY()) - 200) < 0.01, clientPos());
    }

    /** 用真正的按鍵流程放置、挖掉方塊，包含準心射線判定。 */
    private static void placeAndBreak(String name) {
        command("item replace entity @s weapon.mainhand with minecraft:gold_block");
        look(180, 50);
        BlockHitResult hit = client(() -> MC.hitResult instanceof BlockHitResult b ? b : null);
        BlockPos target = hit == null ? BlockPos.ZERO : hit.getBlockPos().relative(hit.getDirection());
        click(1);
        check(name + " place block", server(() -> serverLevel().getBlockState(target).is(Blocks.GOLD_BLOCK))
                && client(() -> clientLevel().getBlockState(target).is(Blocks.GOLD_BLOCK)), target);
        click(0);
        check(name + " break block", server(() -> serverLevel().getBlockState(target).isAir())
                && client(() -> clientLevel().getBlockState(target).isAir()), target);
    }

    /** 原版在範圍外一律回報亮度 15，所以密閉石室必須是 0。 */
    private static void lighting(String name, int x, int z) {
        command("fill " + (x + 3) + " 200 " + (z - 2) + " " + (x + 7) + " 204 " + (z + 2) + " minecraft:stone hollow");
        BlockPos inside = at(x + 5, 202, z);
        // 兩邊各自計算光照，快慢不一定
        waitFor(5000, () -> client(() -> clientLevel().getMaxLocalRawBrightness(inside)) == 0 && server(() -> serverLevel().getMaxLocalRawBrightness(inside)) == 0);
        int serverDark = server(() -> serverLevel().getMaxLocalRawBrightness(inside));
        int clientDark = client(() -> clientLevel().getMaxLocalRawBrightness(inside));
        check(name + " sealed room is dark", serverDark == 0 && clientDark == 0, "server " + serverDark + ", client " + clientDark);

        command("setblock " + (x + 5) + " 201 " + z + " minecraft:torch");
        waitFor(5000, () -> client(() -> light(clientLevel(), x, z)).equals("14 13 12") && server(() -> light(serverLevel(), x, z)).equals("14 13 12"));
        String serverLight = server(() -> light(serverLevel(), x, z));
        String clientLight = client(() -> light(clientLevel(), x, z));
        check(name + " torch light spreads", serverLight.equals("14 13 12") && clientLight.equals("14 13 12"), "server " + serverLight + ", client " + clientLight);
    }

    private static String light(Level level, int x, int z) {
        return level.getBrightness(LightLayer.BLOCK, at(x + 5, 201, z)) + " " + level.getBrightness(LightLayer.BLOCK, at(x + 6, 201, z))
                + " " + level.getBrightness(LightLayer.BLOCK, at(x + 5, 203, z));
    }
}
