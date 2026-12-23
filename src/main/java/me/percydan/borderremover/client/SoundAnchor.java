package me.percydan.borderremover.client;

import net.minecraft.world.phys.Vec3;

/**
 * 音效引擎只收 float 座標，在一億格處每 8 格才有一個刻度，聲音的方向與大小會亂跳。
 * 離原點很遠時，改傳相對於玩家身邊某個基準點的座標。只會在音效執行緒上使用。
 */
public final class SoundAnchor {
    /** 原版到得了的地方維持原版的算法。 */
    private static final double FAR = 30_000_000;
    /** 離基準點這麼遠才換新的，float 在這個範圍內的誤差不到 0.1 格。 */
    private static final double RANGE = 1 << 20;

    private static double anchorX;
    private static double anchorZ;

    private SoundAnchor() {
    }

    public static Vec3 forListener(Vec3 position) {
        if (Math.abs(position.x) < FAR && Math.abs(position.z) < FAR) {
            anchorX = 0;
            anchorZ = 0;
        } else if (Math.abs(position.x - anchorX) > RANGE || Math.abs(position.z - anchorZ) > RANGE) {
            anchorX = Math.rint(position.x);
            anchorZ = Math.rint(position.z);
        }
        return position.subtract(anchorX, 0, anchorZ);
    }

    /** 介面音效的座標是相對於玩家的小數值，離基準點很遠，不能再減一次。 */
    public static Vec3 forSource(Vec3 position) {
        boolean nearAnchor = Math.abs(position.x - anchorX) < RANGE * 2 && Math.abs(position.z - anchorZ) < RANGE * 2;
        return nearAnchor ? position.subtract(anchorX, 0, anchorZ) : position;
    }
}
