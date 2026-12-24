package me.percydan.borderremover;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** 向 Fabric 查詢的東西。其他載入器在各自的資料夾有同名的類別。 */
public final class Platform {
    private Platform() {
    }

    public static Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static boolean isModLoaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }
}
