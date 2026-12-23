package me.percydan.borderremover.mixin.farlands;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 開啟 enableFarlands 時才套用，讓溢位的密度照老版本的規則處理：正的是石頭，負的是空氣。
 *
 * <p>1.18 起會先看密度落在哪個範圍，再決定套用哪一種洞穴。溢位後的負值小於下限 -1,000,000，
 * 因此被當成地底深處，本來該是空氣的地方也變成石頭，整片地形成了一塊實心石頭。
 */
@Mixin(targets = "net.minecraft.world.level.levelgen.DensityFunctions$RangeChoice", priority = 1500)
abstract class RangeChoiceMixin {
    /** 原版資料用 ±1,000,000 代表正常噪聲不可能出現的數值。 */
    @Unique
    private static final double BORDERREMOVER$OVERFLOW = 1_000_000.0;

    @WrapOperation(method = "compute", at = @At(value = "INVOKE", ordinal = 2,
            target = "Lnet/minecraft/world/level/levelgen/DensityFunction;compute(Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;)D"),
            require = 0)
    private double borderremover$keepOverflow(DensityFunction whenOutOfRange, DensityFunction.FunctionContext context,
            Operation<Double> original, @Local(ordinal = 0) double density) {
        return Math.abs(density) > BORDERREMOVER$OVERFLOW ? density : original.call(whenOutOfRange, context);
    }

    @WrapOperation(method = "fillArray", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/level/levelgen/DensityFunction;compute(Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;)D"),
            require = 0)
    private double borderremover$keepOverflowInArray(DensityFunction whenOutOfRange, DensityFunction.FunctionContext context,
            Operation<Double> original, @Local(ordinal = 0) double density) {
        return Math.abs(density) > BORDERREMOVER$OVERFLOW ? density : original.call(whenOutOfRange, context);
    }
}
