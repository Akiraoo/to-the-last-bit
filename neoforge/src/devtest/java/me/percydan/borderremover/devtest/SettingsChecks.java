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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** 實際操作模組清單的設定畫面。只有 NeoForge 1.21 以後有，由 {@link Plans} 確認過才呼叫。 */
public final class SettingsChecks {
    private SettingsChecks() {
    }

    public static void run() {
        Path file = MC.gameDirectory.toPath().resolve("config/borderremover.toml");
        var container = ModList.get().getModContainerById("borderremover").orElseThrow();
        var factory = IConfigScreenFactory.getForMod(container.getModInfo()).orElseThrow();
        Harness.ownScreen = true;
        clientRun(() -> MC.setScreen(factory.createScreen(container, null)));
        sleep(1000);
        List<String> labels = labels();
        check("settings screen shows translated options", labels.stream().anyMatch(l -> l.contains("Enable Far Lands")) && labels.stream().anyMatch(l -> l.contains("Terrain Generation Offset"))
                && labels.stream().noneMatch(l -> l.contains("borderremover.")), labels);
        // 第一個開關就是 enableFarlands
        press("OFF");
        sleep(300);
        press("Done");
        sleep(800);
        check("a changed option is written to the file", read(file).contains("enableFarlands = true"), client(() -> MC.screen == null ? "no screen" : MC.screen.getTitle().getString()));
        clientRun(() -> MC.setScreen(null));
        Harness.ownScreen = false;
        sleep(300);
    }

    /** 1.21.9 起按鈕要附上是用什麼按的。 */
    private static void press(String text) {
        clientRun(() -> widgets().stream().filter(w -> w instanceof AbstractButton && w.active && w.getMessage().getString().contains(text)).findFirst().ifPresentOrElse(w -> {
            try {
                try {
                    AbstractButton.class.getMethod("onPress").invoke(w);
                } catch (NoSuchMethodException e) {
                    Object enter = Class.forName("net.minecraft.client.input.KeyEvent").getConstructor(int.class, int.class, int.class).newInstance(257, 0, 0);
                    AbstractButton.class.getMethod("onPress", Class.forName("net.minecraft.client.input.InputWithModifiers")).invoke(w, enter);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }, () -> LOGGER.warn("[DEVTEST] no button {}", text)));
    }

    private static List<String> labels() {
        return client(() -> widgets().stream().map(w -> w.getMessage().getString()).filter(s -> !s.isBlank()).toList());
    }

    private static List<AbstractWidget> widgets() {
        List<AbstractWidget> result = new ArrayList<>();
        Screen screen = MC.screen;
        if (screen != null) {
            collect(screen, result);
        }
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
