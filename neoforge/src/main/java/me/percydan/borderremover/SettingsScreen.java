package me.percydan.borderremover;

import me.percydan.borderremover.config.StartupOptions;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 讓模組清單的「設定」按鈕開啟 NeoForge 內建的設定畫面，並由它產生、修正設定檔。
 * 實際生效的是遊戲啟動時由 {@link StartupOptions} 讀到的值。1.21 以前沒有這個畫面，不可以載入這個類別。
 */
final class SettingsScreen {
    private static final ModConfigSpec.BooleanValue ENABLE_FARLANDS;
    private static final ModConfigSpec.BooleanValue SHARD_FARLANDS;
    private static final ModConfigSpec.IntValue GEN_OFFSET;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ENABLE_FARLANDS = builder
                .comment(StartupOptions.ENABLE_FARLANDS_COMMENT)
                .translation(translationKey(StartupOptions.ENABLE_FARLANDS))
                .gameRestart()
                .define(StartupOptions.ENABLE_FARLANDS, false);
        SHARD_FARLANDS = builder
                .comment(StartupOptions.SHARD_FARLANDS_COMMENT)
                .translation(translationKey(StartupOptions.SHARD_FARLANDS))
                .gameRestart()
                .define(StartupOptions.SHARD_FARLANDS, false);
        GEN_OFFSET = builder
                .comment(StartupOptions.GEN_OFFSET_COMMENT)
                .translation(translationKey(StartupOptions.GEN_OFFSET))
                .gameRestart()
                .defineInRange(StartupOptions.GEN_OFFSET, 0, -StartupOptions.MAX_GEN_OFFSET, StartupOptions.MAX_GEN_OFFSET);
        SPEC = builder.build();
    }

    private SettingsScreen() {
    }

    static void register(ModContainer container) {
        // STARTUP 類型在註冊當下就會載入，不必等到世界生成才讀
        container.registerConfig(ModConfig.Type.STARTUP, SPEC, StartupOptions.FILE_NAME);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        StartupOptions onDisk = new StartupOptions(ENABLE_FARLANDS.get(), SHARD_FARLANDS.get(), GEN_OFFSET.get());
        if (!StartupOptions.ACTIVE.equals(onDisk)) {
            BorderRemover.LOGGER.warn("{} was created or corrected during startup. Restart the game to apply {}.", StartupOptions.FILE_NAME, onDisk);
        }
    }

    private static String translationKey(String option) {
        return BorderRemover.MOD_ID + ".configuration." + option;
    }
}
