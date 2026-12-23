package me.percydan.borderremover.devtest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** 開發用：到標題畫面後，依 borderremover.devtest.plan 自動執行一套測試，結束後關閉遊戲。 */
@Mod(value = "borderremover_devtest", dist = Dist.CLIENT)
public final class DevTestMod {
    private static final String PLAN = System.getProperty("borderremover.devtest.plan", "");
    private boolean started;

    public DevTestMod() {
        if (PLAN.isEmpty()) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener((ClientChatReceivedEvent.System event) -> Driver.CHAT.add(event.getMessage().getString()));
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        // 測試時不要搶走使用者的滑鼠
        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }
        if (!this.started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            this.started = true;
            Thread thread = new Thread(() -> Plans.run(PLAN), "devtest");
            thread.setDaemon(true);
            thread.start();
        }
    }
}
