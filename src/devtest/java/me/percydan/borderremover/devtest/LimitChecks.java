package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.io.IOException;
import java.nio.file.Path;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

/** 沒有放寬邊界的世界，玩家的行為必須和原版相同；放寬之後再縮回去也要能正常回來。 */
final class LimitChecks {
    private static final double VANILLA_PLAYER_LIMIT = 29_999_999.0;

    private LimitChecks() {
    }

    static void run(String world, long seed) {
        createWorld(world, seed);
        teleportFlying(100.5, 300, 100.5, " -90 0");
        String reply = command("tp @s 31000000 200 0");
        sleep(500);
        check("teleport beyond 30M is refused before widening", Math.abs(client(() -> player().getX()) - 100.5) < 1, reply);

        // 旁觀者不會被邊界擋住，可以模擬高速飛行衝過邊界
        double stopped = rush(29_990_000);
        check("fast flight stops at the vanilla limit before widening", stopped == VANILLA_PLAYER_LIMIT, stopped);

        BorderChecks.widenBorder();
        double passed = rush(29_990_000);
        check("the same flight passes after widening", passed > 30_005_000, passed);
        double edge = rush(33_540_000);
        check("fast flight stops at the new limit", edge == 33_550_015.0, edge);

        command("gamemode creative");
        BorderChecks.teleport("31M", 31_000_000, 0);
        command("worldborder set 59999968");
        returned("border shrinks while the player is at 31M");

        BorderChecks.widenBorder();
        BorderChecks.teleport("31M again", 31_000_000, 0);
        leaveWorld();
        saveVanillaBorder(world);
        openWorld(world);
        returned("login at 31M into a world with the vanilla border");

        // 生存模式的玩家在外面時縮小邊界
        BorderChecks.widenBorder();
        BorderChecks.teleport("31M survival", 31_000_000, 0);
        BorderChecks.platform(31_000_000, 0, 5);
        command("gamemode survival");
        sleep(500);
        command("worldborder set 59999968");
        sleep(1500);
        info("survival player at 31M when the border shrinks", "health " + server(() -> serverPlayer().getHealth()));
    }

    /** 讓旁觀者在一刻內衝出 20,000 格，回傳停下的位置。 */
    private static double rush(int from) {
        command("gamemode creative");
        command("tp @s " + from + " 300 0 -90 0");
        fly(true);
        BorderChecks.waitForChunk(from, 0);
        command("gamemode spectator");
        sleep(500);
        clientRun(() -> player().setDeltaMovement(20_000, 0, 0));
        waitFor(1000, () -> client(() -> player().getX()) > from + 5000);
        // 只衝一刻，否則速度慢慢衰減，沿途每個落點都要現場生成區塊
        clientRun(() -> player().setDeltaMovement(0, 0, 0));
        sleep(3000);
        double x = client(() -> player().getX());
        double serverX = server(() -> serverPlayer().getX());
        info("rush from " + from, "client " + x + ", server " + serverX);
        return x;
    }

    private static void returned(String name) {
        waitFor(15_000, () -> client(() -> player().getX()) <= VANILLA_PLAYER_LIMIT && BorderChecks.waitForChunk(29_999_990, 0));
        sleep(1500);
        double x = client(() -> player().getX());
        double serverX = server(() -> serverPlayer().getX());
        check(name + ": back at the vanilla limit", x == VANILLA_PLAYER_LIMIT && Math.abs(serverX - x) < 0.01, "client " + x + ", server " + serverX);

        command("tp @s 29999900 200 0");
        fly(true);
        sleep(1000);
        look(90, 0);
        hold(MC.options.keyUp, 1000);
        double moved = 29_999_900.5 - client(() -> player().getX());
        check(name + ": can still move", moved > 3 && Math.abs(server(() -> serverPlayer().getX()) - client(() -> player().getX())) < 0.5, "moved " + moved);
    }

    /** 直接改存檔，製造「玩家在外面，但邊界沒有放寬」的狀態。 */
    private static void saveVanillaBorder(String world) {
        Path file = MC.getLevelSource().getLevelPath(world).resolve("level.dat");
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            root.getCompound("Data").putDouble("BorderSize", BorderChecks.VANILLA_BORDER);
            NbtIo.writeCompressed(root, file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
