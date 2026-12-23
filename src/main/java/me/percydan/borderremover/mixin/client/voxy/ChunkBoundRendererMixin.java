package me.percydan.borderremover.mixin.client.voxy;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.client.VoxyLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 載入中的區塊有變動時，Voxy 多半不更新遠景資料，而是用一張遮罩擋住那裡的舊遠景。
 * 遮罩在著色器裡自己拆解打包後的區段座標，只懂原版的 22 位元格式，遇到區號就會畫到別的地方，
 * 拆掉的東西便留在畫面上。所以交給顯示卡之前換回原版格式，著色器則在會繞回來的座標上算距離。
 * 只影響畫面，找不到要改的地方就不改。
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.ChunkBoundRenderer", remap = false)
abstract class ChunkBoundRendererMixin {
    @ModifyVariable(method = "put", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
    private long borderremover$vanillaFormat(long section) {
        return VoxyLimits.vanillaFormat(section);
    }

    @ModifyExpressionValue(method = "<init>",
            at = @At(value = "INVOKE", target = "Lme/cortex/voxy/client/core/gl/shader/ShaderLoader;parse(Ljava/lang/String;)Ljava/lang/String;"), remap = false, require = 0)
    private String borderremover$nearestCopy(String source) {
        // 22 位元的區段座標每 2^26 格重複一次，相減之後取離鏡頭最近的那一個
        return source.replace("origin -= cameraBlockPos.xyz;", "origin -= cameraBlockPos.xyz;\n    origin.xz = (origin.xz << 6) >> 6;");
    }
}
