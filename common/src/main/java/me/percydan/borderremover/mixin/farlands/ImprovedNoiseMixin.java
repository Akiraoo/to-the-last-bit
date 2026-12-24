package me.percydan.borderremover.mixin.farlands;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 開啟 shardFarlands 時才套用。算法與原版相同，差別只在格子座標先轉成 float，
 * 超過 2^24 後精度不足，格內位移會跳出 0~1，地形因此碎裂。
 */
@Mixin(value = ImprovedNoise.class, priority = 1500)
abstract class ImprovedNoiseMixin {
    @Shadow
    @Final
    public double xo;
    @Shadow
    @Final
    public double yo;
    @Shadow
    @Final
    public double zo;

    @Inject(method = "noise(DDDDD)D", at = @At("HEAD"), cancellable = true, require = 0)
    private void borderremover$shardNoise(double x, double y, double z, double yScale, double yMax, CallbackInfoReturnable<Double> cir) {
        double sampleX = x + this.xo;
        double sampleY = y + this.yo;
        double sampleZ = z + this.zo;
        int gridX = Mth.floor(sampleX);
        int gridY = Mth.floor(sampleY);
        int gridZ = Mth.floor(sampleZ);
        double deltaX = sampleX - (float) gridX;
        double deltaY = sampleY - (float) gridY;
        double deltaZ = sampleZ - (float) gridZ;
        double smear = 0.0;
        if (yScale != 0.0) {
            double limit = yMax >= 0.0 && yMax < deltaY ? yMax : deltaY;
            smear = Mth.floor(limit / yScale + 1.0E-7F) * yScale;
        }
        cir.setReturnValue(this.sampleAndLerp(gridX, gridY, gridZ, deltaX, deltaY - smear, deltaZ, deltaY));
    }

    @Inject(method = "noiseWithDerivative", at = @At("HEAD"), cancellable = true, require = 0)
    private void borderremover$shardNoiseWithDerivative(double x, double y, double z, double[] values, CallbackInfoReturnable<Double> cir) {
        double sampleX = x + this.xo;
        double sampleY = y + this.yo;
        double sampleZ = z + this.zo;
        int gridX = Mth.floor(sampleX);
        int gridY = Mth.floor(sampleY);
        int gridZ = Mth.floor(sampleZ);
        cir.setReturnValue(this.sampleWithDerivative(gridX, gridY, gridZ,
                sampleX - (float) gridX, sampleY - (float) gridY, sampleZ - (float) gridZ, values));
    }

    @Shadow
    private double sampleAndLerp(int gridX, int gridY, int gridZ, double deltaX, double weirdDeltaY, double deltaZ, double deltaY) {
        throw new AssertionError();
    }

    @Shadow
    private double sampleWithDerivative(int gridX, int gridY, int gridZ, double deltaX, double deltaY, double deltaZ, double[] noiseValues) {
        throw new AssertionError();
    }
}
