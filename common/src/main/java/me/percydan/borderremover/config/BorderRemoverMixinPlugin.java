package me.percydan.borderremover.config;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * 決定哪些 mixin 要套用：地形選項關閉時完全不套用對應的那幾個，避免和 C2ME 之類的模組互相干擾；
 * 另外略過這個遊戲版本用不到的。
 */
public final class BorderRemoverMixinPlugin implements IMixinConfigPlugin {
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
        if (mixinClassName.endsWith(".lithium.ExplosionMixin")) {
            return !isInterface(targetClassName);
        }
        return true;
    }

    /** 1.21.2 起，{@code Explosion} 變成介面，套用在類別上的 mixin 不能用在它身上。 */
    private static boolean isInterface(String className) {
        try {
            return (MixinService.getService().getBytecodeProvider().getClassNode(className).access & Opcodes.ACC_INTERFACE) != 0;
        } catch (ClassNotFoundException | IOException e) {
            LogUtils.getLogger().warn("Could not look at {}, explosions beyond 30,000,000 may not break blocks together with Lithium", className, e);
            return true;
        }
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
