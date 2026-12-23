package me.percydan.borderremover.mixin;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/** 兩台電腦的區號表不同，不能直接傳打包後的數字，改傳三個整數。 */
@Mixin(FriendlyByteBuf.class)
abstract class FriendlyByteBufMixin {
    /**
     * @author BorderRemover
     * @reason 見類別說明。
     */
    @Overwrite
    public static BlockPos readBlockPos(ByteBuf buffer) {
        return new BlockPos(buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    /**
     * @author BorderRemover
     * @reason 見類別說明。
     */
    @Overwrite
    public static void writeBlockPos(ByteBuf buffer, BlockPos pos) {
        buffer.writeInt(pos.getX()).writeInt(pos.getY()).writeInt(pos.getZ());
    }

    /**
     * @author BorderRemover
     * @reason 見類別說明。
     */
    @Overwrite
    public SectionPos readSectionPos() {
        FriendlyByteBuf buffer = (FriendlyByteBuf) (Object) this;
        return SectionPos.of(buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    /**
     * @author BorderRemover
     * @reason 見類別說明。
     */
    @Overwrite
    public FriendlyByteBuf writeSectionPos(SectionPos pos) {
        FriendlyByteBuf buffer = (FriendlyByteBuf) (Object) this;
        buffer.writeInt(pos.x()).writeInt(pos.y()).writeInt(pos.z());
        return buffer;
    }
}
