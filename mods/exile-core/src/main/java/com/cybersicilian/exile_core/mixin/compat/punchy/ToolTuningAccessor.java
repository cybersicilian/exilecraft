package com.cybersicilian.exile_core.mixin.compat.punchy;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import punchy.client.render.ToolTuning;
import punchy.config.PunchyTuningConfig.CustomAnimationEntry;

@Mixin(value = ToolTuning.class, remap = false)
public interface ToolTuningAccessor {
    @Accessor("DEFAULT_ANIMATIONS")
    static List<CustomAnimationEntry> exile$defaults() {
        throw new AssertionError();
    }

    @Invoker("mergeAnimationEntries")
    static List<CustomAnimationEntry> exile$merge(List<CustomAnimationEntry> specific, List<CustomAnimationEntry> defaults) {
        throw new AssertionError();
    }
}
