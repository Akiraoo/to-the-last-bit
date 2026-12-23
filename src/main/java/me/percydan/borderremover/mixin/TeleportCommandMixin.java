package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.commands.TeleportCommand;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TeleportCommand.class)
abstract class TeleportCommandMixin {
    /** 還沒放寬邊界的世界，和原版一樣拒絕傳送到 3,000 萬格以外。 */
    @WrapOperation(method = "performTeleport", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;isInSpawnableBounds(Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean borderremover$refuseUntilWidened(BlockPos pos, Operation<Boolean> original, @Local(argsOnly = true) ServerLevel level) {
        return original.call(pos) && (WorldLimits.isWidened(level) || WorldLimits.isInVanillaWorld(pos));
    }
}
