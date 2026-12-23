package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;

/** 到遠地之境起點附近產生地形，輸出剖面圖與統計，供人判讀。 */
final class FarLandsChecks {
    private static final int BOTTOM = -64;
    private static final int TOP = 320;

    private FarLandsChecks() {
    }

    /** {@code borderremover.devtest.spots} 是以分號分隔的「x,z」或「x,z,維度」清單。 */
    static void survey(String world, long seed) {
        createWorld(world, seed);
        BorderChecks.widenBorder();
        for (String spot : System.getProperty("borderremover.devtest.spots", "12550821,0").split(";")) {
            String[] parts = spot.split(",");
            surveyAt(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()), parts.length > 2 ? parts[2].trim() : "overworld");
        }
    }

    /** 把固定取樣點的地形密度寫成檔案，供不同設定之間逐點比對。 */
    static void density(String world, long seed) {
        createWorld(world, seed);
        java.util.Random random = new java.util.Random(7);
        java.util.List<String> lines = new java.util.ArrayList<>();
        server(() -> {
            var density = serverLevel().getChunkSource().randomState().router().finalDensity();
            for (int i = 0; i < 20_000; i++) {
                int x = random.nextInt(-12_550_000, 12_550_000);
                int z = random.nextInt(-12_550_000, 12_550_000);
                int y = random.nextInt(-60, 200);
                double value = density.compute(new DensityFunction.SinglePointContext(x, y, z));
                lines.add(x + "," + y + "," + z + "," + value);
            }
            return null;
        });
        try {
            java.nio.file.Files.write(outputDir().resolve("density.csv"), lines);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        info("density samples", lines.size());
    }

    private static void surveyAt(int x, int z, String dimension) {
        String place = (dimension.equals("overworld") ? "" : dimension + "_") + x + "_" + z;
        String teleport = "execute in minecraft:" + dimension + " run tp @s " + x + " 300 " + z;
        command(teleport);
        waitFor(20_000, () -> client(() -> clientLevel() != null && clientLevel().dimension().location().getPath().equals(dimension)));
        fly(true);
        BorderChecks.waitForChunk(x, z);
        command(teleport);
        fly(true);
        int radius = 8 * 16;
        boolean loaded = waitFor(60_000, () -> server(() -> {
            for (int dx = -radius; dx <= radius; dx += 16) {
                if (serverLevel().getChunkSource().getChunkNow((x + dx) >> 4, z >> 4) == null) {
                    return false;
                }
            }
            return true;
        }));
        info(place + " loaded", loaded);

        BlockState[][] slice = slice(x - radius, z, 1, 0, radius * 2);
        info(place + " west half", stats(slice, 0, radius));
        info(place + " east half", stats(slice, radius, radius * 2));
        writeSlice("slice_" + place, slice);
        writeSlice("slicez_" + place, slice(x + 40, z - radius, 0, 1, radius * 2));
        if (!dimension.equals("overworld")) {
            return;
        }

        // 遠地之境相對於這個地點的方向
        int dirX = Math.abs(x) >= 10_000_000 ? Integer.signum(x) : Math.abs(z) >= 10_000_000 ? 0 : 1;
        int dirZ = Math.abs(z) >= 10_000_000 ? Integer.signum(z) : 0;
        compareWithOldRule(x + dirX * 48, z + dirZ * 48);
        // 面向遠地之境拍兩張：斜角與正面
        double yaw = -Math.toDegrees(Math.atan2(dirX, dirZ));
        teleportFlying(x - dirX * 70 - dirZ * 40, 175, z - dirZ * 70 - dirX * 40, " " + plain(yaw + 30) + " 12");
        sleep(1000);
        screenshot("view_" + place);
        teleportFlying(x - dirX * 90, 125, z - dirZ * 90, " " + plain(yaw) + " 0");
        sleep(1000);
        screenshot("front_" + place);
    }

    private static BlockState[][] slice(int fromX, int fromZ, int stepX, int stepZ, int length) {
        return server(() -> {
            BlockState[][] states = new BlockState[length][TOP - BOTTOM];
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int i = 0; i < length; i++) {
                int x = fromX + i * stepX;
                int z = fromZ + i * stepZ;
                LevelChunk chunk = serverLevel().getChunkSource().getChunkNow(x >> 4, z >> 4);
                for (int y = BOTTOM; chunk != null && y < TOP; y++) {
                    states[i][y - BOTTOM] = chunk.getBlockState(pos.set(x, y, z));
                }
            }
            return states;
        });
    }

    /**
     * 和 1.18 以前的規則逐格比對：每 4×8×4 格取一次地形噪聲，格點之間內插，正的是石頭、負的是空氣。
     * 高度修正在溢位後可以忽略。洞穴、峽谷、樹木仍會造成少量差異，所以不會剛好 100%。
     */
    private static void compareWithOldRule(int centerX, int centerZ) {
        String result = server(() -> {
            BlendedNoise[] noise = new BlendedNoise[1];
            serverLevel().getChunkSource().randomState().router().finalDensity().mapAll(function -> {
                if (function instanceof BlendedNoise blended) {
                    noise[0] = blended;
                }
                return function;
            });
            int originX = (centerX - 32) & ~3;
            int originZ = (centerZ - 32) & ~3;
            int total = 0;
            int same = 0;
            int expectedSolid = 0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int cellX = originX; cellX < originX + 64; cellX += 4) {
                for (int cellZ = originZ; cellZ < originZ + 64; cellZ += 4) {
                    LevelChunk chunk = serverLevel().getChunkSource().getChunkNow(cellX >> 4, cellZ >> 4);
                    for (int cellY = -32; chunk != null && cellY < 232; cellY += 8) {
                        double[] corner = new double[8];
                        for (int i = 0; i < 8; i++) {
                            corner[i] = noise[0].compute(new DensityFunction.SinglePointContext(
                                    cellX + (i & 1) * 4, cellY + (i >> 1 & 1) * 8, cellZ + (i >> 2) * 4));
                        }
                        for (int i = 0; i < 4 * 8 * 4; i++) {
                            int dx = i & 3;
                            int dz = i >> 2 & 3;
                            int dy = i >> 4;
                            boolean expected = Mth.lerp3(dx / 4.0, dy / 8.0, dz / 4.0, corner[0], corner[1], corner[2], corner[3],
                                    corner[4], corner[5], corner[6], corner[7]) > 0.0;
                            BlockState state = chunk.getBlockState(pos.set(cellX + dx, cellY + dy, cellZ + dz));
                            total++;
                            expectedSolid += expected ? 1 : 0;
                            same += expected == (!state.isAir() && state.getFluidState().isEmpty()) ? 1 : 0;
                        }
                    }
                }
            }
            return String.format(Locale.ROOT, "%.1f%% of %d blocks match; the old rule expects %.1f%% solid",
                    100.0 * same / Math.max(1, total), total, 100.0 * expectedSolid / Math.max(1, total));
        });
        info(centerX + "," + centerZ + " compared with the pre-1.18 rule", result);
    }

    /** 海平面以上的實心比例最能看出是否變成整塊石頭；正常地形遠低於 50%。 */
    private static String stats(BlockState[][] slice, int from, int to) {
        int solidAbove = 0;
        int cellsAbove = 0;
        int solidBelow = 0;
        int cellsBelow = 0;
        int highest = BOTTOM;
        int lowestTop = TOP;
        for (int i = from; i < to; i++) {
            int top = BOTTOM;
            for (int y = BOTTOM; y < TOP; y++) {
                BlockState state = slice[i][y - BOTTOM];
                if (state == null) {
                    continue;
                }
                boolean solid = !state.isAir() && state.getFluidState().isEmpty();
                if (y >= 63 && y < 240) {
                    cellsAbove++;
                    solidAbove += solid ? 1 : 0;
                } else if (y < 63) {
                    cellsBelow++;
                    solidBelow += solid ? 1 : 0;
                }
                if (solid) {
                    top = y;
                }
            }
            highest = Math.max(highest, top);
            lowestTop = Math.min(lowestTop, top);
        }
        return String.format(Locale.ROOT, "solid y63-240: %.1f%%, solid below y63: %.1f%%, surface height %d..%d",
                100.0 * solidAbove / Math.max(1, cellsAbove), 100.0 * solidBelow / Math.max(1, cellsBelow), lowestTop, highest);
    }

    private static void writeSlice(String name, BlockState[][] slice) {
        int scale = 3;
        BufferedImage image = new BufferedImage(slice.length * scale, (TOP - BOTTOM) * scale / 2, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < image.getWidth(); px++) {
            for (int py = 0; py < image.getHeight(); py++) {
                int y = (image.getHeight() - 1 - py) * 2 / scale;
                image.setRGB(px, py, color(slice[px / scale][y]));
            }
        }
        try {
            ImageIO.write(image, "png", outputDir().resolve(name + ".png").toFile());
            info("slice", name + ".png");
        } catch (IOException e) {
            crashed(e);
        }
    }

    private static int color(BlockState state) {
        if (state == null) {
            return 0xFF00FF;
        }
        if (state.isAir()) {
            return 0xCFE6FF;
        }
        if (state.is(Blocks.WATER)) {
            return 0x3355DD;
        }
        if (state.is(Blocks.LAVA)) {
            return 0xFF7700;
        }
        if (state.is(Blocks.BEDROCK)) {
            return 0x101010;
        }
        if (state.is(Blocks.DEEPSLATE)) {
            return 0x45454D;
        }
        if (state.is(Blocks.STONE)) {
            return 0x808080;
        }
        return state.getMapColor(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
    }
}
