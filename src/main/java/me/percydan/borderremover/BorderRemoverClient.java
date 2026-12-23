package me.percydan.borderremover;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = BorderRemover.MOD_ID, dist = Dist.CLIENT)
public final class BorderRemoverClient {
    public BorderRemoverClient(ModContainer container) {
        // 讓模組清單的「設定」按鈕開啟 NeoForge 內建的設定畫面
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        NeoForge.EVENT_BUS.addListener(BorderRemoverClient::onClientTick);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            PageKeeper.clientTick(null, false);
        } else {
            PageKeeper.clientTick(player.blockPosition(), !player.connection.getConnection().isMemoryConnection());
        }
    }
}
