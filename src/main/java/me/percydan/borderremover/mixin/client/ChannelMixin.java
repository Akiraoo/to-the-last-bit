package me.percydan.borderremover.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.audio.Channel;
import me.percydan.borderremover.client.SoundAnchor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 只改最後交給 OpenAL 的數字；其他模組（例如 Sound Physics）仍然看到真正的世界座標。 */
@Mixin(Channel.class)
abstract class ChannelMixin {
    @WrapOperation(method = "setSelfPosition", at = @At(value = "INVOKE", target = "Lorg/lwjgl/openal/AL10;alSourcefv(II[F)V", remap = false))
    private void borderremover$useAnchor(int source, int parameter, float[] values, Operation<Void> original, @Local(argsOnly = true) Vec3 position) {
        Vec3 anchored = SoundAnchor.forSource(position);
        original.call(source, parameter, new float[] {(float) anchored.x, (float) anchored.y, (float) anchored.z});
    }
}
