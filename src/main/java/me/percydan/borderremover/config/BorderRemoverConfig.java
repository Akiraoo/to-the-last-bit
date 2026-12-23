package me.percydan.borderremover.config;

import me.percydan.borderremover.BorderRemover;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 設定檔的定義。負責產生、修正檔案並提供設定畫面；
 * 實際生效的是遊戲啟動時由 {@link StartupOptions} 讀到的值。
 */
public final class BorderRemoverConfig {
    static final String FILE_NAME = "borderremover.toml";
    static final String ENABLE_FARLANDS = "enableFarlands";
    static final String SHARD_FARLANDS = "shardFarlands";
    static final String GEN_OFFSET = "genOffset";

    private static final ModConfigSpec.BooleanValue ENABLE_FARLANDS_VALUE;
    private static final ModConfigSpec.BooleanValue SHARD_FARLANDS_VALUE;
    private static final ModConfigSpec.IntValue GEN_OFFSET_VALUE;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ENABLE_FARLANDS_VALUE = builder
                .comment("Bring back the Far Lands, starting around X/Z = 12,550,821 and shaped by the terrain rules used before 1.18.",
                        "恢復遠地之境，起點約在 X/Z = 12,550,821，地形照 1.18 以前的規則生成。",
                        "Only affects newly generated chunks. 只影響新產生的區塊。",
                        "Does not work together with C2ME, which replaces the noise code. 與 C2ME 並用時不會正常出現。")
                .translation(translationKey(ENABLE_FARLANDS))
                .gameRestart()
                .define(ENABLE_FARLANDS, false);
        SHARD_FARLANDS_VALUE = builder
                .comment("Reproduce the float precision loss that shreds terrain long before the Far Lands begin. Needs enableFarlands.",
                        "重現浮點數精度不足造成的破碎地形，還沒到遠地之境就會開始碎裂。需要同時開啟 enableFarlands。")
                .translation(translationKey(SHARD_FARLANDS))
                .gameRestart()
                .define(SHARD_FARLANDS, false);
        GEN_OFFSET_VALUE = builder
                .comment("Shift generated terrain by this many chunks on both X and Z. 784426 puts the Far Lands next to spawn. 0 = off.",
                        "把地形在 X 與 Z 方向平移這麼多個區塊。784426 約等於把遠地之境移到出生點附近，0 表示不平移。")
                .translation(translationKey(GEN_OFFSET))
                .gameRestart()
                .defineInRange(GEN_OFFSET, 0, -StartupOptions.MAX_GEN_OFFSET, StartupOptions.MAX_GEN_OFFSET);
        SPEC = builder.build();
    }

    private BorderRemoverConfig() {
    }

    public static void register(ModContainer container) {
        // STARTUP 類型在註冊當下就會載入，不必等到世界生成才讀
        container.registerConfig(ModConfig.Type.STARTUP, SPEC, FILE_NAME);

        StartupOptions active = StartupOptions.ACTIVE;
        StartupOptions onDisk = new StartupOptions(ENABLE_FARLANDS_VALUE.get(), SHARD_FARLANDS_VALUE.get(), GEN_OFFSET_VALUE.get());
        if (!active.equals(onDisk)) {
            BorderRemover.LOGGER.warn("{} was created or corrected during startup. Restart the game to apply {}.", FILE_NAME, onDisk);
        }
        if (active.changesTerrain()) {
            BorderRemover.LOGGER.info("Terrain generation is modified: {}", active);
            if (ModList.get().isLoaded("c2me")) {
                BorderRemover.LOGGER.warn("C2ME is installed and replaces the noise code. "
                        + "The Far Lands and genOffset options will not work properly; remove C2ME to use them.");
            }
        }
    }

    private static String translationKey(String option) {
        return BorderRemover.MOD_ID + ".configuration." + option;
    }
}
