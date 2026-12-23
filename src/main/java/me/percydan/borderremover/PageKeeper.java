package me.percydan.borderremover;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongPredicate;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkTicketLevelUpdatedEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/** 每秒回報一次哪些區還在使用，{@link PagedCoords} 才知道哪些區號可以換給別區。 */
final class PageKeeper {
    /** 區塊旁邊這個範圍內的位置也會被打包，例如產生地形時的鄰居。 */
    private static final int CHUNK_MARGIN = 256;
    /** 客戶端的區塊都在玩家周圍這個範圍內。 */
    private static final int CLIENT_RANGE = 4096;

    /** 出現過、還沒確定卸載完的區塊。只在伺服器執行緒上使用。 */
    private static final Map<ServerLevel, LongSet> CHUNKS = new HashMap<>();
    /** 單人世界的客戶端和伺服器共用同一張表，由客戶端更新、伺服器回報。 */
    @Nullable
    private static volatile BlockPos clientPosition;
    private static volatile long nextReport;

    private PageKeeper() {
    }

    static void register() {
        // 這時候上一個世界的伺服器和客戶端都已經關閉
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> PagedCoords.reset());
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> CHUNKS.remove(event.getLevel()));
        // ChunkEvent 不包含還在產生的區塊；C2ME 換掉區塊系統之後，也照樣會發出這個事件
        NeoForge.EVENT_BUS.addListener((ChunkTicketLevelUpdatedEvent event) -> chunks(event.getLevel()).add(event.getChunkPos()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> serverTick(event.getServer().getAllLevels()));
    }

    private static LongSet chunks(ServerLevel level) {
        return CHUNKS.computeIfAbsent(level, l -> new LongOpenHashSet());
    }

    private static void serverTick(Iterable<ServerLevel> levels) {
        if (!isReportDue()) {
            return;
        }
        levels.forEach(PageKeeper::keepLoaded);
        LongPredicate unloaded = nextSecond();
        if (unloaded != null) {
            levels.forEach(level -> forget(level, unloaded));
        }
    }

    /** @param remote 連到別台伺服器，這台電腦上沒有伺服器負責回報 */
    static void clientTick(@Nullable BlockPos position, boolean remote) {
        PagedCoords.renderThread = Thread.currentThread();
        clientPosition = position;
        if (remote && isReportDue()) {
            nextSecond();
        }
    }

    /** 照真實時間算，{@code /tick sprint} 加速時不會提早收回；伺服器卡住再久也只算一秒。 */
    private static boolean isReportDue() {
        long now = Util.getMillis();
        if (now < nextReport) {
            return false;
        }
        nextReport = now + 1000;
        return true;
    }

    @Nullable
    private static LongPredicate nextSecond() {
        BlockPos client = clientPosition;
        if (client != null) {
            PagedCoords.keep(client.getX(), client.getZ(), CLIENT_RANGE);
        }
        return PagedCoords.nextSecond();
    }

    private static void keepLoaded(ServerLevel level) {
        ChunkMap map = level.getChunkSource().chunkMap;
        LongSet chunks = chunks(level);
        // 失去載入資格的區塊要等存檔完成才會真正卸載，在那之前光照資料都還在
        chunks.removeIf(chunk -> map.getVisibleChunkIfPresent(chunk) == null && !map.pendingUnloads.containsKey(chunk));
        keep(chunks);
        // 飛出載入範圍的實體會留在沒有區塊的地方，直到下次自動存檔
        keep(level.entityManager.sectionStorage.getAllChunksWithExistingSections());
    }

    private static void keep(LongSet chunks) {
        chunks.forEach(chunk -> PagedCoords.keep(ChunkPos.getX(chunk) << 4, ChunkPos.getZ(chunk) << 4, CHUNK_MARGIN));
    }

    /** 區塊卸載後仍然留在記憶體裡、以打包座標為鍵值的資料。 */
    private static void forget(ServerLevel level, LongPredicate unloaded) {
        // 興趣點：先把還沒存的寫進硬碟再拿掉，需要時會重新讀取
        PoiManager poi = level.getPoiManager();
        LongSet sections = new LongOpenHashSet();
        poi.storage.keySet().forEach(section -> {
            if (unloaded.test(section)) {
                sections.add(section);
            }
        });
        sections.forEach(section -> poi.flush(SectionPos.of(section).chunk()));
        sections.forEach(poi::remove);
        poi.distanceTracker.levels.keySet().removeIf(unloaded);

        // 尋路用的方塊快取只有 4,096 筆，全部清掉最簡單
        Arrays.fill(level.getPathTypeCache().pathTypes, null);
    }
}
