package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/** 連上本機的專用伺服器。伺服器會檢查非單人玩家的移動速度，單人世界測不到這一段。 */
final class MultiplayerChecks {
    private static final String ADDRESS = "127.0.0.1:25599";
    private static final Pattern NUMBER = Pattern.compile("(-?[0-9.]+(?:E-?[0-9]+)?)d\\s*$");

    private MultiplayerChecks() {
    }

    static void run() {
        connect();
        fly(true);
        String refused = command("tp @s 31000000 200 0");
        sleep(500);
        check("server: teleport refused before widening", Math.abs(client(() -> player().getX())) < 1_000_000, refused);

        check("server: border is synced", command("worldborder set 67100000") != null
                && waitFor(3000, () -> client(() -> clientLevel().getWorldBorder().getMaxX()) == 33_550_000.0), client(() -> clientLevel().getWorldBorder().getMaxX()));
        visit(31_000_000);
        visit(31_000_000);
        visit(33_500_000);

        double before = client(() -> player().getX());
        leaveWorld();
        connect();
        waitForChunk(33_500_000);
        sleep(1500);
        double after = client(() -> player().getX());
        check("server: position survives reconnect", Math.abs(after - before) < 0.01 && Math.abs(serverX() - after) < 0.01, before + " -> " + after);

        command("worldborder set 59999968");
        waitFor(10_000, () -> client(() -> player().getX()) <= 29_999_999.0);
        String history = settle();
        double x = client(() -> player().getX());
        check("server: player returns when the border shrinks", x == 29_999_999.0 && Math.abs(serverX() - x) < 0.01, "client " + x + ", " + history);
        command("tp @s 29999900 200 0");
        fly(true);
        sleep(1500);
        look(90, 0);
        hold(MC.options.keyUp, 1000);
        history = settle();
        double moved = 29_999_900.5 - client(() -> player().getX());
        check("server: can still move", moved > 3 && Math.abs(serverX() - client(() -> player().getX())) < 0.01, "moved " + moved + ", " + history);
        command("stop");
        sleep(1000);
    }

    private static void visit(int x) {
        command("tp @s " + x + " 200 0");
        fly(true);
        check("server: " + x + " chunk loads", waitForChunk(x), "");
        command("fill " + (x - 10) + " 199 -10 " + (x + 10) + " 199 10 minecraft:stone");
        command("fill " + (x - 10) + " 200 -10 " + (x + 10) + " 206 10 minecraft:air");
        command("tp @s " + x + " 200 0");
        fly(false);
        waitFor(5000, () -> client(() -> player().onGround()));
        look(90, 0);
        // 剛抵達時客戶端忙著編譯區塊，刻數會變少，所以用每刻的距離判斷；走路是每刻約 0.216 格
        int ticks = client(() -> player().tickCount);
        hold(MC.options.keyUp, 1200);
        double clientX = client(() -> player().getX());
        int walked = client(() -> player().tickCount) - ticks;
        double moved = x + 0.5 - clientX;
        check("server: " + x + " walking", moved > 1 && moved < 9 && Math.abs(serverX() - clientX) < 0.5,
                "moved " + moved + " in " + walked + " ticks, server x " + serverX());

        command("item replace entity @s weapon.mainhand with minecraft:gold_block");
        look(180, 50);
        BlockHitResult hit = client(() -> MC.hitResult instanceof BlockHitResult b ? b : null);
        BlockPos target = hit == null ? BlockPos.ZERO : hit.getBlockPos().relative(hit.getDirection());
        click(MC.options.keyUse);
        check("server: " + x + " place block", client(() -> clientLevel().getBlockState(target).is(Blocks.GOLD_BLOCK)) && onServer(target, "gold_block"), target);
        click(MC.options.keyAttack);
        check("server: " + x + " break block", client(() -> clientLevel().getBlockState(target).isAir()) && onServer(target, "air"), target);
    }

    private static boolean onServer(BlockPos pos, String block) {
        String passed = Component.translatable("commands.execute.conditional.pass").getString();
        return command("execute if block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " minecraft:" + block).contains(passed);
    }

    /** 等到客戶端停下、而且伺服器認定的位置和它一致，回傳花了多久與途中伺服器的位置。 */
    private static String settle() {
        long start = System.currentTimeMillis();
        StringBuilder history = new StringBuilder();
        double last = Double.NaN;
        while (System.currentTimeMillis() - start < 25_000) {
            double before = client(() -> player().getX());
            double server = serverX();
            double after = client(() -> player().getX());
            if (server != last) {
                history.append(' ').append(System.currentTimeMillis() - start).append(" ms: ").append(server);
                last = server;
            }
            if (before == after && Math.abs(server - after) < 0.01) {
                return "in sync after " + (System.currentTimeMillis() - start) + " ms, server" + history;
            }
            sleep(250);
        }
        return "never in sync, server" + history;
    }

    /** 沒有內建伺服器可以查，改用指令問伺服器認定的位置。 */
    private static double serverX() {
        Matcher number = NUMBER.matcher(command("data get entity @s Pos[0]"));
        return number.find() ? Double.parseDouble(number.group(1)) : Double.NaN;
    }

    private static boolean waitForChunk(int x) {
        return waitFor(30_000, () -> client(() -> clientLevel().getChunkSource().hasChunk(x >> 4, 0)));
    }

    private static void connect() {
        MC.execute(() -> ConnectScreen.startConnecting(new TitleScreen(), MC, ServerAddress.parseString(ADDRESS),
                new ServerData("devtest", ADDRESS, ServerData.Type.OTHER), false, null));
        require("join server", 60_000, () -> MC.player != null && MC.level != null && MC.screen == null);
        sleep(2000);
    }
}
