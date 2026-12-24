package me.percydan.borderremover.devtest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/**
 * 測試執行緒用的工具：把動作排到正確的執行緒、等待條件成立、記錄結果。
 *
 * <p>同一個檔要在 1.20 到 1.21.11 都能執行，所以只能用這些版本都沒變過的方法。
 */
public final class Driver {
    static final Logger LOGGER = LogUtils.getLogger();
    /** 聊天欄出現過的文字，由 mixin 寫入。 */
    public static final List<String> CHAT = new CopyOnWriteArrayList<>();
    static final Minecraft MC = Minecraft.getInstance();
    private static final List<String> RESULTS = new ArrayList<>();
    private static int failures;

    private Driver() {
    }

    // ---- 結果 ----

    static void check(String name, boolean ok, Object detail) {
        if (!ok) {
            failures++;
        }
        record((ok ? "PASS" : "FAIL") + " | " + name + " | " + detail);
    }

    static void info(String name, Object detail) {
        record("INFO | " + name + " | " + detail);
    }

    static void crashed(Throwable t) {
        failures++;
        LOGGER.error("[DEVTEST] aborted", t);
        StackTraceElement[] stack = t.getStackTrace();
        record("FAIL | aborted | " + t + (stack.length > 0 ? " at " + stack[0] : ""));
    }

    private static synchronized void record(String line) {
        RESULTS.add(line);
        LOGGER.info("[DEVTEST] {}", line);
    }

    static void writeResults(String plan) {
        record("DONE | " + plan + " | failures=" + failures);
        try {
            Files.write(outputDir().resolve("results-" + plan + ".txt"), RESULTS);
        } catch (IOException e) {
            LOGGER.error("Could not write results", e);
        }
    }

    static Path outputDir() {
        try {
            return Files.createDirectories(MC.gameDirectory.toPath().resolve("devtest-output"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- 執行緒與等待 ----

    static <T> T client(Supplier<T> action) {
        return MC.submit(action).join();
    }

    static void clientRun(Runnable action) {
        MC.submit(action).join();
    }

    static <T> T server(Supplier<T> action) {
        IntegratedServer server = MC.getSingleplayerServer();
        if (server == null) {
            throw new IllegalStateException("no server");
        }
        return server.submit(action).join();
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean waitFor(long timeoutMillis, BooleanSupplier condition) {
        long end = System.currentTimeMillis() + timeoutMillis;
        while (System.currentTimeMillis() < end) {
            if (condition.getAsBoolean()) {
                return true;
            }
            sleep(50);
        }
        return condition.getAsBoolean();
    }

    // ---- 遊戲物件 ----

    static ServerPlayer serverPlayer() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    /** 玩家所在的世界。直接問玩家的方法在 1.21.6 換過名稱，所以改成一個一個找；不靠正式模組，才能跑沒裝它的對照組。 */
    static ServerLevel serverLevel() {
        ServerPlayer player = serverPlayer();
        for (ServerLevel level : MC.getSingleplayerServer().getAllLevels()) {
            if (level.players().contains(player)) {
                return level;
            }
        }
        throw new IllegalStateException("the player is in no level");
    }

    static ClientLevel clientLevel() {
        return MC.level;
    }

    static LocalPlayer player() {
        return MC.player;
    }

    static double serverX() {
        return server(() -> serverPlayer().getX());
    }

    static double clientX() {
        return client(() -> player().getX());
    }

    static String clientPos() {
        return client(() -> String.format(Locale.ROOT, "%.3f %.3f %.3f", player().getX(), player().getY(), player().getZ()));
    }

    // ---- 操作 ----

    /** 以玩家身分送出指令，回傳聊天欄出現的回應。 */
    static String command(String command) {
        int before = CHAT.size();
        clientRun(() -> MC.player.connection.sendCommand(command));
        waitFor(3000, () -> CHAT.size() > before);
        String reply = CHAT.size() > before ? String.join(" / ", CHAT.subList(before, CHAT.size())) : "(no reply)";
        LOGGER.info("[DEVTEST] /{} -> {}", command, reply);
        return reply;
    }

    /** 沒有改變時不會有回應，所以不等聊天欄，改成等兩邊都切換完成。 */
    static void gameMode(String mode) {
        boolean spectator = mode.equals("spectator");
        clientRun(() -> MC.player.connection.sendCommand("gamemode " + mode));
        waitFor(5000, () -> client(() -> player().isSpectator()) == spectator && server(() -> serverPlayer().isSpectator()) == spectator);
        sleep(150);
    }

    static void fly(boolean flying) {
        clientRun(() -> {
            MC.player.getAbilities().flying = flying;
            MC.player.onUpdateAbilities();
        });
        sleep(100);
    }

    static void look(float yaw, float pitch) {
        clientRun(() -> {
            MC.player.setYRot(yaw);
            MC.player.setXRot(pitch);
        });
        sleep(250);
    }

    static void walk(long millis) {
        clientRun(() -> MC.options.keyUp.setDown(true));
        sleep(millis);
        clientRun(() -> MC.options.keyUp.setDown(false));
        sleep(300);
    }

    /** 滑鼠左鍵是 0（挖）、右鍵是 1（放）。 */
    static void click(int button) {
        clientRun(() -> KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(button)));
        sleep(400);
    }

    static void screenshot(String name) {
        File folder = new File(MC.gameDirectory, "screenshots");
        clientRun(() -> MC.options.hideGui = true);
        sleep(300);
        clientRun(() -> Screenshot.grab(MC.gameDirectory, MC.getMainRenderTarget(), message -> { }));
        waitFor(5000, () -> folder.isDirectory() && folder.list().length > 0);
        sleep(700);
        clientRun(() -> MC.options.hideGui = false);
        File[] shots = folder.listFiles();
        if (shots != null && shots.length > 0) {
            try {
                Files.move(shots[0].toPath(), outputDir().resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
                info("screenshot", name + ".png");
            } catch (IOException e) {
                info("screenshot failed", e);
            }
        }
    }

    static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }
}
