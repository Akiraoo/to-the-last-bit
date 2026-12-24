package me.percydan.borderremover;

import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import java.nio.file.Path;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

/** 向 Forge 查詢的東西。其他載入器在各自的資料夾有同名的類別。 */
public final class Platform {
    static {
        // 決定要套用哪些 mixin 時就會載入這個類別，比真正套用早。Forge 1.20.3 不會自動啟動包在 jar 裡的 MixinExtras，
        // 少了它，大部分的 mixin 會被默默略過、不會報錯，所以在這裡啟動。其他版本已經啟動過，重複呼叫沒有作用
        MixinExtrasBootstrap.init();
    }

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
