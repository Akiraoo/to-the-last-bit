package me.percydan.borderremover.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.audio.Listener;
import me.percydan.borderremover.client.SoundAnchor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Listener.class)
abstract class ListenerMixin {
    @ModifyExpressionValue(method = "setTransform", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/audio/ListenerTransform;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 borderremover$useAnchor(Vec3 position) {
        return SoundAnchor.forListener(position);
    }
}
