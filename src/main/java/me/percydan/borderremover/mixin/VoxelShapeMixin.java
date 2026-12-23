package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import me.percydan.borderremover.CollisionPrecision;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 原版的容許誤差固定是 1.0E-7，座標超過 2 的 30 次方後比 double 的刻度還小，貼著牆就會穿過去。 */
@Mixin(value = VoxelShape.class, priority = 1500)
abstract class VoxelShapeMixin {
    @ModifyExpressionValue(method = "collideX", at = {@At(value = "CONSTANT", args = "doubleValue=1.0E-7"), @At(value = "CONSTANT", args = "doubleValue=-1.0E-7")})
    private double borderremover$scaleTolerance(double original, @Local(argsOnly = true) AABB box) {
        return CollisionPrecision.scale(original, box);
    }
}
