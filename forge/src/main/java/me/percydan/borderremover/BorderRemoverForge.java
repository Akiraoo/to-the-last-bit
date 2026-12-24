package me.percydan.borderremover;

import me.percydan.borderremover.config.StartupOptions;
import net.minecraftforge.fml.common.Mod;

/** Forge 1.20～1.20.4 的入口。NeoForge 1.20.1 還在用 Forge 的架構，所以也用這一個。 */
@Mod(BorderRemover.MOD_ID)
public final class BorderRemoverForge {
    public BorderRemoverForge() {
        StartupOptions.createFileIfMissing();
        BorderRemover.start();
    }
}
