package me.percydan.borderremover.mixin.lithium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import me.percydan.borderremover.CollisionPrecision;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Lithium 換掉了方塊的碰撞形狀，各自計算碰撞，用的也是固定的 1.0E-7。這裡的座標已經是單一方向的。 */
@Pseudo
@Mixin(targets = {
        "net.caffeinemc.mods.lithium.common.shapes.VoxelShapeSimpleCube",
        "net.caffeinemc.mods.lithium.common.shapes.VoxelShapeAlignedCuboid",
        "net.caffeinemc.mods.lithium.common.shapes.VoxelShapeAlignedCuboidOffset"
}, remap = false)
abstract class ShapesMixin {
    @ModifyExpressionValue(method = {"calculatePenetration(DDDDD)D", "calculatePenetration(DDIDDD)D", "calculatePenetration(DDIDDDD)D"}, at = {
            @At(value = "CONSTANT", args = "doubleValue=1.0E-7"), @At(value = "CONSTANT", args = "doubleValue=-1.0E-7")}, remap = false)
    private static double borderremover$scaleTolerance(double original, @Local(argsOnly = true, ordinal = 0) double min, @Local(argsOnly = true, ordinal = 1) double max) {
        return CollisionPrecision.scale(original, min, max);
    }
}
