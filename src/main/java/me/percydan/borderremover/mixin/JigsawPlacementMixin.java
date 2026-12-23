package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 原版用「(最大 + 最小) / 2」求村莊之類結構的中心，超過 2 的 30 次方會溢位，中心會跑到世界另一頭。 */
@Mixin(JigsawPlacement.class)
abstract class JigsawPlacementMixin {
    @Unique
    private static final String ADD_PIECES = "addPieces(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;Lnet/minecraft/core/Holder;Ljava/util/Optional;ILnet/minecraft/core/BlockPos;ZLjava/util/Optional;ILnet/minecraft/world/level/levelgen/structure/pools/alias/PoolAliasLookup;Lnet/minecraft/world/level/levelgen/structure/pools/DimensionPadding;Lnet/minecraft/world/level/levelgen/structure/templatesystem/LiquidSettings;)Ljava/util/Optional;";

    @ModifyVariable(method = ADD_PIECES, at = @At("STORE"), ordinal = 2)
    private static int borderremover$centreX(int original, @Local BoundingBox box) {
        return (int) (((long) box.maxX() + box.minX()) / 2);
    }

    @ModifyVariable(method = ADD_PIECES, at = @At("STORE"), ordinal = 3)
    private static int borderremover$centreZ(int original, @Local BoundingBox box) {
        return (int) (((long) box.maxZ() + box.minZ()) / 2);
    }
}
