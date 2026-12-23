package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.lang.reflect.Method;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.ClientCommandHandler;

/** 裝了 Voxy 與 SeedGen 時：±268,435,456 以內照常寫入遠景，以外不寫入、不當機，回來之後恢復正常。 */
final class VoxyLimitChecks {
    private static final int EDGE = 1 << 28;
    private static final int OTHER = 20_000;

    private VoxyLimitChecks() {
    }

    static void run(String world, long seed) {
        createWorld(world, seed);
        BorderChecks.widenBorder();
        visit(EDGE - 1000, OTHER, true, "just inside");
        cross(1);
        cross(-1);
        for (String spot : System.getProperty("borderremover.devtest.outside", "1100000000,20000;2146999000,20000;20000,2146999000;-2146999000,-2146999000").split(";")) {
            visit(Integer.parseInt(spot.split(",")[0]), Integer.parseInt(spot.split(",")[1]), false, "outside");
        }
        visit(300_000, OTHER, true, "back inside");
    }

    private static void visit(int x, int z, boolean inside, String name) {
        teleportFlying(x + 0.5, 300, z + 0.5, " -45 35");
        BorderChecks.waitForChunk(x, z);
        clientRun(() -> ClientCommandHandler.runCommand("voxyseedgen fill 24"));
        sleep(Long.getLong("borderremover.devtest.stay", 8000));
        int[] nearby = written(x, z, 4);
        int[] wider = written(x, z, 11);
        String detail = nearby[0] + " sections within 128 blocks, " + wider[0] + " within 350 blocks (loaded chunks and generated distance), " + VoxyBacklog.report();
        if (inside) {
            check("Voxy stores " + name + " at " + x + "," + z, nearby[0] > 50 && wider[0] > 300, detail);
        } else {
            check("nothing is written over the other side of the world from " + x + "," + z, wider[0] == 0, detail);
        }
        capture("voxylimit_" + x + "_" + z);
        clientRun(() -> ClientCommandHandler.runCommand("voxyseedgen stop"));
        sleep(500);
        // 視距只有 8 個區塊時，從 300 格高看不到真正的地面，所以另外貼著地面拍一張
        int ground = server(() -> serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
        teleportFlying(x + 0.5, ground + 12, z + 0.5, " -45 12");
        sleep(2500);
        screenshot("ground_" + x + "_" + z);
        check("still running at " + x + "," + z, client(() -> player().isAlive() && MC.level != null), BorderChecks.clientPos());
    }

    /** 每 0.1 秒移動 50 格，慢慢穿過界線。 */
    private static void cross(int direction) {
        for (int step = -30; step <= 30; step++) {
            command("tp @s " + (EDGE + step * direction * 50) + " 300 " + OTHER);
            sleep(50);
        }
        fly(true);
        sleep(2000);
        check("crosses the line towards " + (direction > 0 ? "+x" : "-x"), client(() -> player().isAlive()), BorderChecks.clientPos() + ", " + VoxyBacklog.report());
    }

    /** @return 這個位置周圍存了多少個有方塊的遠景區段。界線外的編號會繞回來，所以查到的就是被蓋掉的地方。 */
    private static int[] written(int x, int z, int radius) {
        try {
            Object system = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem").getMethod("getNullable").invoke(null);
            Object engine = system.getClass().getMethod("getEngine").invoke(system);
            Method acquire = engine.getClass().getMethod("acquireIfExists", int.class, int.class, int.class, int.class);
            int found = 0;
            for (int sx = (x >> 5) - radius; sx <= (x >> 5) + radius; sx++) {
                for (int sz = (z >> 5) - radius; sz <= (z >> 5) + radius; sz++) {
                    for (int sy = -2; sy < 10; sy++) {
                        Object section = acquire.invoke(engine, 0, sx, sy, sz);
                        if (section != null) {
                            long[] voxels = (long[]) section.getClass().getMethod("_unsafeGetRawDataArray").invoke(section);
                            // 方塊編號在第 27 位元以上，空氣是 0
                            for (long voxel : voxels) {
                                if ((voxel >> 27 & 0xFFFFF) != 0) {
                                    found++;
                                    break;
                                }
                            }
                            section.getClass().getMethod("release").invoke(section);
                        }
                    }
                }
            }
            return new int[] {found};
        } catch (ReflectiveOperationException | RuntimeException e) {
            info("reading Voxy's storage failed", e);
            return new int[] {-1};
        }
    }

    /**
     * Voxy 用一張深度圖擋住載入中的區塊，不讓遠景蓋上去。先確認柱子已經進了遠景資料，再把它拆掉：
     * 擋不住的話，拆掉的柱子會留在畫面上。柱子不碰到 16 格區段的邊緣，否則 Voxy 會馬上更新。
     */
    static void mask(String world, long seed, String spots) {
        createWorld(world, seed);
        BorderChecks.widenBorder();
        for (String spot : spots.split(",")) {
            int x = Integer.parseInt(spot) & ~15;
            int z = (OTHER & ~15) - 32;
            teleportFlying(x + 8.5, 212, z + 40.5, " 180 0");
            BorderChecks.waitForChunk(x, z);
            command("fill " + (x - 16) + " 208 " + (z - 16) + " " + (x + 31) + " 208 " + (z + 47) + " minecraft:stone");
            command("fill " + (x + 5) + " 209 " + (z + 5) + " " + (x + 10) + " 218 " + (z + 10) + " minecraft:red_wool");
            sleep(3000);
            boolean stored = false;
            for (int i = 0; i < 4 && !stored; i++) {
                command("tp @s " + (x + 8) + " 212 " + (z + 1000) + " 180 0");
                sleep(4000);
                command("tp @s " + (x + 8) + " 212 " + (z + 40) + " 180 0");
                fly(true);
                BorderChecks.waitForChunk(x, z);
                stored = waitFor(8000, () -> storedBlocks(x + 5, 209, z + 5, x + 10, 218, z + 10) == 360);
            }
            check("the pillar at " + spot + " is in Voxy's data", stored, storedBlocks(x + 5, 209, z + 5, x + 10, 218, z + 10) + " of 360 blocks");
            // 視距是 8 個區塊，站在 220 格外看到的只會是遠景：柱子要真的畫得出來，後面的比較才有意義
            command("tp @s " + (x + 8) + " 212 " + (z + 230) + " 180 0");
            fly(true);
            sleep(10_000);
            info("Voxy from a distance at " + spot, debugInfo());
            screenshot("mask_" + spot + "_1_distant");
            // 站遠一點：Voxy 的近裁切面是 8～16 格，太近的話本來就不畫
            command("tp @s " + (x + 8) + " 212 " + (z + Integer.getInteger("borderremover.devtest.mask.distance", 100)) + " 180 0");
            fly(true);
            BorderChecks.waitForChunk(x, z);
            sleep(6000);
            screenshot("mask_" + spot + "_1b_near");
            check("the pillar at " + spot + " can be seen while it stands", pillarPixels("mask_" + spot + "_1b_near") > 0, pillarPixels("mask_" + spot + "_1b_near") + " red pixels");
            command("fill " + (x + 5) + " 209 " + (z + 5) + " " + (x + 10) + " 218 " + (z + 10) + " minecraft:air");
            sleep(3000);
            info("Voxy still has of the pillar at " + spot, storedBlocks(x + 5, 209, z + 5, x + 10, 218, z + 10) + " of 360 blocks");
            long wait = Long.getLong("borderremover.devtest.mask.wait", 0);
            if (wait > 0) {
                sleep(wait);
                info("Voxy still has of the pillar at " + spot + " after " + wait / 1000 + " more seconds", storedBlocks(x + 5, 209, z + 5, x + 10, 218, z + 10) + " of 360 blocks");
            }
            info("mask at " + spot, maskState());
            info("Voxy nearby at " + spot, debugInfo());
            screenshot("mask_" + spot + "_2_removed");
            check("nothing is left of the pillar at " + spot + " once it is removed", pillarPixels("mask_" + spot + "_2_removed") == 0, pillarPixels("mask_" + spot + "_2_removed") + " red pixels");
            // 對照：故意讓遮罩畫到別處，看遠景資料裡的柱子會不會冒出來
            clientRun(VoxyLimitChecks::breakMask);
            sleep(3000);
            info("mask broken on purpose at " + spot, maskState());
            screenshot("mask_" + spot + "_3_broken");
            check("control: a broken mask at " + spot + " does show the old pillar", pillarPixels("mask_" + spot + "_3_broken") > 0, pillarPixels("mask_" + spot + "_3_broken") + " red pixels");
            // 離開再回來會重新載入區塊，Voxy 跟著更新，舊資料應該就清掉了
            command("tp @s " + (x + 8) + " 212 " + (z + 1000) + " 180 0");
            sleep(4000);
            command("tp @s " + (x + 8) + " 212 " + (z + Integer.getInteger("borderremover.devtest.mask.distance", 100)) + " 180 0");
            fly(true);
            BorderChecks.waitForChunk(x, z);
            boolean cleared = waitFor(10_000, () -> storedBlocks(x + 5, 209, z + 5, x + 10, 218, z + 10) == 0);
            sleep(3000);
            info("Voxy after leaving and coming back at " + spot, storedBlocks(x + 5, 209, z + 5, x + 10, 218, z + 10) + " of 360 blocks, cleared " + cleared);
            screenshot("mask_" + spot + "_4_returned");
        }
    }

    /** 畫面中央有幾個紅羊毛色的像素。拆掉以後還有，就是 Voxy 留下的殘影。 */
    private static int pillarPixels(String name) {
        java.awt.image.BufferedImage image = picture(name);
        int count = 0;
        for (int y = image.getHeight() / 3; y < image.getHeight() * 3 / 5; y++) {
            for (int x = image.getWidth() * 2 / 5; x < image.getWidth() * 3 / 5; x++) {
                int rgb = image.getRGB(x, y);
                count += (rgb >> 16 & 255) > 90 && (rgb >> 8 & 255) < 60 && (rgb & 255) < 60 ? 1 : 0;
            }
        }
        return count;
    }

    private static String debugInfo() {
        return client(() -> {
            try {
                Object system = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem").getMethod("getNullable").invoke(null);
                java.util.List<String> lines = new java.util.ArrayList<>();
                system.getClass().getMethod("addDebugInfo", java.util.List.class).invoke(system, lines);
                return String.join(" / ", lines);
            } catch (ReflectiveOperationException e) {
                return e.toString();
            }
        });
    }

    private static void breakMask() {
        try {
            Object system = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem").getMethod("getNullable").invoke(null);
            Object bounds = system.getClass().getField("chunkBoundRenderer").get(system);
            java.lang.reflect.Field field = bounds.getClass().getDeclaredField("chunkPosBuffer");
            field.setAccessible(true);
            Object buffer = field.get(bounds);
            org.lwjgl.opengl.GL45C.glClearNamedBufferData(buffer.getClass().getField("id").getInt(buffer), org.lwjgl.opengl.GL30C.GL_RG32UI,
                    org.lwjgl.opengl.GL30C.GL_RG_INTEGER, org.lwjgl.opengl.GL11C.GL_UNSIGNED_INT, new int[] {0x40000000, 0x40000000});
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Voxy 在這個範圍內記錄了幾個不是空氣的方塊。 */
    private static int storedBlocks(int x0, int y0, int z0, int x1, int y1, int z1) {
        try {
            Object system = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem").getMethod("getNullable").invoke(null);
            Object engine = system.getClass().getMethod("getEngine").invoke(system);
            Method acquire = engine.getClass().getMethod("acquireIfExists", int.class, int.class, int.class, int.class);
            Method isAir = Class.forName("me.cortex.voxy.common.world.other.Mapper").getMethod("isAir", long.class);
            int count = 0;
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        Object section = acquire.invoke(engine, 0, x >> 5, y >> 5, z >> 5);
                        if (section != null) {
                            long[] voxels = (long[]) section.getClass().getMethod("_unsafeGetRawDataArray").invoke(section);
                            count += (boolean) isAir.invoke(null, voxels[(y & 31) << 10 | (z & 31) << 5 | x & 31]) ? 0 : 1;
                            section.getClass().getMethod("release").invoke(section);
                        }
                    }
                }
            }
            return count;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String maskState() {
        return client(() -> {
            try {
                Object system = Class.forName("me.cortex.voxy.client.core.IGetVoxyRenderSystem").getMethod("getNullable").invoke(null);
                Object bounds = system.getClass().getField("chunkBoundRenderer").get(system);
                java.lang.reflect.Field index = bounds.getClass().getDeclaredField("chunk2idx");
                index.setAccessible(true);
                it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap sections = (it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap) index.get(bounds);
                Vec3 eye = player().getEyePosition();
                int decoded = 0;
                for (long packed : sections.keySet()) {
                    decoded += Math.abs(net.minecraft.core.SectionPos.x(packed) * 16.0 - eye.x) < 400 && Math.abs(net.minecraft.core.SectionPos.z(packed) * 16.0 - eye.z) < 400 ? 1 : 0;
                }
                Object viewport = system.getClass().getMethod("getViewport").invoke(system);
                java.lang.reflect.Field field = null;
                for (Class<?> type = viewport.getClass(); field == null; type = type.getSuperclass()) {
                    for (java.lang.reflect.Field candidate : type.getDeclaredFields()) {
                        field = candidate.getName().equals("depthBoundingBuffer") ? candidate : field;
                    }
                }
                field.setAccessible(true);
                Object texture = field.get(viewport).getClass().getMethod("getDepthTex").invoke(field.get(viewport));
                int id = texture.getClass().getField("id").getInt(texture);
                int width = (int) texture.getClass().getMethod("getWidth").invoke(texture);
                int height = (int) texture.getClass().getMethod("getHeight").invoke(texture);
                java.nio.FloatBuffer depth = org.lwjgl.system.MemoryUtil.memAllocFloat(width * height);
                org.lwjgl.opengl.GL45C.glGetTextureImage(id, 0, org.lwjgl.opengl.GL11C.GL_DEPTH_COMPONENT, org.lwjgl.opengl.GL11C.GL_FLOAT, depth);
                int covered = 0;
                for (int i = 0; i < width * height; i++) {
                    covered += depth.get(i) != 0 && depth.get(i) != 1 ? 1 : 0;
                }
                org.lwjgl.system.MemoryUtil.memFree(depth);
                return sections.size() + " loaded sections, " + decoded + " near the player, mask covers "
                        + Math.round(100.0 * covered / (width * height)) + "% of " + width + "x" + height;
            } catch (ReflectiveOperationException e) {
                return e.toString();
            }
        });
    }
}
