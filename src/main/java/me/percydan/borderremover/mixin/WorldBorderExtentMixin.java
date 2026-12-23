package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.border.WorldBorder;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 原版會把邊界的四條邊裁切在絕對上限以內。上限放寬後，中心被移動過的舊世界會有一側往外跑，
 * 所以只要直徑和中心仍是原版設得出來的值，就沿用原版的上限，讓既有世界的邊界完全不變。
 */
@Mixin(targets = {
        "net.minecraft.world.level.border.WorldBorder$MovingBorderExtent",
        "net.minecraft.world.level.border.WorldBorder$StaticBorderExtent"
})
abstract class WorldBorderExtentMixin {
    /** 有多個目標類別時，Mixin 不接受可重新對應名稱的 @Shadow。 */
    @Shadow(remap = false)
    public abstract double getSize();

    @WrapOperation(method = {"getMinX", "getMinZ", "getMaxX", "getMaxZ", "updateBox"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/border/WorldBorder;absoluteMaxSize:I", opcode = Opcodes.GETFIELD), require = 8)
    private int borderremover$keepVanillaEdges(WorldBorder border, Operation<Integer> original) {
        int limit = original.call(border);
        boolean possibleInVanilla = this.getSize() <= WorldLimits.VANILLA_BORDER * 2.0
                && Math.abs(border.getCenterX()) <= WorldLimits.VANILLA_BORDER
                && Math.abs(border.getCenterZ()) <= WorldLimits.VANILLA_BORDER;
        return possibleInVanilla ? Math.min(limit, WorldLimits.VANILLA_BORDER) : limit;
    }
}
