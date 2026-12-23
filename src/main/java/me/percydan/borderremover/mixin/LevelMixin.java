package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
abstract class LevelMixin {
    @ModifyExpressionValue(method = "isInWorldBoundsHorizontal", at = {
            @At(value = "CONSTANT", args = "intValue=-30000000"),
            @At(value = "CONSTANT", args = "intValue=30000000")
    }, require = 4)
    private static int borderremover$widenWorldBounds(int original) {
        return WorldLimits.level(original);
    }

    @ModifyExpressionValue(method = "getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I", at = {
            @At(value = "CONSTANT", args = "intValue=-30000000"),
            @At(value = "CONSTANT", args = "intValue=30000000")
    }, require = 4)
    private int borderremover$widenHeightmapBounds(int original) {
        return WorldLimits.level(original);
    }
}
