package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.LevelHolder;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
    @ModifyExpressionValue(method = "tick", at = {
            @At(value = "CONSTANT", args = "doubleValue=-2.9999999E7"),
            @At(value = "CONSTANT", args = "doubleValue=2.9999999E7")
    }, require = 4)
    private double borderremover$widenPlayerLimit(double original) {
        return WorldLimits.isWidened(((LevelHolder) this).borderremover$level()) ? WorldLimits.withSign(WorldLimits.PLAYER, original) : original;
    }
}
