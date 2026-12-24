package me.percydan.borderremover.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.percydan.borderremover.LevelHolder;
import me.percydan.borderremover.WorldLimits;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityMixin implements LevelHolder {
    @Shadow
    private Level level;

    @Override
    public Level borderremover$level() {
        return this.level;
    }

    /** 名稱依序是 NeoForge（1.21.4 以前、1.21.5 以後）、Fabric、Forge。 */
    @ModifyExpressionValue(method = {"absMoveTo(DDD)V", "absSnapTo(DDD)V", "method_30634(DDD)V", "m_20248_(DDD)V"}, remap = false, at = {
            @At(value = "CONSTANT", args = "doubleValue=-3.0E7"),
            @At(value = "CONSTANT", args = "doubleValue=3.0E7")
    }, require = 4)
    private double borderremover$widenMoveLimit(double original) {
        return WorldLimits.isWidened(this.level) ? WorldLimits.withSign(WorldLimits.LEVEL, original) : original;
    }

    /** 參數的型別從 1.21.6 起換過，所以只寫名稱，依序是 NeoForge、Fabric、Forge。 */
    @ModifyExpressionValue(method = {"load", "method_5651", "m_20258_"}, remap = false, at = {
            @At(value = "CONSTANT", args = "doubleValue=-3.0000512E7"),
            @At(value = "CONSTANT", args = "doubleValue=3.0000512E7")
    }, require = 4)
    private double borderremover$widenLoadLimit(double original) {
        return WorldLimits.withSign(WorldLimits.ENTITY_LOAD, original);
    }
}
