package me.percydan.borderremover.mixin.client.voxy;

import me.percydan.borderremover.client.VoxyLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 把一個區段寫進遠景資料的最後一步，載入的區塊、匯入的存檔、SeedGen 產生的地形都會經過這裡。 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.world.WorldUpdater", remap = false)
abstract class WorldUpdaterMixin {
    @Inject(method = "insertUpdate", at = @At("HEAD"), cancellable = true, remap = false)
    private static void borderremover$skipOutside(@Coerce Object world, @Coerce Object section, CallbackInfo ci) {
        VoxelizedSectionAccessor position = (VoxelizedSectionAccessor) section;
        if (!VoxyLimits.contains(position.borderremover$sectionX(), position.borderremover$sectionZ(), 16)) {
            ci.cancel();
        }
    }
}
