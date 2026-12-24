package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.border.WorldBorder;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 正在縮放的邊界。說明見 {@link WorldLimits#edgeLimit}，靜止的邊界是 {@link StaticBorderExtentMixin}。 */
@Mixin(targets = "net.minecraft.world.level.border.WorldBorder$MovingBorderExtent")
abstract class MovingBorderExtentMixin {
    @Shadow
    public abstract double getSize();

    /** 1.21.11 起多了一個參數，所以只寫名稱，每排依序是 NeoForge、Fabric、Forge。 */
    @WrapOperation(method = {
            "getMinX", "getMinZ", "getMaxX", "getMaxZ",
            "method_11994", "method_11992", "method_11991", "method_11985",
            "m_6613_", "m_6606_", "m_6608_", "m_6619_"
    }, remap = false, at = @At(value = "FIELD", remap = true, opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/border/WorldBorder;absoluteMaxSize:I"), require = 8)
    private int borderremover$keepVanillaEdges(WorldBorder border, Operation<Integer> original) {
        return WorldLimits.edgeLimit(border, this.getSize(), original.call(border));
    }
}
