package me.percydan.borderremover.mixin.offset;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.config.StartupOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * genOffset 不為 0 時才套用。只在噪聲取樣的那一刻平移座標，不更動區塊本身的位置：
 * 地形、生態域、含水層、雕刻器與結構貼合都仍用真實座標運算，彼此保持一致。
 *
 * <p>這裡列的是所有直接用方塊座標取樣噪聲的密度函數。
 */
@Mixin(targets = {
        "net.minecraft.world.level.levelgen.DensityFunctions$EndIslandDensityFunction",
        "net.minecraft.world.level.levelgen.DensityFunctions$Noise",
        "net.minecraft.world.level.levelgen.DensityFunctions$Shift",
        "net.minecraft.world.level.levelgen.DensityFunctions$ShiftA",
        "net.minecraft.world.level.levelgen.DensityFunctions$ShiftB",
        "net.minecraft.world.level.levelgen.DensityFunctions$ShiftedNoise",
        "net.minecraft.world.level.levelgen.DensityFunctions$WeirdScaledSampler"
}, priority = 1500)
abstract class DensityFunctionsMixin {
    @ModifyExpressionValue(method = {
            "compute(Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;)D",
            "transform(Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;D)D"
    }, at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;blockX()I"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;blockZ()I")
    }, require = 0)
    private int borderremover$shiftSample(int original) {
        return original + StartupOptions.ACTIVE.genOffsetBlocks();
    }
}
