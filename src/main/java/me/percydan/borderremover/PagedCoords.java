package me.percydan.borderremover;

import java.lang.invoke.VarHandle;
import java.util.Arrays;
import java.util.function.LongPredicate;
import org.jetbrains.annotations.Nullable;

/**
 * 區號制：讓打包後的座標不受 ±33,554,432 限制。
 *
 * <p>遊戲到處把位置打包成一個 long，X、Z 各佔 26 位元（區段是 22 位元），超過就會繞回另一側。
 * 這裡把那 26 位元改成「10 位元區號 + 16 位元區內位置」，一區寬 65,536 格，再用一張表記錄區號代表哪一區。
 * 欄位寬度和原版相同、Y 也沒有變，所以拿這個 long 當鍵值的程式都不必改。
 *
 * <p>區號優先用原版會打包出來的那一個，只有已經被別區佔用時才換。因此原版範圍內的結果和原版一模一樣，
 * 其他模組存在硬碟上的舊資料、拿它當亂數種子的地形都不受影響。
 *
 * <p>區號只有 1,024 個。{@link PageKeeper} 每秒回報哪些區還在使用，需要新號碼時收回最久沒用的。
 * 高速飛行時，畫面每更新一次就可能經過一個新的區，更新率高的電腦一下子就會用掉上千個。
 * 但畫面執行緒對這些區只是查一下有沒有東西，沒有資料以它們為鍵值，所以另外歸為「路過」，號碼隨時可以讓出來。
 */
public final class PagedCoords {
    private static final Axis X = new Axis();
    private static final Axis Z = new Axis();

    /** 專用伺服器上沒有畫面，一直是 null。 */
    @Nullable
    static volatile Thread renderThread;

    private PagedCoords() {
    }

    // ---- BlockPos：X 26 位元、Z 26 位元、Y 12 位元 ----

    public static long block(int x, int y, int z) {
        return (long) (X.id(x >> 16) << 16 | x & 0xFFFF) << 38 | (long) (Z.id(z >> 16) << 16 | z & 0xFFFF) << 12 | y & 0xFFF;
    }

    public static int blockX(long packed) {
        int field = (int) (packed >>> 38);
        return X.pages[field >>> 16] << 16 | field & 0xFFFF;
    }

    public static int blockZ(long packed) {
        int field = (int) (packed >>> 12) & 0x3FF_FFFF;
        return Z.pages[field >>> 16] << 16 | field & 0xFFFF;
    }

    // ---- SectionPos：X 22 位元、Z 22 位元、Y 20 位元 ----

    public static long section(int x, int y, int z) {
        return (long) (X.id(x >> 12) << 12 | x & 0xFFF) << 42 | (long) (Z.id(z >> 12) << 12 | z & 0xFFF) << 20 | y & 0xF_FFFF;
    }

    public static int sectionX(long packed) {
        int field = (int) (packed >>> 42);
        return X.pages[field >>> 12] << 12 | field & 0xFFF;
    }

    public static int sectionZ(long packed) {
        int field = (int) (packed >>> 20) & 0x3F_FFFF;
        return Z.pages[field >>> 12] << 12 | field & 0xFFF;
    }

    // ---- 區號回收 ----

    /** 這個方塊座標周圍還在使用，區號不能換給別區。 */
    static void keep(int x, int z, int margin) {
        X.keep(x - margin, x + margin);
        Z.keep(z - margin, z + margin);
    }

    /**
     * 每秒呼叫一次，在 {@link #keep} 全部回報完之後。
     *
     * @return 挑出「剛閒置下來的區」的區段鍵值，沒有就是 null。以它們為鍵值的資料要趁現在清掉，
     *         否則區號換人之後，會被當成新的那一區的資料。
     */
    @Nullable
    static LongPredicate nextSecond() {
        boolean[] x = X.nextSecond();
        boolean[] z = Z.nextSecond();
        return x == null && z == null ? null
                : section -> x != null && x[(int) (section >>> 54)] || z != null && z[(int) (section >>> 32) & 0x3FF];
    }

    /** 離開世界後重新開始。 */
    static void reset() {
        X.reset();
        Z.reset();
    }

    private static final class Axis {
        private static final int IDS = 1 << 10;
        /** 這個號碼的 X 欄位可能全是 1，會等於原版當作特殊標記的 Long.MAX_VALUE，加 1 也會溢位。 */
        private static final int RESERVED = 511;
        private static final short NONE = -1;

        /** 閒置這麼多秒之後，視為已經沒有載入中的東西。 */
        private static final int UNLOADED = 5;
        /** 閒置這麼多秒之後才可以換給別區。 */
        private static final int REUSABLE = 10;
        /** 只是路過的區，閒置這麼多秒就可以換給別區；不夠用時不必等。 */
        private static final int PASSED = 2;
        /** 原版範圍內的區要拿回自己的號碼時，佔用者至少要閒置這麼多秒。 */
        private static final int ABANDONED = 40;

        /** 區號 → 區。換人之前都保留舊的，還沒處理完的舊資料仍能正確還原。 */
        private final short[] pages = new short[IDS];
        /** 區 → 區號。 */
        private final short[] ids = new short[1 << 16];
        /** 內容和 ids 相同，但只有上一秒回報過、或這一秒畫面以外的執行緒用過的區。讀取時不上鎖。 */
        private final short[] recent = new short[1 << 16];
        /** 區號最後一次用到是第幾秒。 */
        private final int[] lastUse = new int[IDS];
        private int now;
        /** 路過的區最後一次被查詢的次序，越小越久以前；不是路過的區都是 0。 */
        private final long[] glimpses = new long[IDS];
        private long lastGlimpse;

        private Axis() {
            this.reset();
        }

        private synchronized void reset() {
            Arrays.fill(this.ids, NONE);
            Arrays.fill(this.recent, NONE);
            Arrays.fill(this.glimpses, 0);
            for (int id = 0; id < IDS; id++) {
                this.pages[id] = (short) (id << 22 >> 22);
            }
            // 實體分區會查詢從 (x, 0, 0) 到 (x, -1, -1) 的範圍，這兩區必須固定在最小與最大的號碼
            this.ids[0] = this.recent[0] = 0;
            this.ids[-1 & 0xFFFF] = this.recent[-1 & 0xFFFF] = IDS - 1;
        }

        private int id(int page) {
            int id = this.recent[page & 0xFFFF];
            return id >= 0 ? id : this.assign(page);
        }

        private synchronized int assign(int page) {
            int slot = page & 0xFFFF;
            int id = this.ids[slot];
            boolean passing = Thread.currentThread() == renderThread;
            if (id >= 0 && passing && this.glimpses[id] == 0 && this.idleSeconds(id) < REUSABLE - 1) {
                // 別的執行緒用過的區，畫面執行緒看一眼不延長它的保護時間，否則來回飛同一條線會越積越多。
                // 保護快到期時才改成路過，免得下一刻就換人
                return id;
            }
            if (id < 0) {
                id = this.choose(page);
                if (this.isAssigned(id)) {
                    this.ids[this.pages[id] & 0xFFFF] = NONE;
                }
                this.pages[id] = (short) page;
                this.ids[slot] = (short) id;
            }
            this.lastUse[id] = this.now;
            this.glimpses[id] = passing ? ++this.lastGlimpse : 0;
            if (!passing) {
                // 別的執行緒從 recent 讀到號碼時，pages 必須已經寫好
                VarHandle.releaseFence();
                this.recent[slot] = (short) id;
            }
            return id;
        }

        private int choose(int page) {
            int vanilla = page & IDS - 1;
            if (this.idleSeconds(vanilla) >= (this.glimpses[vanilla] > 0 ? PASSED : ABANDONED)) {
                return vanilla;
            }
            int best = 0;
            int passed = 0;
            for (int i = 0; i < IDS; i++) {
                // 從原版離原點最遠的號碼找起，出生點附近會用到的留到最後
                int id = IDS / 2 + ((i & 1) == 0 ? i >> 1 : ~(i >> 1));
                if (this.glimpses[id] > 0) {
                    passed = passed == 0 || this.glimpses[id] < this.glimpses[passed] ? id : passed;
                } else if (this.idleSeconds(id) > this.idleSeconds(best)) {
                    best = id;
                }
            }
            if (this.isAssigned(best) && passed > 0 && (this.idleSeconds(passed) >= PASSED || this.idleSeconds(best) < REUSABLE)) {
                return passed;
            }
            if (this.idleSeconds(best) < REUSABLE) {
                throw new IllegalStateException("To the Last Bit ran out of page ids: more than 1,000 areas of 65,536 blocks were visited within "
                        + REUSABLE + " seconds");
            }
            return best;
        }

        /** 沒有人用的號碼視為閒置最久，固定和保留的號碼永遠不能換。 */
        private int idleSeconds(int id) {
            if (id == 0 || id == IDS - 1 || id == RESERVED) {
                return -1;
            }
            return this.isAssigned(id) ? this.now - this.lastUse[id] : Integer.MAX_VALUE;
        }

        private boolean isAssigned(int id) {
            return this.ids[this.pages[id] & 0xFFFF] == id;
        }

        private synchronized void keep(int from, int to) {
            for (int page = from >> 16; page <= to >> 16; page++) {
                int id = this.ids[page & 0xFFFF];
                if (id >= 0) {
                    this.lastUse[id] = this.now;
                    this.glimpses[id] = 0;
                }
            }
        }

        @Nullable
        private synchronized boolean[] nextSecond() {
            Arrays.fill(this.recent, NONE);
            boolean[] unloaded = null;
            for (int id = 0; id < IDS; id++) {
                // 路過的區沒有資料要清
                if (this.glimpses[id] == 0 && this.isAssigned(id)) {
                    int idle = this.now - this.lastUse[id];
                    if (idle == 0 || this.idleSeconds(id) < 0) {
                        // 剛回報過，接下來這一秒不必再確認
                        this.recent[this.pages[id] & 0xFFFF] = (short) id;
                    } else if (idle == UNLOADED - 1) {
                        unloaded = unloaded == null ? new boolean[IDS] : unloaded;
                        unloaded[id] = true;
                    }
                }
            }
            this.now++;
            return unloaded;
        }
    }
}
