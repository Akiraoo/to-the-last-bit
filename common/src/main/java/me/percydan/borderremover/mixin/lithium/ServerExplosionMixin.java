package me.percydan.borderremover.mixin.lithium;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1.21.2 起，爆炸計算搬到了這個類別，說明見 {@link ExplosionMixin}。
 * 兩個名稱是同一個類別，依序是 NeoForge 和 Fabric；更早的版本兩個都沒有，會自動略過。
 */
@Pseudo
@Mixin(targets = {"net.minecraft.world.level.ServerExplosion", "net.minecraft.class_9892"}, remap = false, priority = 1500)
abstract class ServerExplosionMixin {
    @ModifyExpressionValue(method = "performRayCast", remap = false, at = {
            @At(value = "CONSTANT", args = "intValue=-30000000"),
            @At(value = "CONSTANT", args = "intValue=30000000")
    }, require = 0)
    private int borderremover$widenBlastRange(int original) {
        return WorldLimits.level(original);
    }
}
