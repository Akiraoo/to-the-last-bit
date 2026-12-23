package me.percydan.borderremover.mixin.client.voxy;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.percydan.borderremover.client.VoxyLimits;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** 界線外的區塊連轉換都不必做，反正最後不會寫入。 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.service.VoxelIngestService", remap = false)
abstract class VoxelIngestServiceMixin {
    @ModifyReturnValue(method = "shouldIngestSection", at = @At("RETURN"), remap = false)
    private static boolean borderremover$skipOutside(boolean original, LevelChunkSection section, int x, int y, int z) {
        return original && VoxyLimits.contains(x, z, 16);
    }
}
