package me.percydan.borderremover.mixin.client.seedgen;

import com.llamalad7.mixinextras.sugar.Local;
import me.percydan.borderremover.client.VoxyLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SeedGen 產生每一塊（8×8 個區塊）之前，先問哪些已經有了。界線外回答「全部都有」，它就不會產生也不會寫入。 */
@Pseudo
@Mixin(targets = "mobius.voxyseedgen.voxy.ExistingChunks", remap = false)
abstract class ExistingChunksMixin {
    private static final long ALL = -1L;

    @Inject(method = "find", at = @At("HEAD"), cancellable = true, remap = false)
    private static void borderremover$skipOutside(CallbackInfoReturnable<Long> cir,
            @Local(argsOnly = true, ordinal = 0) int tileX, @Local(argsOnly = true, ordinal = 1) int tileZ) {
        if (!VoxyLimits.contains(tileX, tileZ, 128)) {
            cir.setReturnValue(ALL);
        }
    }
}
