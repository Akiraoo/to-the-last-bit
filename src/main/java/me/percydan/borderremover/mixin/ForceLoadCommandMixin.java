package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.server.commands.ForceLoadCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ForceLoadCommand.class)
abstract class ForceLoadCommandMixin {
    @ModifyExpressionValue(method = "changeForceLoad", at = {
            @At(value = "CONSTANT", args = "intValue=-30000000"),
            @At(value = "CONSTANT", args = "intValue=30000000")
    }, require = 4)
    private static int borderremover$widenForceLoadBounds(int original) {
        return WorldLimits.level(original);
    }
}
