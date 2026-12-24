package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkPos.class)
abstract class ChunkPosMixin {
    /**
     * 原版拿 (1875066, 1875066) 當「無效區塊」的代號，換算成座標是 30,001,056。
     * 邊界放寬後那裡是真的走得到的區塊，不移開的話它永遠不會載入。
     */
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "CONSTANT", args = "intValue=1875066"), require = 2)
    private static int borderremover$moveInvalidChunk(int original) {
        return WorldLimits.INVALID_CHUNK;
    }
}
