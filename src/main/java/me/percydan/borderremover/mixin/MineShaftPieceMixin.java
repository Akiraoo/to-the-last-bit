package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 廢棄礦坑檢查生態域時同樣用兩個座標相加除以二，溢位後會去讀世界另一頭的區塊，整個遊戲當掉。 */
@Mixin(targets = "net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces$MineShaftPiece")
abstract class MineShaftPieceMixin {
    @WrapOperation(method = "isInInvalidLocation", at = @At(value = "NEW", target = "(III)Lnet/minecraft/core/BlockPos$MutableBlockPos;"))
    private BlockPos.MutableBlockPos borderremover$centre(int x, int y, int z, Operation<BlockPos.MutableBlockPos> original,
            @Local(ordinal = 0) int minX, @Local(ordinal = 2) int minZ, @Local(ordinal = 3) int maxX, @Local(ordinal = 5) int maxZ) {
        return original.call((int) (((long) minX + maxX) / 2), y, (int) (((long) minZ + maxZ) / 2));
    }
}
