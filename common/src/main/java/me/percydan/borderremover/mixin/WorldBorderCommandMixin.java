package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.commands.WorldBorderCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldBorderCommand.class)
abstract class WorldBorderCommandMixin {
    /** {@code set} 與 {@code add} 的參數範圍。 */
    @ModifyExpressionValue(method = "register", at = {
            @At(value = "CONSTANT", args = "doubleValue=-5.9999968E7"),
            @At(value = "CONSTANT", args = "doubleValue=5.9999968E7")
    }, require = 4)
    private static double borderremover$widenDistanceArgument(double original) {
        return WorldLimits.withSign(WorldLimits.BORDER_SIZE, original);
    }

    @ModifyExpressionValue(method = "setSize", at = @At(value = "CONSTANT", args = "doubleValue=5.9999968E7"))
    private static double borderremover$raiseMaxSize(double original) {
        return WorldLimits.BORDER_SIZE;
    }

    @ModifyExpressionValue(method = "setCenter", at = @At(value = "CONSTANT", args = "doubleValue=2.9999984E7"), require = 2)
    private static double borderremover$raiseMaxCenter(double original) {
        return WorldLimits.BORDER;
    }

    /** 錯誤訊息裡顯示的上限也要跟著改。 */
    @WrapOperation(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"))
    private static MutableComponent borderremover$fixErrorMessage(String key, Object[] args, Operation<MutableComponent> original) {
        return switch (key) {
            case "commands.worldborder.set.failed.big" -> original.call(key, new Object[] {WorldLimits.BORDER_SIZE});
            case "commands.worldborder.set.failed.far" -> original.call(key, new Object[] {(double) WorldLimits.BORDER});
            default -> original.call(key, args);
        };
    }
}
