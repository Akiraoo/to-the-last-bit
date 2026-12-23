package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

/** 從 1.1.0（上限 ±250,000,000）升級：先用舊版建立世界，再用新版打開同一個世界。 */
final class UpgradeChecks {
    private static final int OLD = 249_999_900;
    private static final int NEW = 2_146_999_000;

    private UpgradeChecks() {
    }

    /** 這一步要在只裝 1.1.0 的遊戲裡執行。 */
    static void create(long seed) {
        createWorld("upgrade", seed);
        command("worldborder set 500000000");
        check("1.1.0 border", server(() -> serverLevel().getWorldBorder().getMaxX()) == 250_000_000, border());
        go(OLD);
        command("fill " + (OLD - 5) + " 199 -5 " + (OLD + 5) + " 199 5 minecraft:stone");
        command("setblock " + (OLD + 3) + " 200 0 minecraft:chest{Items:[{Slot:0b,id:\"minecraft:diamond\",count:7}]}");
        command("summon minecraft:pig " + (OLD + 2) + " 200 3 {NoAI:1b,CustomName:'\"Upgrade\"'}");
        sleep(1000);
        checkThings("made with 1.1.0");
        leaveWorld();
    }

    static void open() {
        openWorld("upgrade");
        check("border is unchanged", server(() -> serverLevel().getWorldBorder().getMaxX()) == 250_000_000, border());
        check("player is where they left", Math.abs(server(() -> serverPlayer().getX()) - (OLD + 0.5)) < 0.01, position());
        BorderChecks.waitForChunk(OLD, 0);
        checkThings("opened with 1.2.0");
        BorderChecks.widenBorder();
        go(NEW);
        command("setblock " + NEW + " 199 0 minecraft:gold_block");
        sleep(500);
        check("can build at the new limit", server(() -> serverLevel().getBlockState(at(NEW, 199, 0)).is(Blocks.GOLD_BLOCK)), position());
        go(OLD);
        checkThings("back from the new limit");
        leaveWorld();
        openWorld("upgrade");
        BorderChecks.waitForChunk(OLD, 0);
        checkThings("reopened");
        go(NEW);
        check("block at the new limit is still there", server(() -> serverLevel().getBlockState(at(NEW, 199, 0)).is(Blocks.GOLD_BLOCK)), position());
    }

    private static void go(int x) {
        teleportFlying(x + 0.5, 200, 0.5, " 0 0");
        BorderChecks.waitForChunk(x, 0);
        sleep(1000);
    }

    private static void checkThings(String when) {
        check(when + ": floor, chest and pig", waitFor(10_000, () -> server(() -> serverLevel().getBlockState(at(OLD, 199, 0)).is(Blocks.STONE)
                && serverLevel().getBlockEntity(at(OLD + 3, 200, 0)) instanceof ChestBlockEntity chest && chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 7
                && serverLevel().getEntitiesOfClass(Pig.class, new AABB(at(OLD + 2, 200, 3)).inflate(2),
                        pig -> Component.literal("Upgrade").equals(pig.getCustomName())).size() == 1)), position());
    }

    private static String position() {
        return client(() -> player().position().toString());
    }

    private static String border() {
        return server(() -> serverLevel().getWorldBorder().getMinX() + ".." + serverLevel().getWorldBorder().getMaxX());
    }
}
