package me.percydan.borderremover;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** 讓模組清單的「設定」按鈕開啟 NeoForge 內建的設定畫面。 */
@Mod(value = BorderRemover.MOD_ID, dist = Dist.CLIENT)
public final class BorderRemoverClient {
    public BorderRemoverClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
