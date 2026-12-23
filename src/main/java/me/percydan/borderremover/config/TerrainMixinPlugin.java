package me.percydan.borderremover.config;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** 地形選項關閉時完全不套用對應的 mixin，避免和 C2ME 之類的模組互相干擾。 */
public final class TerrainMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        StartupOptions options = StartupOptions.ACTIVE;
        if (mixinClassName.endsWith(".farlands.ImprovedNoiseMixin")) {
            return options.shardFarlands();
        }
        if (mixinClassName.contains(".mixin.farlands.")) {
            return options.enableFarlands();
        }
        if (mixinClassName.contains(".mixin.offset.")) {
            return options.genOffset() != 0;
        }
        return true;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
