package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

import java.util.concurrent.TimeUnit;

/** 每套測試各用一個遊戲資料夾，互不依賴，可以同時執行。 */
final class Plans {
    private Plans() {
    }

    /** @param stuckAt 沒有進到世界時，停在哪個畫面 */
    static void run(String plan, String stuckAt) {
        long start = System.nanoTime();
        try {
            if (stuckAt != null) {
                throw new IllegalStateException("never joined the world, stuck at " + stuckAt);
            }
            sleep(1000);
            switch (plan) {
                case "main" -> {
                    MainChecks.run();
                    settingsScreen();
                }
                case "explosions" -> MainChecks.explosions();
                case "controls" -> MainChecks.controls();
                case "reload" -> MainChecks.afterRestart();
                case "terrain" -> TerrainChecks.run();
                case "farlands" -> TerrainChecks.survey();
                default -> throw new IllegalArgumentException("unknown plan " + plan);
            }
        } catch (Throwable t) {
            crashed(t);
        }
        info("seconds", TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start));
        writeResults(plan);
        if (stuckAt == null) {
            // 剛到新的地方就離開，原版 1.21 和 1.21.1 有時會停在儲存世界，只能強制關閉，所以先存一次。
            // 同一個區塊 10 秒內不會重複存檔，要先等這段時間過去
            String version = System.getProperty("borderremover.devtest.minecraft", "");
            sleep(version.equals("1.21") || version.equals("1.21.1") ? 11_000 : 0);
            server(() -> MC.getSingleplayerServer().saveEverything(false, false, true));
            sleep(2000);
        }
        MC.execute(MC::stop);
    }

    private static void settingsScreen() throws ReflectiveOperationException {
        ClassLoader loader = Plans.class.getClassLoader();
        if (loader.getResource("net/neoforged/neoforge/client/gui/ConfigurationScreen.class") != null) {
            Class.forName("me.percydan.borderremover.devtest.SettingsChecks").getMethod("run").invoke(null);
        }
    }
}
