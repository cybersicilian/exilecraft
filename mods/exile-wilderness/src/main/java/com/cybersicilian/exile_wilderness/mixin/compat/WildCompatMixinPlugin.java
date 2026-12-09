package com.cybersicilian.exile_wilderness.mixin.compat;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies a compat mixin only when its mods are installed: the package under {@code mixin.compat} names them
 * ({@code flowingfluids} Flowing Fluids, {@code flowingcreate} Flowing Fluids with Create). Without this, a missing
 * target class is a load error.
 */
public final class WildCompatMixinPlugin implements IMixinConfigPlugin {
    private static final String BASE = "com.cybersicilian.exile_wilderness.mixin.compat.";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith(BASE + "flowingfluids.")) return loaded("flowing_fluids");
        if (mixinClassName.startsWith(BASE + "flowingcreate.")) return loaded("flowing_fluids") && loaded("create");
        return true;
    }

    private static boolean loaded(String modId) {
        return LoadingModList.get() != null && LoadingModList.get().getModFileById(modId) != null;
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
