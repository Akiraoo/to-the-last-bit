package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** 在很遠的地方把每一種結構都找出來、走過去讓它實際生成。 */
final class StructureChecks {
    private static final int RADIUS = 4;

    private StructureChecks() {
    }

    static void run(String world, long seed, int x) {
        createWorld(world, seed);
        clientRun(() -> MC.options.renderDistance().set(6));
        BorderChecks.widenBorder();
        fly(true);
        for (String dimension : System.getProperty("borderremover.devtest.dims", "overworld,the_nether,the_end").split(",")) {
            visit(dimension, x);
        }
    }

    private static void visit(String dimension, int x) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.ResourceLocation.withDefaultNamespace(dimension));
        List<Holder.Reference<Structure>> structures = server(() -> {
            Registry<Structure> registry = MC.getSingleplayerServer().registryAccess().registryOrThrow(Registries.STRUCTURE);
            return new ArrayList<>(registry.holders().toList());
        });
        int parts = Integer.getInteger("borderremover.devtest.parts", 1);
        int part = Integer.getInteger("borderremover.devtest.part", 0);
        int index = 0;
        StringBuilder missing = new StringBuilder();
        for (Holder.Reference<Structure> structure : structures) {
            boolean here = server(() -> {
                ServerLevel level = MC.getSingleplayerServer().getLevel(key);
                return level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().stream().anyMatch(structure.value().biomes()::contains);
            });
            if (!here || index++ % parts != part) {
                continue;
            }
            String name = structure.key().location().getPath();
            BlockPos found = server(() -> {
                ServerLevel level = MC.getSingleplayerServer().getLevel(key);
                Pair<BlockPos, Holder<Structure>> result = level.getChunkSource().getGenerator()
                        .findNearestMapStructure(level, HolderSet.direct(structure), new BlockPos(x, 64, x), 48, false);
                return result == null ? null : result.getFirst();
            });
            if (found == null || Math.abs((long) found.getX() - x) > 100_000) {
                missing.append(name).append(' ');
                continue;
            }
            command("execute in minecraft:" + dimension + " run tp @s " + found.getX() + " 180 " + found.getZ());
            long start = System.currentTimeMillis();
            boolean loaded = false;
            while (!loaded && System.currentTimeMillis() - start < 40_000) {
                sleep(250);
                loaded = server(() -> {
                    ServerLevel level = MC.getSingleplayerServer().getLevel(key);
                    for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                        for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                            if (level.getChunkSource().getChunkNow((found.getX() >> 4) + dx, (found.getZ() >> 4) + dz) == null) {
                                return false;
                            }
                        }
                    }
                    return true;
                });
            }
            String detail = server(() -> {
                ServerLevel level = MC.getSingleplayerServer().getLevel(key);
                LevelChunk chunk = level.getChunkSource().getChunkNow(found.getX() >> 4, found.getZ() >> 4);
                if (chunk == null) {
                    return "BAD no chunk";
                }
                StructureStart piece = level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk), structure.value(), chunk);
                if (piece == null || !piece.isValid()) {
                    return "BAD no start";
                }
                BoundingBox box = piece.getBoundingBox();
                ChunkPos at = chunk.getPos();
                long far = Math.max(Math.max(Math.abs((long) box.minX() - at.getMinBlockX()), Math.abs((long) box.maxX() - at.getMinBlockX())),
                        Math.max(Math.abs((long) box.minZ() - at.getMinBlockZ()), Math.abs((long) box.maxZ() - at.getMinBlockZ())));
                return (far > 260 ? "BAD " : "") + piece.getPieces().size() + " pieces, reaches " + far + " blocks, y " + box.minY() + ".." + box.maxY();
            });
            check(dimension + " " + name, loaded && !detail.startsWith("BAD"), found.toShortString() + " " + detail + ", " + (System.currentTimeMillis() - start) + " ms");
        }
        info(dimension + " not found nearby", missing.toString());
    }
}
