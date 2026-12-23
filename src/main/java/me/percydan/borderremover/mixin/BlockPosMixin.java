package me.percydan.borderremover.mixin;

import me.percydan.borderremover.PagedCoords;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/** 其他打包、還原方塊位置的方法，最後都會呼叫這三個。 */
@Mixin(BlockPos.class)
abstract class BlockPosMixin {
    /**
     * @author BorderRemover
     * @reason 改用區號制，見 {@link PagedCoords}。
     */
    @Overwrite
    public static long asLong(int x, int y, int z) {
        return PagedCoords.block(x, y, z);
    }

    /**
     * @author BorderRemover
     * @reason 改用區號制，見 {@link PagedCoords}。
     */
    @Overwrite
    public static int getX(long packed) {
        return PagedCoords.blockX(packed);
    }

    /**
     * @author BorderRemover
     * @reason 改用區號制，見 {@link PagedCoords}。
     */
    @Overwrite
    public static int getZ(long packed) {
        return PagedCoords.blockZ(packed);
    }
}
