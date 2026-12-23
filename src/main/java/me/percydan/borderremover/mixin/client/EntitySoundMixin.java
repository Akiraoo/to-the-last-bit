package me.percydan.borderremover.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.BeeSoundInstance;
import net.minecraft.client.resources.sounds.ElytraOnPlayerSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.GuardianAttackSoundInstance;
import net.minecraft.client.resources.sounds.MinecartSoundInstance;
import net.minecraft.client.resources.sounds.SnifferSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 跟著生物移動的音效，原版把位置轉成 float，1 億格處會偏 4 格。 */
@Mixin({EntityBoundSoundInstance.class, BeeSoundInstance.class, ElytraOnPlayerSoundInstance.class,
        GuardianAttackSoundInstance.class, MinecartSoundInstance.class, SnifferSoundInstance.class})
abstract class EntitySoundMixin extends AbstractSoundInstance {
    private EntitySoundMixin(ResourceLocation location, SoundSource source, RandomSource random) {
        super(location, source, random);
    }

    @ModifyExpressionValue(method = {"<init>", "tick"}, at = @At(value = "INVOKE", target = "getX()D"))
    private double borderremover$rememberX(double value, @Share("x") LocalDoubleRef x) {
        x.set(value);
        return value;
    }

    @ModifyExpressionValue(method = {"<init>", "tick"}, at = @At(value = "INVOKE", target = "getZ()D"))
    private double borderremover$rememberZ(double value, @Share("z") LocalDoubleRef z) {
        z.set(value);
        return value;
    }

    @Inject(method = {"<init>", "tick"}, at = @At("RETURN"))
    private void borderremover$exact(CallbackInfo ci, @Share("x") LocalDoubleRef x, @Share("z") LocalDoubleRef z) {
        if (x.get() != 0 || z.get() != 0) {
            this.x = x.get();
            this.z = z.get();
        }
    }
}
