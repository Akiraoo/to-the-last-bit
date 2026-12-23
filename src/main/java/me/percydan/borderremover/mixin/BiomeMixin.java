package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 高山雪線的起伏，原版經過 float，遠處會變成一大格一大格。3,000 萬以內維持原版結果。 */
@Mixin(Biome.class)
abstract class BiomeMixin {
    @WrapOperation(method = "getHeightAdjustedTemperature", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/synth/PerlinSimplexNoise;getValue(DDZ)D"))
    private double borderremover$exact(PerlinSimplexNoise noise, double x, double z, boolean useNoiseOffsets, Operation<Double> original, @Local(argsOnly = true) BlockPos pos) {
        boolean far = Math.abs(pos.getX()) > 30_000_000 || Math.abs(pos.getZ()) > 30_000_000;
        return far ? original.call(noise, pos.getX() / 8.0, pos.getZ() / 8.0, useNoiseOffsets) : original.call(noise, x, z, useNoiseOffsets);
    }
}
