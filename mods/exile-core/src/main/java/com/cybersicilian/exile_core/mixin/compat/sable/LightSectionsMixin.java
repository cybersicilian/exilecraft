package com.cybersicilian.exile_core.mixin.compat.sable;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** CompatMixinPlugin replaces only the verified membership expression in Sable 2.0.6. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.neoforge.compatibility.flywheel.SableFlywheelLightStorage",
        priority = 1, remap = false)
abstract class LightSectionsMixin {
    @Unique
    private static boolean exile$hasSection(Int2ObjectMap<Long2IntMap> scenes, long section) {
        if (scenes.isEmpty()) return false;
        // Static lighting uses scene zero. A lone moving scene can have any other ID.
        if (scenes.size() == 1) {
            var only = scenes.get(0);
            if (only != null) return only.containsKey(section);
        }
        for (var scene : scenes.values()) {
            if (scene.containsKey(section)) return true;
        }
        return false;
    }
}
