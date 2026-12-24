package me.percydan.borderremover;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;

/**
 * 放寬後的邊界數值，彼此的間距與原版相同：邊界 &lt; 玩家上限 &lt; 世界上限。
 *
 * <p>BlockPos 打包成 long 時 X/Z 各 26 位元，硬上限是 ±33,554,432。這裡留約 4,400 格的餘裕，
 * 讓站在最外圍時，視距與世界生成所需的外圍區塊仍落在硬上限內。
 */
public final class WorldLimits {
    /** 世界邊界（world border）離原點最遠的位置（原版 29,999,984）。 */
    public static final int BORDER = 33_550_000;

    /** 原版的世界邊界上限，既有世界的邊界一定落在這個範圍內。 */
    public static final int VANILLA_BORDER = 29_999_984;

    /** {@code /worldborder set} 可接受的最大直徑（原版 59,999,968）。 */
    public static final double BORDER_SIZE = BORDER * 2.0;

    /** 可以放置方塊、傳送的範圍（原版 30,000,000）。 */
    public static final int LEVEL = BORDER + 16;

    /** 玩家座標上限（原版 29,999,999）。 */
    public static final double PLAYER = LEVEL - 1;

    /** 從存檔讀取實體時的座標上限（原版 30,000,512）。 */
    public static final double ENTITY_LOAD = LEVEL + 512;

    /**
     * 「無效區塊」代號的座標（原版 1,875,066，也就是方塊座標 30,001,056）。
     * 必須遠離任何可能載入的區塊；它同時也會和方塊座標比較，所以不能只略大於區塊上限。
     */
    public static final int INVALID_CHUNK = Integer.MAX_VALUE;
    /** 原版的世界上限，沒有放寬過邊界的世界仍然適用。 */
    private static final int VANILLA_LEVEL = 30_000_000;

    private WorldLimits() {
    }

    /**
     * 這個世界的邊界是否已經放寬到原版到不了的地方。
     *
     * <p>原版會把玩家壓在 ±29,999,999 以內，這是高速飛行的模組衝過邊界時最後的防線。
     * 所以玩家的座標上限只在真的放寬過的世界才提高，既有世界的行為和原版相同。
     */
    public static boolean isWidened(Level level) {
        if (level == null) {
            return false;
        }
        WorldBorder border = level.getWorldBorder();
        return Math.max(border.getMaxX(), border.getMaxZ()) > VANILLA_BORDER
                || Math.min(border.getMinX(), border.getMinZ()) < -VANILLA_BORDER;
    }

    /** 世界還沒放寬時，把座標限制在原版的範圍內。 */
    public static double clampUnlessWidened(Level level, double value) {
        return isWidened(level) ? value : Mth.clamp(value, -VANILLA_LEVEL, VANILLA_LEVEL);
    }

    /** 位置是否在原版允許傳送的範圍內。 */
    public static boolean isInVanillaWorld(BlockPos pos) {
        return pos.getX() >= -VANILLA_LEVEL && pos.getZ() >= -VANILLA_LEVEL && pos.getX() < VANILLA_LEVEL && pos.getZ() < VANILLA_LEVEL;
    }

    /** 位置是否在放寬後的世界範圍內。 */
    public static boolean isInWorld(BlockPos pos) {
        return pos.getX() >= -LEVEL && pos.getZ() >= -LEVEL && pos.getX() < LEVEL && pos.getZ() < LEVEL;
    }

    /**
     * 邊界的四條邊最遠可以到哪裡。
     *
     * <p>原版會把邊界的四條邊裁切在絕對上限以內。上限放寬後，中心被移動過的舊世界會有一側往外跑，
     * 所以只要直徑和中心仍是原版設得出來的值，就沿用原版的上限，讓既有世界的邊界完全不變。
     */
    public static int edgeLimit(WorldBorder border, double size, int limit) {
        boolean possibleInVanilla = size <= VANILLA_BORDER * 2.0
                && Math.abs(border.getCenterX()) <= VANILLA_BORDER
                && Math.abs(border.getCenterZ()) <= VANILLA_BORDER;
        return possibleInVanilla ? Math.min(limit, VANILLA_BORDER) : limit;
    }

    /** 依原本常數的正負號，換成放寬後的世界上限。 */
    public static int level(int original) {
        return original < 0 ? -LEVEL : LEVEL;
    }

    /** 依原本常數的正負號，換成 {@code limit}。 */
    public static double withSign(double limit, double original) {
        return Math.copySign(limit, original);
    }
}
