package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 只有這個封包自己打包區段位置，其他都透過 {@link FriendlyByteBufMixin}。 */
@Mixin(ClientboundSectionBlocksUpdatePacket.class)
abstract class ClientboundSectionBlocksUpdatePacketMixin {
    @Shadow
    @Final
    private SectionPos sectionPos;

    @WrapOperation(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/FriendlyByteBuf;readLong()J"))
    private long borderremover$readThreeInts(FriendlyByteBuf buffer, Operation<Long> original) {
        return buffer.readSectionPos().asLong();
    }

    @WrapOperation(method = "write", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/FriendlyByteBuf;writeLong(J)Lnet/minecraft/network/FriendlyByteBuf;"))
    private FriendlyByteBuf borderremover$writeThreeInts(FriendlyByteBuf buffer, long packed, Operation<FriendlyByteBuf> original) {
        return buffer.writeSectionPos(this.sectionPos);
    }
}
