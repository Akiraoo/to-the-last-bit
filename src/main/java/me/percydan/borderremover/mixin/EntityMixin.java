package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityMixin {
    @Shadow
    public abstract Level level();

    @ModifyExpressionValue(method = "absMoveTo(DDD)V", at = {
            @At(value = "CONSTANT", args = "doubleValue=-3.0E7"),
            @At(value = "CONSTANT", args = "doubleValue=3.0E7")
    }, require = 4)
    private double borderremover$widenMoveLimit(double original) {
        return WorldLimits.isWidened(this.level()) ? WorldLimits.withSign(WorldLimits.LEVEL, original) : original;
    }

    @ModifyExpressionValue(method = "load", at = {
            @At(value = "CONSTANT", args = "doubleValue=-3.0000512E7"),
            @At(value = "CONSTANT", args = "doubleValue=3.0000512E7")
    }, require = 4)
    private double borderremover$widenLoadLimit(double original) {
        return WorldLimits.withSign(WorldLimits.ENTITY_LOAD, original);
    }
}
