package me.percydan.borderremover;

import java.nio.file.Path;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

/** 向 NeoForge 查詢的東西。其他載入器在各自的資料夾有同名的類別。 */
public final class Platform {
    private Platform() {
    }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    /** 模組都載入之後才能呼叫。 */
    public static boolean isModLoaded(String id) {
        return ModList.get().isLoaded(id);
    }
}
