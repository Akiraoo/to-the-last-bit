package me.percydan.borderremover.devtest;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;

/** 測試執行緒用的工具：把動作排到正確的執行緒、等待條件成立、記錄結果。 */
final class Driver {
    static final Logger LOGGER = LogUtils.getLogger();
    static final List<String> CHAT = new CopyOnWriteArrayList<>();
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
        record("FAIL | aborted | " + t);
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

    static void require(String what, long timeoutMillis, BooleanSupplier condition) {
        if (!waitFor(timeoutMillis, condition)) {
            throw new IllegalStateException("timed out: " + what);
        }
    }

    // ---- 世界 ----

    static void createWorld(String name, long seed) {
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(),
                WorldDataConfiguration.DEFAULT);
        MC.execute(() -> MC.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, true, false),
                WorldPresets::createNormalWorldDimensions, new TitleScreen()));
        awaitInWorld();
        command("gamerule doMobSpawning false");
        command("gamerule doDaylightCycle false");
        command("gamerule doWeatherCycle false");
        command("time set noon");
    }

    static void openWorld(String name) {
        MC.execute(() -> MC.createWorldOpenFlows().openWorld(name, () -> LOGGER.error("[DEVTEST] openWorld failed")));
        // 資料包改過維度的世界，原版重開時會先問要不要備份
        waitFor(60_000, () -> MC.player != null || MC.screen instanceof BackupConfirmScreen);
        clientRun(() -> {
            if (MC.screen instanceof BackupConfirmScreen screen) {
                info("vanilla asks before opening", screen.getTitle().getString());
                screen.children().stream().filter(child -> child instanceof Button button
                        && button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton"))).findFirst()
                        .ifPresent(child -> ((Button) child).onPress());
            }
        });
        awaitInWorld();
    }

    private static void awaitInWorld() {
        require("join world", 120_000, () -> MC.player != null && MC.level != null && MC.screen == null && MC.getOverlay() == null
                && MC.getSingleplayerServer() != null && !MC.getSingleplayerServer().getPlayerList().getPlayers().isEmpty());
        sleep(1000);
    }

    static void leaveWorld() {
        settle();
        leaveWorldAtOnce();
    }

    /**
     * 還有區塊在產生時就離開，遊戲本身有機會永遠停在「儲存世界」：還沒完成的區塊讓卸載程序無限重試，
     * 而完成它需要的正是被卡住的伺服器執行緒。不裝任何模組也會發生，所以先等區塊都產生完。
     */
    static void settle() {
        if (MC.getSingleplayerServer() == null) {
            return;
        }
        sleep(1000);
        if (!waitFor(30_000, () -> server(Driver::generatingChunks) == 0)) {
            info("chunks still generating while leaving", server(Driver::generatingChunks));
        }
        sleep(500);
    }

    private static int generatingChunks() {
        int count = 0;
        try {
            Field field = ChunkMap.class.getDeclaredField("updatingChunkMap");
            field.setAccessible(true);
            for (ServerLevel level : MC.getSingleplayerServer().getAllLevels()) {
                for (Object holder : ((Map<?, ?>) field.get(level.getChunkSource().chunkMap)).values()) {
                    count += ((ChunkHolder) holder).getGenerationRefCount() > 0 ? 1 : 0;
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return count;
    }

    static void leaveWorldAtOnce() {
        MC.execute(() -> {
            MC.level.disconnect();
            MC.disconnect(new GenericMessageScreen(Component.literal("saving")));
            MC.setScreen(new TitleScreen());
        });
        require("leave world", 60_000, () -> MC.level == null && MC.getSingleplayerServer() == null && MC.screen instanceof TitleScreen);
        sleep(500);
    }

    static ServerPlayer serverPlayer() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
    }

    static ServerLevel serverLevel() {
        return serverPlayer().serverLevel();
    }

    static ClientLevel clientLevel() {
        return MC.level;
    }

    static LocalPlayer player() {
        return MC.player;
    }

    // ---- 操作 ----

    /** 以玩家身分送出指令，回傳聊天欄出現的回應。 */
    static String command(String command) {
        int before = CHAT.size();
        clientRun(() -> MC.player.connection.sendCommand(command));
        waitFor(20_000, () -> CHAT.size() > before);
        String reply = CHAT.size() > before ? String.join(" / ", CHAT.subList(before, CHAT.size())) : "(no reply)";
        LOGGER.info("[DEVTEST] /{} -> {}", command, reply);
        return reply;
    }

    static void fly(boolean flying) {
        clientRun(() -> {
            MC.player.getAbilities().flying = flying;
            MC.player.onUpdateAbilities();
        });
        sleep(200);
    }

    /** 傳送後保持飛行。站在地上時飛行會立刻被取消，所以要到空中才開。 */
    static String teleportFlying(double x, double y, double z, String rotation) {
        String reply = command("tp @s " + plain(x) + " " + plain(y) + " " + plain(z) + rotation);
        fly(true);
        return reply;
    }

    /** 指令不接受科學記號。 */
    static String plain(double value) {
        return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    static void look(float yaw, float pitch) {
        clientRun(() -> {
            MC.player.setYRot(yaw);
            MC.player.setXRot(pitch);
        });
        sleep(250);
    }

    static void hold(KeyMapping key, long millis) {
        clientRun(() -> key.setDown(true));
        sleep(millis);
        clientRun(() -> key.setDown(false));
        sleep(400);
    }

    static void click(KeyMapping key) {
        clientRun(() -> KeyMapping.click(key.getKey()));
        sleep(500);
    }

    static void screenshot(String name) {
        clientRun(() -> {
            MC.options.hideGui = true;
            MC.gui.getChat().clearMessages(false);
        });
        sleep(500);
        waitFor(20_000, () -> client(() -> MC.levelRenderer.hasRenderedAllSections()));
        sleep(500);
        Path target = outputDir().resolve(name + ".png");
        clientRun(() -> {
            try (var image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                image.writeToFile(target);
            } catch (IOException e) {
                LOGGER.error("screenshot failed", e);
            }
        });
        clientRun(() -> MC.options.hideGui = false);
        info("screenshot", target.getFileName());
    }

    /** 讀回先前的截圖，讓測試自己判斷畫面對不對。 */
    static java.awt.image.BufferedImage picture(String name) {
        try {
            return javax.imageio.ImageIO.read(outputDir().resolve(name + ".png").toFile());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** 直接截下目前畫面，包含介面。 */
    static void capture(String name) {
        Path target = outputDir().resolve(name + ".png");
        clientRun(() -> {
            try (var image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                image.writeToFile(target);
            } catch (IOException e) {
                LOGGER.error("screenshot failed", e);
            }
        });
        info("screenshot", target.getFileName());
    }

    static String pos(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.3f %.3f %.3f", x, y, z);
    }

    static BlockPos at(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }
}
