package me.percydan.borderremover.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * 開光影時，Iris 用這個範圍決定哪些生物要有影子，但它先把座標轉成 float，21 億格處最多差 64 格，
 * 影子距離比這短的光影包就會整片沒有影子。改成直接用原本的 double。只影響畫面，找不到要改的地方就不改。
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.frustum.BoxCuller", remap = false)
abstract class BoxCullerMixin {
    @WrapOperation(method = "isCulled(Lnet/minecraft/world/phys/AABB;)Z",
            at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/shadows/frustum/BoxCuller;isCulled(DDDDDD)Z"), remap = false, require = 0)
    private boolean borderremover$keepDouble(@Coerce Object self, double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            Operation<Boolean> original, @Local(argsOnly = true) AABB box) {
        return original.call(self, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }
}
