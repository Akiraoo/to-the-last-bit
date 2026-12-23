package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelReader.class)
interface LevelReaderMixin {
    /** 原版在範圍外一律回傳亮度 15。 */
    @ModifyExpressionValue(method = "getMaxLocalRawBrightness(Lnet/minecraft/core/BlockPos;I)I", at = {
            @At(value = "CONSTANT", args = "intValue=-30000000"),
            @At(value = "CONSTANT", args = "intValue=30000000")
    }, require = 4)
    private int borderremover$widenBrightnessBounds(int original) {
        return WorldLimits.level(original);
    }
}
