package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.UnaryOperator;
import me.percydan.borderremover.BorderRemover;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DedicatedServerProperties.class)
abstract class DedicatedServerPropertiesMixin {
    /** 上限寫在 lambda 裡，名稱不穩定，所以改成替換整個修正函式。只放寬上限，檔案裡既有的值照舊。 */
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/dedicated/DedicatedServerProperties;get(Ljava/lang/String;Ljava/util/function/UnaryOperator;I)I"))
    private int borderremover$raiseMaxWorldSize(DedicatedServerProperties self, String key, UnaryOperator<Integer> modifier,
            int defaultValue, Operation<Integer> original) {
        if (!key.equals("max-world-size")) {
            return original.call(self, key, modifier, defaultValue);
        }
        UnaryOperator<Integer> clamp = size -> Math.max(1, Math.min(size, WorldLimits.BORDER));
        int limit = original.call(self, key, clamp, WorldLimits.BORDER);
        if (limit < WorldLimits.BORDER) {
            // 舊檔案裡會留著原版的 29999984
            BorderRemover.LOGGER.warn("server.properties has max-world-size={}, so the world border cannot go beyond that. "
                    + "Set it to {} to use the full range.", limit, WorldLimits.BORDER);
        }
        return limit;
    }
}
