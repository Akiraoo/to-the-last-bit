package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.command;
import static me.percydan.borderremover.devtest.Driver.createWorld;
import static me.percydan.borderremover.devtest.Driver.info;
import static me.percydan.borderremover.devtest.Driver.require;
import static me.percydan.borderremover.devtest.Driver.server;
import static me.percydan.borderremover.devtest.Driver.serverLevel;
import static me.percydan.borderremover.devtest.Driver.sleep;

import java.util.Arrays;
import java.util.TreeSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** 沒有放寬邊界的世界裡，裝與不裝這個模組產生的區塊要一模一樣。這裡只輸出雜湊值，由腳本比對兩次執行的結果。 */
final class SameChecks {
    /** 一般距離、很遠、舊版遠地之境的起點旁，以及原版邊界的角落。 */
    private static final int[][] SPOTS = {{3_000, 3_000}, {-12_000, 9_000}, {5_000_000, -7_000_000}, {12_551_000, 3_000}, {-29_999_800, 29_999_800}};
    private static final int CHUNKS = 9;

    private SameChecks() {
    }

    static void run(String world, long seed) {
        createWorld(world, seed);
        // 流水和掉落的沙子會隨時間改變地形
        command("tick freeze");
        for (int[] spot : SPOTS) {
            int chunkX = spot[0] >> 4;
            int chunkZ = spot[1] >> 4;
            int size = (CHUNKS - 1) * 16;
            command("forceload add " + spot[0] + " " + spot[1] + " " + (spot[0] + size) + " " + (spot[1] + size));
            require("chunks", 120_000, () -> server(() -> loaded(chunkX, chunkZ)));
            sleep(1500);
            // 最外圈的鄰居還沒完成，光照可能還會變
            for (int x = 1; x < CHUNKS - 1; x++) {
                for (int z = 1; z < CHUNKS - 1; z++) {
                    int cx = chunkX + x;
                    int cz = chunkZ + z;
                    info("chunk " + cx + "," + cz, server(() -> describe(serverLevel(), cx, cz)));
                }
            }
            command("forceload remove all");
        }
    }

    private static boolean loaded(int chunkX, int chunkZ) {
        for (int x = 0; x < CHUNKS; x++) {
            for (int z = 0; z < CHUNKS; z++) {
                if (serverLevel().getChunkSource().getChunkNow(chunkX + x, chunkZ + z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static String describe(ServerLevel level, int chunkX, int chunkZ) {
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        long blocks = 0;
        long biomes = 0;
        long light = 0;
        int y = level.getMinSection();
        for (LevelChunkSection section : chunk.getSections()) {
            for (int i = 0; i < 4096; i++) {
                blocks = blocks * 31 + Block.getId(section.getBlockState(i & 15, i >> 8, i >> 4 & 15));
            }
            for (int i = 0; i < 64; i++) {
                biomes = biomes * 31 + section.getNoiseBiome(i & 3, i >> 4, i >> 2 & 3).unwrapKey().orElseThrow().location().hashCode();
            }
            for (LightLayer layer : LightLayer.values()) {
                DataLayer data = level.getLightEngine().getLayerListener(layer).getDataLayerData(SectionPos.of(chunkX, y, chunkZ));
                light = light * 31 + (data == null ? 7 : Arrays.hashCode(data.getData()));
            }
            y++;
        }
        TreeSet<String> structures = new TreeSet<>();
        chunk.getAllReferences().forEach((structure, references) ->
                structures.add(level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure) + "=" + new TreeSet<>(references)));
        return "blocks " + Long.toHexString(blocks) + " biomes " + Long.toHexString(biomes) + " light " + Long.toHexString(light)
                + " structures " + Integer.toHexString(structures.hashCode());
    }
}
