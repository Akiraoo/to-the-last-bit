package me.percydan.borderremover.mixin.client.voxy;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.voxelization.VoxelizedSection", remap = false)
public interface VoxelizedSectionAccessor {
    @Accessor(value = "x", remap = false)
    int borderremover$sectionX();

    @Accessor(value = "z", remap = false)
    int borderremover$sectionZ();
}
