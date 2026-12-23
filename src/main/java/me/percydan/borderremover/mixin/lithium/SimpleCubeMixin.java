package me.percydan.borderremover.mixin.lithium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import me.percydan.borderremover.CollisionPrecision;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** 和 {@link ShapesMixin} 相同的問題：另外兩個方向是否重疊、位置是否有空間，也用固定的 1.0E-7 判斷。 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.lithium.common.shapes.VoxelShapeSimpleCube", remap = false)
abstract class SimpleCubeMixin {
    @ModifyExpressionValue(method = "lessThan", at = @At(value = "CONSTANT", args = "doubleValue=1.0E-7"), remap = false)
    private static double borderremover$scaleComparison(double original, @Local(argsOnly = true, ordinal = 0) double a, @Local(argsOnly = true, ordinal = 1) double b) {
        return CollisionPrecision.scale(original, a, b);
    }

    @ModifyExpressionValue(method = "intersects(Lnet/minecraft/world/phys/AABB;DDD)Z", at = @At(value = "CONSTANT", args = "doubleValue=1.0E-7"), remap = false)
    private double borderremover$scaleIntersection(double original, @Local(argsOnly = true) AABB box) {
        return CollisionPrecision.scale(original, box);
    }
}
