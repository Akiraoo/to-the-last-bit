package me.percydan.borderremover.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;

/**
 * 遊戲啟動時讀到的地形選項，執行期間不會再變。
 *
 * <p>mixin 在模組建構之前就要決定是否套用，那時 {@link BorderRemoverConfig} 還沒註冊，
 * 所以這裡直接讀同一份檔案。檔案不存在或內容有誤時一律視為關閉。
 *
 * <p>這個類別會在 mixin 準備階段載入，不可以引用任何 Minecraft 類別。
 */
public record StartupOptions(boolean enableFarlands, boolean shardFarlands, int genOffset) {
    /** 平移量本身換算成方塊後的安全範圍。X 或 Z 加上它之後超出 int 的地方，取樣會繞回另一側，地形出現一條斷層。 */
    static final int MAX_GEN_OFFSET = 118_000_000;

    private static final StartupOptions DISABLED = new StartupOptions(false, false, 0);

    public static final StartupOptions ACTIVE = read(FMLPaths.CONFIGDIR.get().resolve(BorderRemoverConfig.FILE_NAME));

    public boolean changesTerrain() {
        return !this.equals(DISABLED);
    }

    public int genOffsetBlocks() {
        return this.genOffset * 16;
    }

    private static StartupOptions read(Path file) {
        if (!Files.isRegularFile(file)) {
            return DISABLED;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            UnmodifiableConfig config = new TomlParser().parse(reader);
            return new StartupOptions(
                    config.get(BorderRemoverConfig.ENABLE_FARLANDS) instanceof Boolean farlands && farlands,
                    config.get(BorderRemoverConfig.SHARD_FARLANDS) instanceof Boolean shard && shard,
                    config.get(BorderRemoverConfig.GEN_OFFSET) instanceof Number offset
                            ? Math.clamp(offset.longValue(), -MAX_GEN_OFFSET, MAX_GEN_OFFSET)
                            : 0);
        } catch (Exception e) {
            LogUtils.getLogger().warn("Could not read {}, terrain options stay off", file, e);
            return DISABLED;
        }
    }
}
