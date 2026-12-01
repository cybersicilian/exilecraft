package com.cybersicilian.exile_legends.mixin.compat;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies a compat mixin only when its mod is installed. The package under {@code mixin.compat} is the target mod's id
 * ({@code alexscaves} is Alex's Caves), so a new mod needs no change here. Without this, a missing target class is a
 * load error.
 */
public final class LegendsMixinPlugin implements IMixinConfigPlugin {
    private static final String ROOT = "com.cybersicilian.exile_legends.mixin.compat.";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(ROOT)) return true;
        String rest = mixinClassName.substring(ROOT.length());
        int dot = rest.indexOf('.');
        return dot < 0 || LoadingModList.get().getModFileById(rest.substring(0, dot)) != null;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
