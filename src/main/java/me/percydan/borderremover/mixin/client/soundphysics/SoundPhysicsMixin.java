package me.percydan.borderremover.mixin.client.soundphysics;

import me.percydan.borderremover.client.SoundAnchor;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sound Physics Remastered 會自己改寫音源位置，要換成和聽者相同的基準點，否則遠處會聽不到。 */
@Pseudo
@Mixin(targets = "com.sonicether.soundphysics.SoundPhysics", remap = false)
abstract class SoundPhysicsMixin {
    @ModifyVariable(method = "setSoundPos", at = @At("HEAD"), argsOnly = true, remap = false)
    private static Vec3 borderremover$useAnchor(Vec3 position) {
        return SoundAnchor.forSource(position);
    }
}
