package me.percydan.borderremover.config;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * 決定哪些 mixin 要套用：地形選項關閉時完全不套用對應的那幾個，避免和 C2ME 之類的模組互相干擾；
 * 針對其他模組的，只在有裝那個模組時才套用。
 */
public final class BorderRemoverMixinPlugin implements IMixinConfigPlugin {
    /** 套件名稱的片段 → 它修改的模組。 */
    private static final Map<String, String> OTHER_MODS = Map.of(
            ".mixin.lithium.", "lithium",
            ".mixin.client.iris.", "iris",
            ".mixin.client.soundphysics.", "sound_physics_remastered",
            ".mixin.client.voxy.", "voxy",
            ".mixin.client.seedgen.", "voxyseedgen");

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
        for (Map.Entry<String, String> other : OTHER_MODS.entrySet()) {
            if (mixinClassName.contains(other.getKey())) {
                return LoadingModList.get().getModFileById(other.getValue()) != null;
            }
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
