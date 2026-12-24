package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldBorder.Settings.class)
abstract class WorldBorderSettingsMixin {
    /**
     * 讀檔時邊界中心的上限。直徑本來就不會被裁切。
     *
     * <p>1.21.8 以前超過上限會被裁切；1.21.9 起換了存檔格式，超過上限整份邊界都讀不回來。
     * 名稱依序是 NeoForge（1.21.8 以前、1.21.9 以後）、Fabric（同樣兩個）、Forge。
     */
    @ModifyExpressionValue(method = {"read", "lambda$static$0", "method_27358", "method_74150", "m_62037_"}, remap = false, at = {
            @At(value = "CONSTANT", args = "doubleValue=-2.9999984E7"),
            @At(value = "CONSTANT", args = "doubleValue=2.9999984E7")
    }, require = 4)
    private static double borderremover$widenCenterLimit(double original) {
        return WorldLimits.withSign(WorldLimits.BORDER, original);
    }
}
