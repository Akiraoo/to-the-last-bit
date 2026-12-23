package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    /** 一刻內移動超過這麼遠，就不逐格檢查碰撞。高速飛行的模組在原版大小的世界裡到不了這個速度。 */
    @Unique
    private static final double BORDERREMOVER$VAST = 500_000;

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

    /** 世界沒有放寬時，伺服器端的玩家到不了更遠的地方；送給客戶端的位置也要一致，否則兩邊會不同步。 */
    @ModifyVariable(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double borderremover$limitTeleportX(double x) {
        return WorldLimits.clampUnlessWidened(this.player.level(), x);
    }

    @ModifyVariable(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private double borderremover$limitTeleportZ(double z) {
        return WorldLimits.clampUnlessWidened(this.player.level(), z);
    }

    /**
     * 原版會檢查沿途每一格有沒有碰撞，每移動兩三百萬格就要花一秒。邊界縮小、玩家從 2.5 億格被拉回來時，
     * 伺服器會停住一分多鐘。沿途都是沒載入的區塊，本來就撞不到東西；會撞上邊界時仍然照原版處理。
     */
    @WrapOperation(method = "handleMovePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void borderremover$moveDirectly(ServerPlayer player, MoverType type, Vec3 movement, Operation<Void> original) {
        Vec3 target = player.position().add(movement);
        WorldBorder border = player.level().getWorldBorder();
        if (movement.horizontalDistance() > BORDERREMOVER$VAST && (border.isWithinBounds(target) || !border.isWithinBounds(player.position()))) {
            player.setPos(target);
        } else {
            original.call(player, type, movement);
        }
    }
}
