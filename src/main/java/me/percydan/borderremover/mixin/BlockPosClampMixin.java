package me.percydan.borderremover.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 箭與三叉戟命中方塊的位置，原版經過 float，遠處會偏掉好幾格。 */
@Mixin(BlockPos.class)
abstract class BlockPosClampMixin extends Vec3i {
    private BlockPosClampMixin(int x, int y, int z) {
        super(x, y, z);
    }

    @Inject(method = "clampLocationWithin", at = @At("HEAD"), cancellable = true)
    private void borderremover$exact(Vec3 pos, CallbackInfoReturnable<Vec3> cir) {
        cir.setReturnValue(new Vec3(borderremover$clamp(pos.x, this.getX()), borderremover$clamp(pos.y, this.getY()), borderremover$clamp(pos.z, this.getZ())));
    }

    private static double borderremover$clamp(double value, int block) {
        return Mth.clamp(value, block + 1.0E-5, block + 1.0 - 1.0E-5);
    }
}
