package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import me.percydan.borderremover.config.StartupOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** genOffset：地形要正好是平移前的另一處，村莊則要落在平移後的地面上。 */
final class OffsetChecks {
    /** 兩次執行都取樣同一片地形：平移 16,000 格時取樣 x，不平移時取樣 x + 16,000。結果寫成檔案，由外部比對。 */
    private static final int BASE = 16_000;

    private OffsetChecks() {
    }

    static void run(String world, long seed) {
        createWorld(world, seed);
        int offset = StartupOptions.ACTIVE.genOffsetBlocks();
        info("genOffset in blocks", offset);

        List<String> lines = server(() -> {
            ServerLevel level = serverLevel();
            var generator = level.getChunkSource().getGenerator();
            var random = level.getChunkSource().randomState();
            List<String> result = new ArrayList<>();
            for (int i = 0; i < 400; i++) {
                int x = i * 97 - 20_000;
                int z = i * 61 - 12_000;
                int atX = x + BASE - offset;
                int atZ = z + BASE - offset;
                int height = generator.getBaseHeight(atX, atZ, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                var biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(atX), QuartPos.fromBlock(height), QuartPos.fromBlock(atZ), random.sampler());
                result.add(x + " " + z + " " + height + " " + biome.getRegisteredName());
            }
            return result;
        });
        try {
            Files.write(Path.of("devtest-output", "offset-samples.txt"), lines);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        info("terrain samples", lines.size() + ", first " + lines.getFirst());

        BlockPos found = server(() -> serverLevel().findNearestMapStructure(StructureTags.VILLAGE, BlockPos.ZERO, 100, false));
        check("village is found", found != null, found);
        teleportFlying(found.getX(), 200, found.getZ(), " 0 60");
        BorderChecks.waitForChunk(found.getX(), found.getZ());
        sleep(6000);
        server(() -> {
            village(serverLevel(), new ChunkPos(found));
            return null;
        });
        int ground = server(() -> serverLevel().getHeight(Heightmap.Types.WORLD_SURFACE, found.getX(), found.getZ()));
        command("tp @s " + (found.getX() - 30) + " " + (ground + 30) + " " + (found.getZ() - 30) + " -45 35");
        fly(true);
        sleep(5000);
        screenshot("offset_village_" + offset);
    }

    private static void village(ServerLevel level, ChunkPos chunk) {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        for (StructureStart start : level.getChunk(chunk.x, chunk.z).getAllStarts().values()) {
            if (!start.isValid() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece first)) {
                continue;
            }
            // 原版讓起始建築的地面對齊它中心點的地形高度
            BoundingBox box = first.getBoundingBox();
            int expected = generator.getFirstFreeHeight((box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2, Heightmap.Types.WORLD_SURFACE_WG, level, random);
            int actual = box.minY() + first.getGroundLevelDelta();
            check("village start sits on the terrain", expected == actual, "terrain " + expected + ", structure " + actual + ", pieces " + start.getPieces().size());

            int near = 0;
            int total = 0;
            for (var piece : start.getPieces()) {
                BoundingBox b = piece.getBoundingBox();
                int x = (b.minX() + b.maxX()) / 2;
                int z = (b.minZ() + b.maxZ()) / 2;
                if (piece instanceof PoolElementStructurePiece element && level.hasChunk(x >> 4, z >> 4)) {
                    total++;
                    if (Math.abs(b.minY() + element.getGroundLevelDelta() - generator.getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random)) <= 6) {
                        near++;
                    }
                }
            }
            check("village pieces follow the terrain", total > 5 && near >= total * 0.8, near + " of " + total + " within 6 blocks of the terrain");
            return;
        }
        check("village start sits on the terrain", false, "no village start in " + chunk);
    }
}
