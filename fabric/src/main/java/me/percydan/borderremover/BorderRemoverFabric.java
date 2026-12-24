package me.percydan.borderremover;

import me.percydan.borderremover.config.StartupOptions;
import net.fabricmc.api.ModInitializer;

/** Fabric 的入口，不需要 Fabric API。Quilt 也用這一個。 */
public final class BorderRemoverFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        StartupOptions.createFileIfMissing();
        BorderRemover.start();
    }
}
