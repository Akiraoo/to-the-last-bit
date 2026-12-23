package me.percydan.borderremover.mixin.client.voxy;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.percydan.borderremover.client.VoxyLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 決定要畫玩家周圍的哪些地方。界線外的編號會讓 Voxy 擲出例外，整個遊戲跟著關閉。 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.RenderDistanceTracker", remap = false)
abstract class RenderDistanceTrackerMixin {
    @Shadow(remap = false)
    private int renderDistance;
    @Shadow(remap = false)
    private double posX;
    @Shadow(remap = false)
    private double posZ;

    @Inject(method = {"add", "rem"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void borderremover$skipOutside(int x, int z, CallbackInfo ci) {
        if (!VoxyLimits.contains(x, z, VoxyLimits.ROOT_SIZE)) {
            ci.cancel();
        }
    }

    /**
     * 玩家在界線外時，圓心停在剛好什麼都畫不到的地方，停好之後就不再移動。
     * 跟著玩家跑的話，高速飛行時每一格畫面都會排進一整圈的工作，全是永遠畫不到的範圍，還會拖慢畫面。
     */
    @WrapMethod(method = "setCenterAndProcess", remap = false)
    private boolean borderremover$park(double x, double z, Operation<Boolean> original) {
        int radius = this.renderDistance;
        if (!VoxyLimits.isBlank(x, z, radius)) {
            return original.call(x, z);
        }
        return VoxyLimits.isBlank(this.posX, this.posZ, radius) ? original.call(this.posX, this.posZ)
                : original.call(VoxyLimits.park(x, radius), VoxyLimits.park(z, radius));
    }
}
