package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.io.IOException;
import java.nio.file.Files;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

final class BorderChecks {
    static final double VANILLA_BORDER = 5.9999968E7;
    /** 放寬後邊界離原點的距離。 */
    static final int EDGE = 2_147_000_000;
    private static final double WIDE_BORDER = EDGE * 2.0;
    private static final int FLOOR = 199;

    private BorderChecks() {
    }

    // ---- 測試流程 ----

    /** 文件測試步驟 2：未下指令前邊界不變、放寬、傳送、放挖方塊、光照、存檔重進。 */
    static void farPosition(String world, long seed, int x) {
        createWorld(world, seed);
        defaultBorder("new world");
        leaveWorld();
        openWorld(world);
        defaultBorder("reopened world");
        widenBorder();
        exercise("+x", x, 0);
        rejoin(world, x, 0);
    }

    static void negativeCorner(String world, long seed, int x) {
        createWorld(world, seed);
        widenBorder();
        exercise("-x -z", -x, -x);
        rejoin(world, -x, -x);
    }

    /** 走路與騎乘跨過 3,000 萬、原版的「無效區塊」、地獄。 */
    static void crossing(String world, long seed) {
        createWorld(world, seed);
        widenBorder();

        teleport("walk start", 29_999_990, 0);
        platform(29_999_990, 0, 45);
        look(-90, 0);
        hold(MC.options.keyUp, 5000);
        double walked = client(() -> player().getX());
        check("walk across 30,000,000", walked > 30_000_005 && serverX() > 30_000_005, "client " + walked + ", server " + serverX());

        command("tp @s 29999985 200 0");
        fly(false);
        command("summon minecraft:horse 29999985 200 0 {Tame:1b,SaddleItem:{id:\"minecraft:saddle\",count:1}}");
        command("ride @s mount @e[type=minecraft:horse,limit=1,sort=nearest]");
        sleep(500);
        look(-90, 0);
        hold(MC.options.keyUp, 5000);
        Entity vehicle = client(() -> player().getVehicle());
        double ridden = client(() -> player().getX());
        check("ride across 30,000,000", vehicle != null && ridden > 30_000_005 && serverX() > 30_000_005,
                "vehicle " + vehicle + ", client " + ridden + ", server " + serverX());
        command("ride @s dismount");
        command("kill @e[type=minecraft:horse]");

        // 原版拿區塊 (1875066, 1875066) 當「無效」代號，也就是這個位置
        teleport("vanilla invalid chunk", 30_001_064, 30_001_064);
        platform(30_001_064, 30_001_064, 7);
        BlockPos invalid = at(30_001_064, 200, 30_001_064);
        check("invalid chunk is entity ticking", server(() -> serverLevel().isPositionEntityTicking(invalid)), new net.minecraft.world.level.ChunkPos(invalid));

        String forced = command("forceload add 31000000 31000000");
        check("forceload beyond 30M", server(() -> serverLevel().getForcedChunks().contains(
                net.minecraft.world.level.ChunkPos.asLong(31_000_000 >> 4, 31_000_000 >> 4))), forced);
        command("forceload remove all");

        command("execute in minecraft:the_nether run tp @s 31000000 100 31000000");
        waitForChunk(31_000_000, 31_000_000);
        sleep(1500);
        check("nether teleport", Math.abs(client(() -> player().getX()) - 31_000_000.5) < 1
                && client(() -> clientLevel().dimension().location().getPath()).equals("the_nether"), clientPos());
        screenshot("nether-31000000");
    }

    /** 四個方向各蓋一面牆，走過去看會不會被擋住、會不會被誤判成卡住，再沿著牆滑。 */
    static void walls(String world, long seed, int x) {
        createWorld(world, seed);
        widenBorder();
        teleport("walls " + x, x, x);
        platform(x, x, 10);
        int[][] walls = {{-90, 1, 0}, {90, -1, 0}, {0, 0, 1}, {180, 0, -1}};
        for (String block : new String[] {"stone", "oak_fence"}) {
            double reach = block.equals("stone") ? 4.2 : 4.575;
            for (int[] wall : walls) {
                int wx = x + wall[1] * 5;
                int wz = x + wall[2] * 5;
                int side = wall[1] == 0 ? 1 : 0;
                String area = "fill " + (wx - side * 8) + " 200 " + (wz - (1 - side) * 8) + " " + (wx + side * 8) + " 203 " + (wz + (1 - side) * 8) + " minecraft:";
                String name = x + " " + block + " towards " + (wall[1] != 0 ? (wall[1] > 0 ? "+x" : "-x") : wall[2] > 0 ? "+z" : "-z");
                command(area + (block.equals("stone") ? block : "oak_fence[" + (side == 1 ? "east=true,west=true" : "north=true,south=true") + "]"));
                command("tp @s " + x + " 200 " + x + " " + wall[0] + " 0");
                fly(false);
                sleep(400);
                hold(MC.options.keyUp, 2200);
                double moved = client(() -> (player().getX() - x - 0.5) * wall[1] + (player().getZ() - x - 0.5) * wall[2]);
                String poses = client(() -> player().getPose()) + "/" + server(() -> serverPlayer().getPose());
                check(name, Math.abs(moved - reach) < 0.01, "moved " + moved + ", should be " + reach);
                check(name + " still standing", poses.equals("STANDING/STANDING"), poses);
                look(wall[0] + 45, 0);
                hold(MC.options.keyUp, 1500);
                double pressed = client(() -> (player().getX() - x - 0.5) * wall[1] + (player().getZ() - x - 0.5) * wall[2]);
                double slid = client(() -> Math.abs((player().getX() - x - 0.5) * wall[2]) + Math.abs((player().getZ() - x - 0.5) * wall[1]));
                double lag = client(() -> player().position()).distanceTo(server(() -> serverPlayer().position()));
                check(name + " slides along", slid > 3 && Math.abs(pressed - reach) < 0.01 && lag < 0.1, "slid " + slid + ", distance " + pressed + ", server differs by " + lag);
                command(area + "air");
            }
        }
    }

    /** 最外圍：邊界會擋住玩家，外圍區塊不會讓遊戲出錯。 */
    static void edge(String world, long seed) {
        createWorld(world, seed);
        widenBorder();
        String tooBig = command("worldborder set " + (EDGE * 2L + 1));
        check("border larger than limit is refused", server(() -> serverLevel().getWorldBorder().getSize()) == WIDE_BORDER, tooBig);

        teleport("edge", EDGE - 20, EDGE - 20);
        platform(EDGE - 20, EDGE - 20, 19);
        look(-90, 0);
        hold(MC.options.keyUp, 6000);
        double x = client(() -> player().getX());
        check("border stops the player", Math.abs(x - (EDGE - 0.3)) < 0.01, "client " + x + ", server " + serverX());
        check("last block is inside the world", server(() -> serverLevel().isInWorldBounds(at(EDGE - 1, 200, EDGE - 1))), EDGE - 1);
        String set = command("setblock " + (EDGE - 1) + " 200 " + (EDGE - 1) + " minecraft:diamond_block");
        check("setblock on last block", server(() -> serverLevel().getBlockState(at(EDGE - 1, 200, EDGE - 1)).is(Blocks.DIAMOND_BLOCK)), set);
        look(-45, 10);
        screenshot("edge-" + EDGE);
        int outside = server(() -> {
            int count = 0;
            for (int cx = 0; cx < 40; cx++) {
                if (serverLevel().getChunkSource().getChunkNow((EDGE >> 4) + cx, EDGE - 20 >> 4) != null) {
                    count++;
                }
            }
            return count;
        });
        info("chunks loaded beyond the border", outside);
        command("worldborder set 59999968");
        double size = server(() -> serverLevel().getWorldBorder().getSize());
        check("border can be set back", size == VANILLA_BORDER && server(() -> serverLevel().getWorldBorder().getMaxX()) == 29_999_984.0, size);

        // 慢慢擴大時用的是另一個類別，中途與結束後的邊界都要正確
        command("worldborder set " + EDGE * 2L + " 3");
        sleep(1500);
        double midway = client(() -> clientLevel().getWorldBorder().getMaxX());
        waitFor(6000, () -> client(() -> clientLevel().getWorldBorder().getMaxX()) == EDGE);
        double end = client(() -> clientLevel().getWorldBorder().getMaxX());
        check("border grows gradually", midway > 29_999_984.0 && midway < EDGE && end == EDGE, midway + " -> " + end);

        command("worldborder set 1000");
        command("worldborder center 33000000 0");
        // 指令的中心座標是 float，33,000,000.5 會變成 33,000,000
        check("small border beyond 30M", borderState().startsWith("1000.0 @ 3.3E7,0.5 x 3.29995E7..3.30005E7"), borderState());
    }

    /** 在沒有安裝本模組時執行，產生「舊存檔」並記下原版的邊界。 */
    static void createOldWorlds(long seed) {
        createOldWorld("old-default", seed);
        createOldWorld("old-custom", seed, "center 1000 -2000", "set 5000");
        // 中心移動但直徑不變：原版會把超出的一側裁在 29,999,984
        createOldWorld("old-offset", seed, "center 1000 -2000");
    }

    private static void createOldWorld(String name, long seed, String... borderCommands) {
        createWorld(name, seed);
        for (String command : borderCommands) {
            command("worldborder " + command);
        }
        String border = borderState();
        try {
            Files.writeString(outputDir().resolve(name + ".border"), border);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        info(name, border);
        leaveWorld();
    }

    /** 安裝本模組後打開舊存檔，邊界必須和原版記下的一模一樣。 */
    static void openOldWorlds() {
        for (String name : new String[] {"old-default", "old-custom", "old-offset"}) {
            String expected;
            try {
                expected = Files.readString(outputDir().resolve(name + ".border"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            openWorld(name);
            check(name + " border is unchanged", borderState().equals(expected), borderState() + " | vanilla " + expected);
            leaveWorld();
        }
    }

    /** 沒有安裝本模組時，打開曾經放寬過邊界、玩家停在 3,000 萬格外的世界。 */
    static void openAfterRemoval() {
        String world = System.getProperty("borderremover.devtest.world");
        // 不裝模組是 29,999,984，換回穩定版是 33,550,000
        int limit = Integer.getInteger("borderremover.devtest.limit", 29_999_984);
        openWorld(world);
        sleep(2000);
        info("border after opening", borderState());
        double x = serverX();
        check("player is pulled back", Math.abs(x) <= limit + 16 && Math.abs(x - client(() -> player().getX())) < 0.01,
                "client " + clientPos() + ", server x " + x);
        check("border is clamped to the limit", server(() -> serverLevel().getWorldBorder().getMaxX()) == limit, borderState());

        // 被拉回的位置還在邊界外 15 格，生存模式會持續受傷
        int outside = limit + 15;
        command("tp @s " + outside + " 200 0");
        command("fill " + (outside - 9) + " 199 -2 " + outside + " 199 2 minecraft:stone");
        command("gamemode survival");
        sleep(4000);
        info("survival health after 4 s", server(() -> serverPlayer().getHealth()) + " at x " + serverX());
        command("gamemode creative");
        command("tp @s " + (limit - 84) + " 200 0");
        leaveWorld();
        openWorld(world);
        check("world still opens after saving", Math.abs(serverX() - (limit - 83.5)) < 0.01, clientPos());
    }

    /** 接在 {@link #openAfterRemoval} 之後，裝回模組再打開同一個世界。 */
    static void openAfterReinstall() {
        openWorld(System.getProperty("borderremover.devtest.world"));
        check("border is wide again", server(() -> serverLevel().getWorldBorder().getMaxX()) == EDGE, borderState());
        int x = Integer.getInteger("borderremover.devtest.far", 31_000_000);
        teleport("back at " + x, x, 0);
        check("buildings beyond 30M are still there", server(() -> serverLevel().getBlockState(at(x, FLOOR, 0)).is(Blocks.STONE)
                && serverLevel().getBlockState(at(x + 5, 201, 0)).is(Blocks.TORCH)), "platform and torch");
    }

    /** 只觀察、不判斷對錯：在各地點停留一陣子，看遠景模組與地圖模組的表現。地點格式為「x,z,SeedGen 半徑」。 */
    static void observe(String world, long seed) {
        createWorld(world, seed);
        widenBorder();
        for (String spot : System.getProperty("borderremover.devtest.spots", "0,0,96;31000000,0,96").split(";")) {
            int x = Integer.parseInt(spot.split(",")[0]);
            int z = Integer.parseInt(spot.split(",")[1]);
            teleportFlying(x + 0.5, 300, z + 0.5, " -45 35");
            waitForChunk(x, z);
            // 腳下放一塊屏障，飛行被取消時也不會掉下去
            command("setblock " + x + " 299 " + z + " minecraft:barrier");
            command("tp @s " + x + " 300 " + z + " -45 35");
            clientRun(() -> net.neoforged.neoforge.client.ClientCommandHandler.runCommand("voxyseedgen fill " + spot.split(",")[2]));
            sleep(Long.getLong("borderremover.devtest.stay", 25_000L));
            clientRun(() -> {
                MC.gui.getChat().clearMessages(false);
                net.neoforged.neoforge.client.ClientCommandHandler.runCommand("voxyseedgen status");
            });
            sleep(600);
            capture("observe_" + x);
            clientRun(() -> net.neoforged.neoforge.client.ClientCommandHandler.runCommand("voxyseedgen stop"));
            for (net.minecraft.client.KeyMapping key : MC.options.keyMappings) {
                if (key.getName().equals("gui.xaero_open_map")) {
                    click(key);
                    sleep(5000);
                    info("map screen", client(() -> MC.screen == null ? "none" : MC.screen.getClass().getName()));
                    capture("map_" + x);
                    clientRun(() -> MC.setScreen(null));
                    sleep(500);
                }
            }
            info("still here", clientPos());
        }
    }

    private static String borderState() {
        return server(() -> {
            WorldBorder border = serverLevel().getWorldBorder();
            return border.getSize() + " @ " + border.getCenterX() + "," + border.getCenterZ() + " x " + border.getMinX() + ".." + border.getMaxX()
                    + " z " + border.getMinZ() + ".." + border.getMaxZ();
        });
    }

    // ---- 單項檢查 ----

    static void defaultBorder(String when) {
        WorldBorder server = server(() -> serverLevel().getWorldBorder());
        WorldBorder client = client(() -> clientLevel().getWorldBorder());
        check("default border unchanged (" + when + ")",
                server.getSize() == VANILLA_BORDER && client.getSize() == VANILLA_BORDER
                        && server.getMaxX() == 29_999_984.0 && server.getMinZ() == -29_999_984.0 && client.getMaxX() == 29_999_984.0,
                "size " + server.getSize() + ", edge " + server.getMaxX());
    }

    static void widenBorder() {
        String reply = command("worldborder set " + EDGE * 2L);
        sleep(500);
        WorldBorder server = server(() -> serverLevel().getWorldBorder());
        WorldBorder client = client(() -> clientLevel().getWorldBorder());
        check("/worldborder set " + EDGE * 2L, server.getSize() == WIDE_BORDER && server.getMaxX() == EDGE
                && client.getSize() == WIDE_BORDER && client.getMaxX() == EDGE, reply + " edge " + server.getMaxX());
    }

    static void exercise(String tag, int x, int z) {
        String name = x + "," + z + " (" + tag + ")";
        teleport(name, x, z);
        platform(x, z, 10);

        placeAndBreak(name, x, z);
        lighting(name, x, z);

        int height = server(() -> serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, x - 5, z - 5));
        int clientHeight = client(() -> clientLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, x - 5, z - 5));
        check(name + " heightmap", height == FLOOR + 1 && clientHeight == FLOOR + 1, "server " + height + ", client " + clientHeight);

        look(90, 0);
        hold(MC.options.keyUp, 1200);
        double moved = x + 0.5 - client(() -> player().getX());
        check(name + " walking", moved > 3 && moved < 9 && Math.abs(serverX() - client(() -> player().getX())) < 0.5, "moved " + moved);

        command("summon minecraft:pig " + (x - 6) + " 200 " + (z - 6) + " {NoAI:1b}");
        sleep(600);
        AABB box = new AABB(at(x - 6, 200, z - 6)).inflate(2);
        int pigs = server(() -> serverLevel().getEntities(EntityType.PIG, box, e -> true).size());
        int clientPigs = client(() -> clientLevel().getEntities(EntityType.PIG, box, e -> true).size());
        check(name + " entity stays", pigs == 1 && clientPigs == 1, "server " + pigs + ", client " + clientPigs);

        command("tp @s " + (x + 1) + " 200 " + (z - 8));
        command("summon minecraft:tnt " + (x - 5) + " 200 " + (z + 6) + " {fuse:2}");
        sleep(1500);
        int destroyed = server(() -> {
            int count = 0;
            for (BlockPos p : BlockPos.betweenClosed(x - 8, FLOOR, z + 3, x - 2, FLOOR, z + 9)) {
                if (serverLevel().getBlockState(p).isAir()) {
                    count++;
                }
            }
            return count;
        });
        check(name + " explosion breaks blocks", destroyed > 0, destroyed + " blocks destroyed");

        teleportFlying(x - 14, 212, z - 14, " -45 30");
        screenshot("at_" + x + "_" + z);
    }

    static void teleport(String name, int x, int z) {
        // 整數座標會自動對齊到方塊中心
        String reply = command("tp @s " + x + " 200 " + z);
        fly(true);
        long start = System.currentTimeMillis();
        boolean loaded = waitForChunk(x, z);
        long took = System.currentTimeMillis() - start;
        info(name + " after load", clientPos() + " flying " + client(() -> player().getAbilities().flying) + " onGround " + client(() -> player().onGround()));
        command("tp @s " + x + " 200 " + z);
        fly(true);
        // 停留一段時間，確認不會被拉回
        sleep(1500);
        double clientX = client(() -> player().getX());
        double clientZ = client(() -> player().getZ());
        double serverX = serverX();
        double serverZ = server(() -> serverPlayer().getZ());
        check(name + " teleport is not pulled back", Math.abs(clientX - (x + 0.5)) < 0.01 && Math.abs(clientZ - (z + 0.5)) < 0.01
                && Math.abs(serverX - (x + 0.5)) < 0.01 && Math.abs(serverZ - (z + 0.5)) < 0.01,
                reply + " | client " + clientPos() + " | server x " + serverX);
        check(name + " chunk loads", loaded, took + " ms");
    }

    static boolean waitForChunk(int x, int z) {
        BlockPos pos = at(x, 100, z);
        return waitFor(30_000, () -> client(() -> clientLevel().getChunkSource().hasChunk(x >> 4, z >> 4))
                && server(() -> serverLevel().isPositionEntityTicking(pos)));
    }

    static void platform(int x, int z, int radius) {
        command("fill " + (x - radius) + " " + FLOOR + " " + (z - Math.min(radius, 10)) + " " + (x + radius) + " " + FLOOR + " "
                + (z + Math.min(radius, 10)) + " minecraft:stone");
        command("fill " + (x - radius) + " 200 " + (z - Math.min(radius, 10)) + " " + (x + radius) + " 206 "
                + (z + Math.min(radius, 10)) + " minecraft:air");
        waitFor(3000, () -> client(() -> clientLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE)));
        check("fill at " + x + "," + z, server(() -> serverLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE))
                && client(() -> clientLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE)), "server and client agree");
        command("tp @s " + x + " 200 " + z);
        fly(false);
        waitFor(3000, () -> client(() -> player().onGround()));
        check("stands on platform at " + x + "," + z, client(() -> player().onGround()) && Math.abs(client(() -> player().getY()) - 200) < 0.01, clientPos());
    }

    /** 用真正的按鍵流程放置、挖掉方塊，包含準心射線判定。 */
    static void placeAndBreak(String name, int x, int z) {
        command("item replace entity @s weapon.mainhand with minecraft:gold_block");
        look(180, 50);
        BlockHitResult hit = client(() -> MC.hitResult instanceof BlockHitResult b ? b : null);
        BlockPos target = hit == null ? null : hit.getBlockPos().relative(hit.getDirection());
        click(MC.options.keyUse);
        boolean placed = target != null && server(() -> serverLevel().getBlockState(target).is(Blocks.GOLD_BLOCK))
                && client(() -> clientLevel().getBlockState(target).is(Blocks.GOLD_BLOCK));
        check(name + " place block", placed, target);

        BlockHitResult aimed = client(() -> MC.hitResult instanceof BlockHitResult b ? b : null);
        BlockPos mined = aimed == null ? null : aimed.getBlockPos();
        boolean wasGold = mined != null && client(() -> clientLevel().getBlockState(mined).is(Blocks.GOLD_BLOCK));
        click(MC.options.keyAttack);
        check(name + " break block", wasGold && server(() -> serverLevel().getBlockState(mined).isAir())
                && client(() -> clientLevel().getBlockState(mined).isAir()), mined);
    }

    /** 原版在範圍外一律回報亮度 15，所以密閉石室必須是 0。 */
    static void lighting(String name, int x, int z) {
        command("fill " + (x + 3) + " 200 " + (z - 2) + " " + (x + 7) + " 204 " + (z + 2) + " minecraft:stone hollow");
        BlockPos inside = at(x + 5, 202, z);
        // 有些光照模組在另一條執行緒上計算，兩邊完成的時間不同
        waitFor(5000, () -> client(() -> clientLevel().getMaxLocalRawBrightness(inside)) == 0
                && server(() -> serverLevel().getMaxLocalRawBrightness(inside)) == 0);
        int serverDark = server(() -> serverLevel().getMaxLocalRawBrightness(inside));
        int clientDark = client(() -> clientLevel().getMaxLocalRawBrightness(inside));
        check(name + " sealed room is dark", serverDark == 0 && clientDark == 0, "server " + serverDark + ", client " + clientDark);

        command("setblock " + (x + 5) + " 201 " + z + " minecraft:torch");
        String expected = "14 13 12";
        waitFor(5000, () -> client(() -> light(clientLevel(), x, z)).equals(expected) && server(() -> light(serverLevel(), x, z)).equals(expected));
        String serverLight = server(() -> light(serverLevel(), x, z));
        String clientLight = client(() -> light(clientLevel(), x, z));
        check(name + " torch light spreads", serverLight.equals(expected) && clientLight.equals(expected),
                "server " + serverLight + ", client " + clientLight);

        int sky = client(() -> clientLevel().getMaxLocalRawBrightness(at(x - 5, 200, z - 5)));
        check(name + " daylight outside", sky == 15, sky);
    }

    static String light(net.minecraft.world.level.Level level, int x, int z) {
        return level.getBrightness(LightLayer.BLOCK, at(x + 5, 201, z)) + " " + level.getBrightness(LightLayer.BLOCK, at(x + 6, 201, z))
                + " " + level.getBrightness(LightLayer.BLOCK, at(x + 5, 203, z));
    }

    private static void rejoin(String world, int x, int z) {
        teleportFlying(x + 0.25, 203.5, z + 0.75, "");
        String before = clientPos();
        leaveWorld();
        openWorld(world);
        waitForChunk(x, z);
        sleep(1000);
        String after = clientPos();
        check(x + " position survives save and reload", before.equals(after), before + " -> " + after);
        check(x + " blocks survive save and reload", server(() -> serverLevel().getBlockState(at(x, FLOOR, z)).is(Blocks.STONE)
                && serverLevel().getBlockState(at(x + 5, 201, z)).is(Blocks.TORCH)), "platform and torch");
        check(x + " light survives save and reload", server(() -> light(serverLevel(), x, z)).equals("14 13 12"), server(() -> light(serverLevel(), x, z)));
        check(x + " border survives save and reload", server(() -> serverLevel().getWorldBorder().getSize()) == WIDE_BORDER,
                server(() -> serverLevel().getWorldBorder().getSize()));
    }

    static double serverX() {
        return server(() -> serverPlayer().getX());
    }

    static String clientPos() {
        return client(() -> pos(player().getX(), player().getY(), player().getZ()));
    }
}
