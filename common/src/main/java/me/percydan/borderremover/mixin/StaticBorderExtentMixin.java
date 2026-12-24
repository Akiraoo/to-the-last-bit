package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.border.WorldBorder;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 靜止的邊界。說明見 {@link WorldLimits#edgeLimit}，正在縮放的邊界是 {@link MovingBorderExtentMixin}。 */
@Mixin(targets = "net.minecraft.world.level.border.WorldBorder$StaticBorderExtent")
abstract class StaticBorderExtentMixin {
    @Shadow
    public abstract double getSize();

    @WrapOperation(method = "updateBox", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/border/WorldBorder;absoluteMaxSize:I"), require = 8)
    private int borderremover$keepVanillaEdges(WorldBorder border, Operation<Integer> original) {
        return WorldLimits.edgeLimit(border, this.getSize(), original.call(border));
    }
}
