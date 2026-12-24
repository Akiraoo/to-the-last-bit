package me.percydan.borderremover.devtest.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 測試時不要跳出視窗。Forge 和 NeoForge 在別的地方建立視窗，由 Harness 在第一刻藏起來。 */
@Mixin(Window.class)
abstract class WindowMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", remap = false,
            target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"), require = 0)
    private long devtest$hide(int width, int height, CharSequence title, long monitor, long share, Operation<Long> original) {
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        return original.call(width, height, title, monitor, share);
    }
}
