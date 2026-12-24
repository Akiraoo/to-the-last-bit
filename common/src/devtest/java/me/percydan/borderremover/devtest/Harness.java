package me.percydan.borderremover.devtest;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

/**
 * 開發用：到標題畫面後打開 borderremover.devtest.world 指定的世界，
 * 依 borderremover.devtest.plan 自動執行一套測試，結束後關閉遊戲。
 */
public final class Harness {
    private static final String PLAN = System.getProperty("borderremover.devtest.plan", "");
    private static final String WORLD = System.getProperty("borderremover.devtest.world", "");
    private static final long GIVE_UP_AFTER = 90_000;
    private static final long START = System.currentTimeMillis();
    private static boolean opened;
    private static boolean started;
    private static int hidden;
    private static long screenSince;
    /** 測試自己打開畫面時設成 true，不要關掉它。 */
    static volatile boolean ownScreen;

    private Harness() {
    }

    /** 每一刻在畫面執行緒上呼叫。 */
    public static void tick() {
        if (PLAN.isEmpty()) {
            return;
        }
        long window = GLFW.glfwGetCurrentContext();
        if (window != 0 && hidden < 3 && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_VISIBLE) == GLFW.GLFW_TRUE) {
            GLFW.glfwHideWindow(window);
            hidden++;
        }
        Minecraft mc = Minecraft.getInstance();
        if (started) {
            // 測到一半時，別的模組跳出來的畫面會擋住鍵盤和滑鼠。原版換維度時的載入畫面不要關
            if (mc.level != null && mc.screen != null && !ownScreen && !mc.screen.getClass().getName().startsWith("net.minecraft.")) {
                Driver.info("closed a screen from another mod", mc.screen.getClass().getName());
                mc.setScreen(null);
            }
            return;
        }
        if (!opened && !WORLD.isEmpty() && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            opened = true;
            open(mc);
        }
        // 和其他模組一起測時，進入世界後可能會跳出歡迎畫面之類的，停留太久就關掉
        if (mc.level == null || mc.screen == null || mc.getOverlay() != null) {
            screenSince = System.currentTimeMillis();
        } else if (System.currentTimeMillis() - screenSince > 10_000) {
            Driver.info("closed a screen from another mod", mc.screen.getClass().getName());
            mc.setScreen(null);
        }
        boolean inWorld = mc.player != null && mc.level != null && mc.screen == null && mc.getOverlay() == null
                && mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().getPlayerList().getPlayers().isEmpty();
        boolean error = mc.getOverlay() == null && mc.screen != null && mc.screen.getClass().getSimpleName().contains("Error");
        if (inWorld || error || System.currentTimeMillis() - START > GIVE_UP_AFTER) {
            started = true;
            String where = mc.screen == null ? "no screen" : mc.screen.getClass().getName() + " \"" + mc.screen.getTitle().getString() + "\"";
            Thread thread = new Thread(() -> Plans.run(PLAN, inWorld ? null : where), "devtest");
            thread.setDaemon(true);
            thread.start();
        }
    }

    /**
     * 像玩家一樣從標題畫面打開世界。不用啟動參數 --quickPlaySingleplayer，因為 Forge 1.20.2 會漏掉初始化，方塊一掉落就當掉。
     * 這個方法的名稱和參數換過兩次，所以照參數的型別找。
     */
    private static void open(Minecraft mc) {
        Object flows = mc.createWorldOpenFlows();
        try {
            for (Method method : flows.getClass().getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (!Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers()) || types.length != 2) {
                    continue;
                }
                if (types[0] == Screen.class && types[1] == String.class) {
                    method.invoke(flows, new TitleScreen(), WORLD);
                    return;
                }
                if (types[0] == String.class && types[1] == Runnable.class) {
                    method.invoke(flows, WORLD, (Runnable) () -> Driver.LOGGER.error("[DEVTEST] the world was not opened"));
                    return;
                }
            }
            Driver.LOGGER.error("[DEVTEST] no way to open a world in {}", flows.getClass());
        } catch (ReflectiveOperationException e) {
            Driver.LOGGER.error("[DEVTEST] could not open the world", e);
        }
    }
}
