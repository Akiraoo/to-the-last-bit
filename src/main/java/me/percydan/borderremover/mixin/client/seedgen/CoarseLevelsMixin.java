package me.percydan.borderremover.mixin.client.seedgen;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.percydan.borderremover.client.VoxyLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** SeedGen 的「延伸距離」（預設關閉）用更粗的格子畫到更遠，編號放得下，但同樣不能超出界線。 */
@Pseudo
@Mixin(targets = "mobius.voxyseedgen.voxy.CoarseLevels", remap = false)
abstract class CoarseLevelsMixin {
    @ModifyReturnValue(method = "accepts", at = @At("RETURN"), remap = false)
    private static boolean borderremover$onlyInside(boolean original, int level, int x, int y, int z) {
        return original && VoxyLimits.contains(x, z, 32 << level);
    }
}
