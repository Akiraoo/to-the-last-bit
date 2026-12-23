package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.util.ArrayList;
import java.util.List;

/** 一般世界產生區塊的速度。裝模組與不裝模組各跑一次，比較兩邊的數字。 */
final class SpeedChecks {
    private SpeedChecks() {
    }

    static void run(String world, long seed) {
        createWorld(world, seed);
        command("gamemode spectator");
        List<Long> times = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            int x = 32_000 + i * 6_400;
            int z = -32_000;
            long start = System.nanoTime();
            command("forceload add " + x + " " + z + " " + (x + 255) + " " + (z + 255));
            require("256 chunks", 120_000, () -> server(() -> loaded(x >> 4, z >> 4)));
            times.add((System.nanoTime() - start) / 1_000_000);
            command("forceload remove all");
            sleep(1500);
        }
        info("milliseconds for 256 new chunks", times);
        // 前幾輪還在暖機，不列入
        info("average of the last 5", times.subList(4, 9).stream().mapToLong(Long::longValue).average().orElseThrow());
    }

    private static boolean loaded(int chunkX, int chunkZ) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                if (serverLevel().getChunkSource().getChunkNow(chunkX + x, chunkZ + z) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
