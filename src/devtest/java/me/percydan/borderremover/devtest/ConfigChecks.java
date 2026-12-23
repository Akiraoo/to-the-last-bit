package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** 強制載入所有 mixin 目標，並實際操作模組清單的設定畫面。 */
final class ConfigChecks {
    private ConfigChecks() {
    }

    static void run() {
        audit();
        Path file = MC.gameDirectory.toPath().resolve("config/borderremover.toml");
        check("config file is generated with everything off", read(file).contains("enableFarlands = false")
                && read(file).contains("shardFarlands = false") && read(file).contains("genOffset = 0"), file.getFileName());
        openScreen();
        List<String> labels = labels();
        check("options are translated", labels.stream().anyMatch(l -> l.contains("啟用遠地之境"))
                && labels.stream().anyMatch(l -> l.contains("破碎的遠地之境")) && labels.stream().anyMatch(l -> l.contains("地形生成平移")), labels);
        check("no raw translation keys", labels.stream().noneMatch(l -> l.contains("borderremover.")), "");
        capture("config-1");

        // 第一個開關就是 enableFarlands；按下後離開，應該寫入檔案並提示要重新啟動
        press("關閉");
        sleep(300);
        capture("config-2");
        press("完成");
        sleep(800);
        capture("config-3");
        check("changed option is written to the file", read(file).contains("enableFarlands = true"), "");
        info("screen after closing", client(() -> MC.screen.getClass().getSimpleName() + " / " + MC.screen.getTitle().getString()) + " " + labels());
    }

    /** 接在 {@link #run} 之後，用同一個遊戲資料夾重新啟動，確認改過的選項真的生效。 */
    static void afterRestart() {
        check("option is active after restart", me.percydan.borderremover.config.StartupOptions.ACTIVE.enableFarlands(),
                me.percydan.borderremover.config.StartupOptions.ACTIVE);
    }

    private static void openScreen() {
        var container = ModList.get().getModContainerById("borderremover").orElseThrow();
        var factory = IConfigScreenFactory.getForMod(container.getModInfo()).orElseThrow();
        clientRun(() -> MC.setScreen(factory.createScreen(container, MC.screen)));
        sleep(800);
    }

    private static void audit() {
        try {
            MixinEnvironment.getCurrentEnvironment().audit();
            check("mixin audit", true, "all targets loaded");
        } catch (Throwable t) {
            check("mixin audit", false, t);
        }
    }

    private static void press(String text) {
        clientRun(() -> widgets().stream().filter(w -> w instanceof AbstractButton && w.active && w.getMessage().getString().contains(text))
                .findFirst().ifPresentOrElse(w -> ((AbstractButton) w).onPress(), () -> LOGGER.warn("[DEVTEST] no button {}", text)));
    }

    private static List<String> labels() {
        return client(() -> widgets().stream().map(w -> w.getMessage().getString()).filter(s -> !s.isBlank()).toList());
    }

    private static List<AbstractWidget> widgets() {
        List<AbstractWidget> result = new ArrayList<>();
        collect(MC.screen, result);
        return result;
    }

    private static void collect(ContainerEventHandler parent, List<AbstractWidget> result) {
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget) {
                result.add(widget);
            }
            if (child instanceof ContainerEventHandler container) {
                collect(container, result);
            }
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            return "";
        }
    }
}
