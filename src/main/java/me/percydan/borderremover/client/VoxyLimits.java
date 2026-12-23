package me.percydan.borderremover.client;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;

/**
 * 遠景模組 Voxy 的區段編號，X、Z 各只有 24 位元，最遠只表示得了 ±268,435,456 格。
 * 再往外，寫入的資料會繞回來蓋掉別處的遠景，要畫的範圍一碰到界線則會讓整個遊戲當掉。
 * 所以界線外的位置一律不交給它，也不交給替它產生遠景的 Voxy SeedGen。
 */
public final class VoxyLimits {
    private static final int EDGE = 1 << 28;
    /** Voxy 決定要畫哪些地方時，一格的寬度。 */
    public static final int ROOT_SIZE = 512;

    private VoxyLimits() {
    }

    /** 把世界切成寬 {@code size} 的方格（必須是 2 的次方），第 ({@code x}, {@code z}) 格是不是在界線內。 */
    public static boolean contains(int x, int z, int size) {
        int cells = EDGE / size;
        return x >= -cells && x < cells && z >= -cells && z < cells;
    }

    /** 圓心在 ({@code x}, {@code z})、半徑 {@code radius} 格的範圍是不是全在界線外，什麼都畫不到。 */
    public static boolean isBlank(double x, double z, int radius) {
        return Math.abs(x) >= farthest(radius) || Math.abs(z) >= farthest(radius);
    }

    /** 離 {@code centre} 最近、又能讓那個範圍全在界線外的位置。 */
    public static double park(double centre, int radius) {
        return Mth.clamp(centre, -farthest(radius), farthest(radius));
    }

    /** 把區段座標重新打包成原版的格式：X、Z 各 22 位元，超出的部分繞回來。給自己拆解這個數字的著色器用。 */
    public static long vanillaFormat(long section) {
        return (SectionPos.x(section) & 0x3FFFFFL) << 42 | (SectionPos.z(section) & 0x3FFFFFL) << 20 | SectionPos.y(section) & 0xFFFFFL;
    }

    private static double farthest(int radius) {
        return EDGE + (radius + 2.0) * ROOT_SIZE;
    }
}
