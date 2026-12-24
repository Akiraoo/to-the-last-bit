package me.percydan.borderremover.devtest.mixin;

import me.percydan.borderremover.devtest.Harness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick()V", at = @At("TAIL"))
    private void devtest$tick(CallbackInfo ci) {
        Harness.tick();
    }
}
