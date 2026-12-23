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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.ModListScreen;
import net.neoforged.neoforge.client.gui.widget.ModListWidget;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** 強制載入所有 mixin 目標，並實際操作模組清單的設定畫面。 */
final class ConfigChecks {
    private static final String NAME = "To the Last Bit";

    private ConfigChecks() {
    }

    static void run() {
        audit();
        modList();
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

    /** 模組清單顯示的名稱、版本與網址。 */
    private static void modList() {
        var info = ModList.get().getModContainerById("borderremover").orElseThrow().getModInfo();
        check("mod is listed as " + NAME, info.getDisplayName().startsWith(NAME), info.getDisplayName() + " " + info.getVersion());
        String url = info.getConfig().<String>getConfigElement("displayURL").orElse("");
        check("homepage leads to this project", url.endsWith("/to-the-last-bit"), url);
        String credits = info.getConfig().<String>getConfigElement("credits").orElse("");
        check("credits end with a link to the original", credits.contains("PercyDan") && credits.endsWith("/PercyDan54/BorderRemover"), credits);
        // 只有一個設定檔時遊戲直接進入那一頁，這個標題平常看不到
        String title = client(() -> Component.translatable("borderremover.configuration.title").getString());
        check("settings title is translated", title.startsWith(NAME) && !title.equals(NAME), title);
        Screen before = client(() -> MC.screen);
        clientRun(() -> MC.setScreen(new ModListScreen(before)));
        sleep(800);
        clientRun(() -> MC.screen.children().stream().filter(ModListWidget.class::isInstance).flatMap(list -> ((ModListWidget) list).children().stream())
                .filter(entry -> entry.getInfo().getModId().equals("borderremover")).findFirst().ifPresent(((ModListScreen) MC.screen)::setSelected));
        sleep(500);
        capture("mods");
        clientRun(() -> MC.setScreen(before));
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
