package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The ticks a fish's bite has left on the hook (vanilla's private {@code nibble}), for the taut_line table effect. */
@Mixin(FishingHook.class)
public interface FishingHookAccess {
    @Accessor("nibble")
    int exile$nibble();

    @Accessor("nibble")
    void exile$setNibble(int ticks);
}
