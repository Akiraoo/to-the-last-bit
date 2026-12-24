package me.percydan.borderremover;

import com.mojang.logging.LogUtils;
import me.percydan.borderremover.config.StartupOptions;
import org.slf4j.Logger;

/** 各載入器共用的部分。每種載入器自己的入口在各自的資料夾裡。 */
public final class BorderRemover {
    public static final String MOD_ID = "borderremover";
    public static final Logger LOGGER = LogUtils.getLogger();

    private BorderRemover() {
    }

    /** 遊戲啟動、模組都載入之後呼叫一次。 */
    public static void start() {
        StartupOptions active = StartupOptions.ACTIVE;
        if (active.changesTerrain()) {
            LOGGER.info("Terrain generation is modified: {}", active);
            if (Platform.isModLoaded("c2me")) {
                LOGGER.warn("C2ME is installed and replaces the noise code. "
                        + "The Far Lands and genOffset options will not work properly; remove C2ME to use them.");
            }
        }
    }
}
