package me.percydan.borderremover.devtest;

import java.lang.reflect.Field;

/** 讀取區號表的內部狀態。 */
final class Pages {
    private Pages() {
    }

    /** X 軸的這個號碼已經閒置幾秒。 */
    static int idleSeconds(int id) {
        Object axis = axis("X");
        return (int) get(axis, "now") - ((int[]) get(axis, "lastUse"))[id];
    }

    /** X 軸這個位置目前的號碼，沒有就是 -1。只看不分配。 */
    static int current(int x) {
        return ((short[]) get(axis("X"), "ids"))[x >> 16 & 0xFFFF];
    }

    /** 兩軸各有多少號碼正在使用（最近十秒內）、多少已經分配。 */
    static String usage() {
        return usage("X") + ", " + usage("Z");
    }

    private static String usage(String name) {
        Object axis = axis(name);
        short[] ids = (short[]) get(axis, "ids");
        int[] lastUse = (int[]) get(axis, "lastUse");
        int now = (int) get(axis, "now");
        int assigned = 0;
        int busy = 0;
        for (short id : ids) {
            if (id >= 0) {
                assigned++;
                busy += now - lastUse[id] < 10 ? 1 : 0;
            }
        }
        return name + " " + busy + " busy of " + assigned + " assigned";
    }

    /** 每 100 毫秒看一次兩軸的表，記下最多同時忙碌幾個號碼、換人前最短閒置了幾秒。 */
    static final class Monitor extends Thread {
        private final java.util.Map<String, int[]> lastSeen = new java.util.HashMap<>();
        private final java.util.Map<String, short[]> owners = new java.util.HashMap<>();
        private final java.util.Map<String, Integer> busiest = new java.util.TreeMap<>();
        private final java.util.Map<String, Integer> passing = new java.util.TreeMap<>();
        private final java.util.Map<String, Integer> reused = new java.util.TreeMap<>();
        private final java.util.Map<String, Integer> shortest = new java.util.TreeMap<>();
        private final java.util.Map<String, Boolean> passed = new java.util.HashMap<>();
        private int fastest;
        volatile boolean stopped;

        Monitor() {
            super("devtest-pages");
            this.setDaemon(true);
            this.start();
        }

        @Override
        public void run() {
            while (!this.stopped) {
                this.sample("X");
                this.sample("Z");
                this.fastest = Math.max(this.fastest, Driver.MC.getFps());
                Driver.sleep(100);
            }
        }

        private void sample(String name) {
            Object axis = axis(name);
            int now;
            int[] lastUse;
            short[] pages;
            long[] glimpses;
            synchronized (axis) {
                glimpses = ((long[]) get(axis, "glimpses")).clone();
                now = (int) get(axis, "now");
                lastUse = ((int[]) get(axis, "lastUse")).clone();
                pages = ((short[]) get(axis, "pages")).clone();
            }
            int busy = 0;
            int passed = 0;
            int[] before = this.lastSeen.put(name, lastUse);
            short[] owner = this.owners.put(name, pages);
            for (int id = 0; id < pages.length; id++) {
                passed += glimpses[id] > 0 ? 1 : 0;
                busy += glimpses[id] == 0 && lastUse[id] > 0 && now - lastUse[id] < 10 ? 1 : 0;
                // 從來沒用過的號碼，lastUse 是 0
                if (owner != null && owner[id] != pages[id] && before[id] > 0 && !this.passed.getOrDefault(name + id, false)) {
                    this.reused.merge(name, 1, Integer::sum);
                    this.shortest.merge(name, now - before[id], Math::min);
                }
                this.passed.put(name + id, glimpses[id] > 0);
            }
            this.busiest.merge(name, busy, Math::max);
            this.passing.merge(name, passed, Math::max);
        }

        String report() {
            return "at up to " + this.fastest + " fps, protected at once at most " + this.busiest + ", passed by the camera at most " + this.passing + ", protected ids handed over " + this.reused + ", shortest idle before that " + this.shortest + " s";
        }
    }

    private static Object axis(String name) {
        try {
            Field field = Class.forName("me.percydan.borderremover.PagedCoords").getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object get(Object axis, String name) {
        try {
            Field field = axis.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(axis);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
