package me.percydan.borderremover;

import com.mojang.logging.LogUtils;
import me.percydan.borderremover.config.BorderRemoverConfig;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@Mod(BorderRemover.MOD_ID)
public final class BorderRemover {
    public static final String MOD_ID = "borderremover";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BorderRemover(IEventBus modBus, ModContainer container) {
        BorderRemoverConfig.register(container);
        PageKeeper.register();
        modBus.addListener(PagedProtocol::register);
        NeoForge.EVENT_BUS.addListener(BorderRemover::onServerStarted);
    }

    /** 專用伺服器的上限寫在 server.properties，舊檔案裡會留著原版的 29999984。 */
    private static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        int limit = server.getAbsoluteMaxWorldSize();
        if (server.isDedicatedServer() && limit < WorldLimits.BORDER) {
            LOGGER.warn("server.properties has max-world-size={}, so the world border cannot go beyond that. "
                    + "Set it to {} to use the full range.", limit, WorldLimits.BORDER);
        }
    }
}
