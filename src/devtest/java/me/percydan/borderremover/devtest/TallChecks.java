package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** 主世界高度 1088 的地圖（用資料包改寫維度類型，和 WorldPainter 地圖的做法相同），在遠處檢查最高與最低的方塊。 */
final class TallChecks {
    private static final int BOTTOM = -64;
    private static final int HEIGHT = 1088;
    private static final int TOP = BOTTOM + HEIGHT - 1;
    private static final int FLOOR = 999;
    private static final String DIMENSION_TYPE = """
            {
              "ambient_light": 0.0,
              "bed_works": true,
              "coordinate_scale": 1.0,
              "effects": "minecraft:overworld",
              "has_ceiling": false,
              "has_raids": true,
              "has_skylight": true,
              "height": %d,
              "infiniburn": "#minecraft:infiniburn_overworld",
              "logical_height": %d,
              "min_y": %d,
              "monster_spawn_block_light_limit": 0,
              "monster_spawn_light_level": {"type": "minecraft:uniform", "max_inclusive": 7, "min_inclusive": 0},
              "natural": true,
              "piglin_safe": false,
              "respawn_anchor_works": false,
              "ultrawarm": false
            }
            """.formatted(HEIGHT, HEIGHT, BOTTOM);

    private TallChecks() {
    }

    static void run(String world, long seed) {
        writeDataPack(MC.getLevelSource().getLevelPath(world).resolve("datapacks").resolve("tall"));
        createWorld(world, seed);
        check("overworld is " + HEIGHT + " blocks high", server(() -> serverLevel().getHeight()) == HEIGHT && client(() -> clientLevel().getHeight()) == HEIGHT,
                "server " + server(() -> serverLevel().getHeight()) + ", client " + client(() -> clientLevel().getHeight()));
        BorderChecks.widenBorder();
        for (int x : new int[] {99_999_900, -249_999_900}) {
            build(x);
            String before = lights(x);
            check(x + " light at the top, at the bottom and in a sealed room", before.equals(LIGHTS + " / " + LIGHTS), before);
            screenshot("tall_" + x);
            leaveWorld();
            openWorld(world);
            BorderChecks.waitForChunk(x, 0);
            sleep(1500);
            check(x + " position survives save and reload", BorderChecks.clientPos().startsWith(pos(x + 0.5, FLOOR + 1, 0.5)), BorderChecks.clientPos());
            check(x + " blocks survive save and reload", blocks(x).equals("true true true true / true true true true"), blocks(x));
            check(x + " light survives save and reload", lights(x).equals(before), lights(x));
        }
    }

    private static void build(int x) {
        command("tp @s " + x + " " + (FLOOR + 1) + " 0");
        fly(true);
        check(x + " chunk loads", BorderChecks.waitForChunk(x, 0), BorderChecks.clientPos());
        int ground = server(() -> serverLevel().getHeight(Heightmap.Types.OCEAN_FLOOR, x + 30, 30));
        check(x + " terrain is generated", ground > BOTTOM && ground < 320, "ground at y " + ground);
        command("fill " + (x - 10) + " " + FLOOR + " -10 " + (x + 10) + " " + FLOOR + " 10 minecraft:stone");
        command("tp @s " + x + " " + (FLOOR + 1) + " 0");
        fly(false);
        waitFor(3000, () -> client(() -> player().onGround()));
        check(x + " stands at y " + (FLOOR + 1), client(() -> player().onGround()), BorderChecks.clientPos());
        BorderChecks.placeAndBreak(x + "", x, 0);

        command("fill " + (x + 3) + " " + (FLOOR + 1) + " -2 " + (x + 7) + " " + (FLOOR + 5) + " 2 minecraft:stone hollow");
        command("setblock " + (x + 5) + " " + (FLOOR + 2) + " 0 minecraft:torch");
        command("setblock " + (x - 5) + " " + TOP + " 0 minecraft:glowstone");
        command("setblock " + (x - 5) + " " + (BOTTOM + 1) + " 0 minecraft:air");
        command("setblock " + (x - 5) + " " + BOTTOM + " 0 minecraft:glowstone");
        String tooHigh = command("setblock " + (x - 5) + " " + (TOP + 1) + " 0 minecraft:glowstone");
        check(x + " blocks at the highest and lowest position", waitFor(3000, () -> blocks(x).equals("true true true true / true true true true")),
                blocks(x) + " | one higher: " + tooHigh);
        for (int y : new int[] {TOP, BOTTOM}) {
            BlockPos pos = at(x - 5, y, 0);
            check(x + " y " + y + " packs and unpacks", BlockPos.of(pos.asLong()).equals(pos), BlockPos.of(pos.asLong()));
        }

        command("summon minecraft:cow " + (x - 3) + " " + (FLOOR + 1) + " 5 {PersistenceRequired:1b}");
        AABB box = new AABB(at(x, FLOOR, 0)).inflate(12);
        check(x + " mob at y " + (FLOOR + 1), waitFor(3000, () -> server(() -> serverLevel().getEntities(EntityType.COW, box, e -> true).size()) == 1
                && client(() -> clientLevel().getEntities(EntityType.COW, box, e -> true).size()) == 1), "server and client");
        waitFor(8000, () -> lights(x).equals(LIGHTS + " / " + LIGHTS));
    }

    private static String blocks(int x) {
        return server(() -> blocks(serverLevel(), x)) + " / " + client(() -> blocks(clientLevel(), x));
    }

    private static String blocks(Level level, int x) {
        return level.getBlockState(at(x, FLOOR, 0)).is(Blocks.STONE) + " " + level.getBlockState(at(x + 5, FLOOR + 2, 0)).is(Blocks.TORCH)
                + " " + level.getBlockState(at(x - 5, TOP, 0)).is(Blocks.GLOWSTONE) + " " + level.getBlockState(at(x - 5, BOTTOM, 0)).is(Blocks.GLOWSTONE);
    }

    /** 密室裡的火把與相鄰格、密室天空光、最高一格下方兩格、最低一格上方，以及室外的天空光。 */
    private static final String LIGHTS = "14 13 0 14 13 14 15";

    private static String lights(int x) {
        return server(() -> lights(serverLevel(), x)) + " / " + client(() -> lights(clientLevel(), x));
    }

    private static String lights(Level level, int x) {
        return level.getBrightness(LightLayer.BLOCK, at(x + 5, FLOOR + 2, 0)) + " " + level.getBrightness(LightLayer.BLOCK, at(x + 6, FLOOR + 2, 0))
                + " " + level.getBrightness(LightLayer.SKY, at(x + 5, FLOOR + 3, 0)) + " " + level.getBrightness(LightLayer.BLOCK, at(x - 5, TOP - 1, 0))
                + " " + level.getBrightness(LightLayer.BLOCK, at(x - 5, TOP - 2, 0)) + " " + level.getBrightness(LightLayer.BLOCK, at(x - 5, BOTTOM + 1, 0))
                + " " + level.getBrightness(LightLayer.SKY, at(x - 8, FLOOR + 1, 8));
    }

    private static void writeDataPack(Path pack) {
        try {
            Path file = pack.resolve("data/minecraft/dimension_type/overworld.json");
            Files.createDirectories(file.getParent());
            Files.writeString(file, DIMENSION_TYPE);
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\": {\"pack_format\": 48, \"description\": \"tall overworld\"}}");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
