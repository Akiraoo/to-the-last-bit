package me.percydan.borderremover.mixin.offset;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.config.StartupOptions;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** genOffset 不為 0 時才套用。說明見 {@link DensityFunctionsMixin}。 */
@Mixin(value = BlendedNoise.class, priority = 1500)
abstract class BlendedNoiseMixin {
    @ModifyExpressionValue(method = "compute", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;blockX()I"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;blockZ()I")
    }, require = 0)
    private int borderremover$shiftSample(int original) {
        return original + StartupOptions.ACTIVE.genOffsetBlocks();
    }
}
