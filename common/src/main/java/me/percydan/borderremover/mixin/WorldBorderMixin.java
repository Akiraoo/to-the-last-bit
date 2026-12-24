package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldBorder.class)
abstract class WorldBorderMixin {
    /**
     * 只放寬絕對上限。預設直徑 59,999,968 刻意不動，讓既有世界的邊界維持原樣。
     *
     * <p>名稱後面的星號表示每個建構子都找，1.21.9 起有兩個，數值寫在第二個裡。
     */
    @ModifyExpressionValue(method = "<init>*", at = @At(value = "CONSTANT", args = "intValue=29999984"))
    private int borderremover$raiseAbsoluteMaxSize(int original) {
        return WorldLimits.BORDER;
    }
}
