package me.percydan.borderremover.mixin.farlands;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 開啟 enableFarlands 時才套用。BlendedNoise（old_blended_noise）就是 Beta 沿用至今的地形噪聲，
 * 遠地之境由它產生。
 *
 * <p>只改這一種噪聲：其他噪聲若也失去循環，山峰會從 ±280 萬格起零星變成高牆，
 * 還沒到遠地之境地形就壞掉。
 */
@Mixin(value = BlendedNoise.class, priority = 1500)
abstract class BlendedNoiseMixin {
    /** 取消每 33,554,432 循環一次的座標，讓噪聲取樣像老版本一樣超出 int 範圍。 */
    @WrapOperation(method = "compute", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/synth/PerlinNoise;wrap(D)D"), require = 0)
    private double borderremover$dontWrap(double value, Operation<Double> original) {
        return value;
    }
}
