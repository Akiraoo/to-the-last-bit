package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    /** 單人世界用這個值；專用伺服器會改讀 server.properties，見 {@link DedicatedServerPropertiesMixin}。 */
    @ModifyExpressionValue(method = "getAbsoluteMaxWorldSize", at = @At(value = "CONSTANT", args = "intValue=29999984"))
    private int borderremover$raiseMaxWorldSize(int original) {
        return WorldLimits.BORDER;
    }
}
