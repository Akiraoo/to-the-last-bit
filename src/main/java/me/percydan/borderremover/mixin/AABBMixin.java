package me.percydan.borderremover.mixin;

import me.percydan.borderremover.CollisionPrecision;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 原版先把碰撞箱縮 1.0E-7 再檢查有沒有卡到方塊；很遠的地方縮這麼少等於沒縮，貼著牆會被當成卡住而蹲下。 */
@Mixin(AABB.class)
abstract class AABBMixin {
    @ModifyVariable(method = "deflate(D)Lnet/minecraft/world/phys/AABB;", at = @At("HEAD"), argsOnly = true)
    private double borderremover$scaleTolerance(double value) {
        return value > 0 ? CollisionPrecision.scale(value, (AABB) (Object) this) : value;
    }
}
