package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.world.LevelChunkAuxiliaryLightManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelChunkAuxiliaryLightManager.class)
abstract class LevelChunkAuxiliaryLightManagerMixin {
    @Shadow
    @Final
    private LevelChunk owner;

    /**
     * 這是遊戲裡唯一把打包後的數字存進硬碟的地方，而遠處的區號每次開世界都可能不同。
     * 光源一定在自己的區塊裡，只取區塊內的位置就不必管區號。
     */
    @WrapOperation(method = "deserializeNBT(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/ListTag;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;of(J)Lnet/minecraft/core/BlockPos;"))
    private BlockPos borderremover$locateInOwnChunk(long packed, Operation<BlockPos> original) {
        BlockPos pos = original.call(packed);
        return this.owner.getPos().getBlockAt(SectionPos.sectionRelative(pos.getX()), pos.getY(), SectionPos.sectionRelative(pos.getZ()));
    }
}
