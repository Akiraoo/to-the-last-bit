package me.percydan.borderremover;

import net.minecraft.world.phys.AABB;

/**
 * 碰撞計算的容許誤差。原版固定用 1.0E-7，座標超過 2 的 30 次方後比 double 的刻度還小，等於沒有誤差可用，
 * 貼著牆往 +X、+Z 走就會穿過去。這裡改成 1.0E-7 和兩個刻度之中較大的那個。
 */
public final class CollisionPrecision {
    /** 從這裡開始，兩個刻度才會大於 1.0E-7；更近的地方結果和原版完全相同。 */
    private static final double FAR = 1 << 28;

    private CollisionPrecision() {
    }

    public static double scale(double original, AABB box) {
        double x = Math.max(Math.abs(box.minX), Math.abs(box.maxX));
        double z = Math.max(Math.abs(box.minZ), Math.abs(box.maxZ));
        return scale(original, x, z);
    }

    /** 保留 {@code original} 的正負號，大小依 {@code a}、{@code b} 之中絕對值較大的座標放大。 */
    public static double scale(double original, double a, double b) {
        double far = Math.max(Math.abs(a), Math.abs(b));
        return far < FAR ? original : Math.copySign(Math.max(Math.abs(original), 2 * Math.ulp(far)), original);
    }
}
