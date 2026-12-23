package me.percydan.borderremover.mixin;

import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 原版把座標乘 8 存成 int，還原時又經過 float：2.68 億格外溢位，1 億格處誤差 4 格。 */
@Mixin(ClientboundSoundPacket.class)
abstract class ClientboundSoundPacketMixin {
    @Unique
    private double borderremover$x;
    @Unique
    private double borderremover$z;

    @Inject(method = "<init>(Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;DDDFFJ)V", at = @At("TAIL"))
    private void borderremover$keep(Holder<SoundEvent> sound, SoundSource source, double x, double y, double z, float volume, float pitch, long seed, CallbackInfo ci) {
        this.borderremover$x = x;
        this.borderremover$z = z;
    }

    @Inject(method = "<init>(Lnet/minecraft/network/RegistryFriendlyByteBuf;)V", at = @At("TAIL"))
    private void borderremover$read(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        this.borderremover$x = buffer.readDouble();
        this.borderremover$z = buffer.readDouble();
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void borderremover$write(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        buffer.writeDouble(this.borderremover$x);
        buffer.writeDouble(this.borderremover$z);
    }

    @Inject(method = "getX", at = @At("HEAD"), cancellable = true)
    private void borderremover$getX(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(this.borderremover$x);
    }

    @Inject(method = "getZ", at = @At("HEAD"), cancellable = true)
    private void borderremover$getZ(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(this.borderremover$z);
    }
}
