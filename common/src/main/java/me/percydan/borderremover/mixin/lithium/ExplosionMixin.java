package me.percydan.borderremover.mixin.lithium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lithium（Forge 上是 Radium 和 Canary）重寫了爆炸計算，裡面寫死原版的 ±30,000,000，放寬後的地方會炸不掉方塊。
 * 沒有裝這些模組時，遊戲裡沒有這個方法，會自動略過。
 *
 * <p>優先順序的數字要比它們大，等它們把方法加進遊戲之後才找得到。
 * 這是 1.21.1 以前的類別，之後的版本是 {@link ServerExplosionMixin}。
 */
@Mixin(value = Explosion.class, priority = 1500)
abstract class ExplosionMixin {
    @ModifyExpressionValue(method = "performRayCast", remap = false, at = {
            @At(value = "CONSTANT", args = "intValue=-30000000"),
            @At(value = "CONSTANT", args = "intValue=30000000")
    }, require = 0)
    private int borderremover$widenBlastRange(int original) {
        return WorldLimits.level(original);
    }
}
