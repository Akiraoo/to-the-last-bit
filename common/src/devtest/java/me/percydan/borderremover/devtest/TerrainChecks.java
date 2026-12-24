package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import me.percydan.borderremover.config.StartupOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

/** 地形選項，在一般世界裡測。 */
final class TerrainChecks {
    private static final int BOTTOM = -64;
    private static final int TOP = 320;

    private TerrainChecks() {
    }

    /** 遠地之境加上平移：遠地之境移到出生點旁，X 小於 5 是正常地形、大於 5 是遠地之境。 */
    static void run() {
        options(true, false, 784_426);
        surveyAt(0, -200);
    }

    /** 設定檔讀到的選項對不對，shardFarlands 有沒有照設定生效。只看噪聲本身，超平坦世界也能測。 */
    static void options(boolean farlands, boolean shard, int offset) {
        check("options are read from the file", StartupOptions.ACTIVE.equals(new StartupOptions(farlands, shard, offset)), StartupOptions.ACTIVE);
        double near = shardError(1 << 12);
        double far = shardError(1 << 25);
        check("shardFarlands is " + (shard ? "on" : "off"), near < 1.0E-6 && (shard ? far > 0.01 : far < 1.0E-6), near + " near, " + far + " far");
    }

    /** 只開 enableFarlands，直接到起點看，並拍一張照片。 */
    static void survey() {
        options(true, false, 0);
        surveyAt(12_550_821, 0);
        command("tp @s 12550740 150 -40 -60 10");
        fly(true);
        sleep(6000);
        screenshot("farlands");
    }

    /** 噪聲每 256 格重複一次，所以隔這麼遠取樣應該相同；開了 shardFarlands，遠處會因為精度不足而不同。 */
    private static double shardError(int distance) {
        ImprovedNoise noise = new ImprovedNoise(RandomSource.create(20261224L));
        double worst = 0;
        for (int i = 0; i < 64; i++) {
            double x = 0.3 + i * 1.37;
            worst = Math.max(worst, Math.abs(noise.noise(x + distance, 0.4, 0.7) - noise.noise(x, 0.4, 0.7)));
        }
        return worst;
    }

    private static void surveyAt(int x, int z) {
        String teleport = "tp @s " + x + " 300 " + z;
        command(teleport);
        fly(true);
        int radius = 7 * 16;
        boolean loaded = waitFor(90_000, () -> server(() -> {
            for (int dx = -radius; dx <= radius; dx += 16) {
                if (serverLevel().getChunkSource().getChunkNow((x + dx) >> 4, z >> 4) == null) {
                    return false;
                }
            }
            return true;
        }));
        command(teleport);
        check("terrain is generated", loaded, x + "," + z);

        BlockState[][] slice = slice(x - radius, z, radius * 2);
        writeSlice("slice_" + x, slice);
        double before = solidAboveSea(slice, 0, radius - 16);
        double beyond = solidAboveSea(slice, radius + 16, radius * 2);
        check("terrain before the Far Lands is normal", before < 25, String.format(Locale.ROOT, "%.1f%% solid between y 63 and 240", before));
        check("the Far Lands are there, and not one solid block", beyond > 25 && beyond < 90, String.format(Locale.ROOT, "%.1f%% solid between y 63 and 240", beyond));
        double same = compareWithOldRule(x + 48, z);
        check("the Far Lands follow the pre-1.18 rule", same > 85, String.format(Locale.ROOT, "%.1f%% of the blocks match", same));
    }

    private static BlockState[][] slice(int fromX, int z, int length) {
        return server(() -> {
            BlockState[][] states = new BlockState[length][TOP - BOTTOM];
            for (int i = 0; i < length; i++) {
                int x = fromX + i;
                LevelChunk chunk = serverLevel().getChunkSource().getChunkNow(x >> 4, z >> 4);
                for (int y = BOTTOM; chunk != null && y < TOP; y++) {
                    states[i][y - BOTTOM] = chunk.getBlockState(at(x, y, z));
                }
            }
            return states;
        });
    }

    /**
     * 和 1.18 以前的規則逐格比對：每 4×8×4 格取一次地形噪聲，格點之間內插，正的是石頭、負的是空氣。
     * 高度修正在溢位後可以忽略。洞穴、峽谷、樹木仍會造成少量差異，所以不會剛好 100%。
     */
    private static double compareWithOldRule(int centerX, int centerZ) {
        return server(() -> {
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
                            total++;
                            same += expected == isSolid(chunk.getBlockState(new BlockPos(cellX + dx, cellY + dy, cellZ + dz))) ? 1 : 0;
                        }
                    }
                }
            }
            return 100.0 * same / Math.max(1, total);
        });
    }

    private static boolean isSolid(BlockState state) {
        return !state.isAir() && !state.is(Blocks.WATER) && !state.is(Blocks.LAVA);
    }

    private static double solidAboveSea(BlockState[][] slice, int from, int to) {
        int solid = 0;
        int cells = 0;
        for (int i = from; i < to; i++) {
            for (int y = 63; y < 240; y++) {
                BlockState state = slice[i][y - BOTTOM];
                cells += state != null ? 1 : 0;
                solid += state != null && isSolid(state) ? 1 : 0;
            }
        }
        return 100.0 * solid / Math.max(1, cells);
    }

    private static void writeSlice(String name, BlockState[][] slice) {
        BufferedImage image = new BufferedImage(slice.length * 2, (TOP - BOTTOM) * 2, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < image.getWidth(); px++) {
            for (int py = 0; py < image.getHeight(); py++) {
                BlockState state = slice[px / 2][(image.getHeight() - 1 - py) / 2];
                image.setRGB(px, py, state == null ? 0xFF00FF : state.isAir() ? 0xCFE6FF : state.is(Blocks.WATER) ? 0x3355DD : state.is(Blocks.LAVA) ? 0xFF7700
                        : state.is(Blocks.STONE) ? 0x808080 : state.is(Blocks.DEEPSLATE) ? 0x45454D : 0x5A8A3A);
            }
        }
        try {
            ImageIO.write(image, "png", outputDir().resolve(name + ".png").toFile());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
