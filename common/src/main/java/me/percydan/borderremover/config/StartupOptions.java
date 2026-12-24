package me.percydan.borderremover.config;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import me.percydan.borderremover.Platform;

/**
 * 遊戲啟動時從設定檔讀到的地形選項，執行期間不會再變。
 *
 * <p>mixin 在模組建構之前就要決定是否套用，而且不是每種載入器都有內建設定，所以這裡自己讀檔。
 * 只需要認得「名稱 = 值」，檔案不存在或內容有誤時一律視為關閉。
 *
 * <p>這個類別會在 mixin 準備階段載入，不可以引用任何 Minecraft 類別。
 */
public record StartupOptions(boolean enableFarlands, boolean shardFarlands, int genOffset) {
    public static final String FILE_NAME = "borderremover.toml";
    public static final String ENABLE_FARLANDS = "enableFarlands";
    public static final String SHARD_FARLANDS = "shardFarlands";
    public static final String GEN_OFFSET = "genOffset";

    /** 再大的話，方塊座標加上平移量會超出 int。 */
    public static final int MAX_GEN_OFFSET = 132_000_000;

    /** 設定檔裡的說明，英文在前。 */
    public static final String[] ENABLE_FARLANDS_COMMENT = {
            "Bring back the Far Lands, starting around X/Z = 12,550,821 and shaped by the terrain rules used before 1.18.",
            "恢復遠地之境，起點約在 X/Z = 12,550,821，地形照 1.18 以前的規則生成。",
            "Only affects newly generated chunks. 只影響新產生的區塊。",
            "Does not work together with C2ME, which replaces the noise code. 與 C2ME 並用時不會正常出現。"};
    public static final String[] SHARD_FARLANDS_COMMENT = {
            "Reproduce the float precision loss that shreds terrain long before the Far Lands begin. Needs enableFarlands.",
            "重現浮點數精度不足造成的破碎地形，還沒到遠地之境就會開始碎裂。需要同時開啟 enableFarlands。"};
    public static final String[] GEN_OFFSET_COMMENT = {
            "Shift generated terrain by this many chunks on both X and Z. 784426 puts the Far Lands next to spawn. 0 = off.",
            "把地形在 X 與 Z 方向平移這麼多個區塊。784426 約等於把遠地之境移到出生點附近，0 表示不平移。"};

    private static final StartupOptions DISABLED = new StartupOptions(false, false, 0);

    public static final StartupOptions ACTIVE = read(file());

    public boolean changesTerrain() {
        return !this.equals(DISABLED);
    }

    public int genOffsetBlocks() {
        return this.genOffset * 16;
    }

    /** 沒有設定檔時建立一份全部關閉的，並附上說明。 */
    public static void createFileIfMissing() {
        Path file = file();
        if (Files.exists(file)) {
            return;
        }
        StringBuilder text = new StringBuilder("# Restart the game after changing this file. 改完要重新啟動遊戲才會生效。\n\n");
        append(text, ENABLE_FARLANDS_COMMENT, ENABLE_FARLANDS, false);
        append(text, SHARD_FARLANDS_COMMENT, SHARD_FARLANDS, false);
        append(text, GEN_OFFSET_COMMENT, GEN_OFFSET, 0);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            LogUtils.getLogger().warn("Could not create {}", file, e);
        }
    }

    private static void append(StringBuilder text, String[] comment, String name, Object value) {
        for (String line : comment) {
            text.append("# ").append(line).append('\n');
        }
        text.append(name).append(" = ").append(value).append("\n\n");
    }

    private static Path file() {
        return Platform.configDir().resolve(FILE_NAME);
    }

    private static StartupOptions read(Path file) {
        if (!Files.isRegularFile(file)) {
            return DISABLED;
        }
        try {
            Map<String, String> values = new HashMap<>();
            // 名稱和值都是英數字，用這種編碼讀，說明文字被別的編輯器存成什麼編碼都不會出錯
            for (String line : Files.readAllLines(file, StandardCharsets.ISO_8859_1)) {
                String text = line.split("#", 2)[0];
                int equals = text.indexOf('=');
                if (equals > 0) {
                    values.put(text.substring(0, equals).trim(), text.substring(equals + 1).trim());
                }
            }
            long offset = Long.parseLong(values.getOrDefault(GEN_OFFSET, "0").replace("_", ""));
            return new StartupOptions(values.getOrDefault(ENABLE_FARLANDS, "").equals("true"), values.getOrDefault(SHARD_FARLANDS, "").equals("true"),
                    (int) Math.max(-MAX_GEN_OFFSET, Math.min(MAX_GEN_OFFSET, offset)));
        } catch (IOException | NumberFormatException e) {
            LogUtils.getLogger().warn("Could not read {}, terrain options stay off", file, e);
            return DISABLED;
        }
    }
}
