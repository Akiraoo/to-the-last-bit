package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.LevelHolder;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    /** 玩家與載具的移動封包共用這個方法。 */
    @ModifyExpressionValue(method = "clampHorizontal", at = {
            @At(value = "CONSTANT", args = "doubleValue=-3.0E7"),
            @At(value = "CONSTANT", args = "doubleValue=3.0E7")
    }, require = 2)
    private static double borderremover$widenPacketLimit(double original) {
        return WorldLimits.withSign(WorldLimits.LEVEL, original);
    }

    /**
     * 世界沒有放寬時，伺服器端的玩家到不了更遠的地方；送給客戶端的位置也要一致，否則兩邊會不同步。
     *
     * <p>1.21.2 起原版傳送時不再裁切伺服器端的位置，兩邊本來就一致，這個方法也換了參數，所以找不到時略過。
     */
    @ModifyVariable(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private double borderremover$limitTeleportX(double x) {
        return WorldLimits.clampUnlessWidened(((LevelHolder) this.player).borderremover$level(), x);
    }

    /** @see #borderremover$limitTeleportX */
    @ModifyVariable(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private double borderremover$limitTeleportZ(double z) {
        return WorldLimits.clampUnlessWidened(((LevelHolder) this.player).borderremover$level(), z);
    }
}
