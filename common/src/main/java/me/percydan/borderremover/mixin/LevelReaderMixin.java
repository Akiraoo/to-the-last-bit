package me.percydan.borderremover.mixin;

import me.percydan.borderremover.WorldLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(LevelReader.class)
interface LevelReaderMixin extends BlockAndTintGetter {
    /**
     * @author BorderRemover
     * @reason 內容和原版相同，只是範圍放寬；原版在範圍外一律回傳亮度 15。
     *         舊版的 Mixin 不能在介面裡只改其中一個數字，所以整個換掉。
     */
    @Overwrite
    default int getMaxLocalRawBrightness(BlockPos pos, int ambientDarkness) {
        return WorldLimits.isInWorld(pos) ? this.getRawBrightness(pos, ambientDarkness) : 15;
    }
}
