package me.percydan.borderremover;

import me.percydan.borderremover.config.StartupOptions;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/** NeoForge 的入口。同一個檔從 1.20.2 用到 1.21.11，所以只能用每一版都有的東西。 */
@Mod(BorderRemover.MOD_ID)
public final class BorderRemoverNeoForge {
    public BorderRemoverNeoForge(ModContainer container, Dist dist) {
        // 內建的設定畫面從 1.21 才有
        if (dist == Dist.CLIENT && hasSettingsScreen()) {
            SettingsScreen.register(container);
        } else {
            StartupOptions.createFileIfMissing();
        }
        BorderRemover.start();
    }

    private static boolean hasSettingsScreen() {
        return BorderRemoverNeoForge.class.getClassLoader().getResource("net/neoforged/neoforge/client/gui/ConfigurationScreen.class") != null;
    }
}
