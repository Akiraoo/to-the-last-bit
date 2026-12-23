package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldBorder.Settings.class)
abstract class WorldBorderSettingsMixin {
    /** 讀檔時邊界中心的上限。直徑本來就不會被裁切。 */
    @ModifyExpressionValue(method = "read", at = {
            @At(value = "CONSTANT", args = "doubleValue=-2.9999984E7"),
            @At(value = "CONSTANT", args = "doubleValue=2.9999984E7")
    }, require = 4)
    private static double borderremover$widenCenterLimit(double original) {
        return WorldLimits.withSign(WorldLimits.BORDER, original);
    }
}
