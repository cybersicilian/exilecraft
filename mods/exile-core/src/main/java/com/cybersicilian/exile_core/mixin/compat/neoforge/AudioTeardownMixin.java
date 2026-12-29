package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.SessionSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Minecraft.class)
abstract class AudioTeardownMixin implements SessionSounds.Exit {
    @Shadow public ClientLevel level;
    @Shadow private boolean clientLevelTeardownInProgress;

    @Override public Object exile$exitingLevel() {
        return clientLevelTeardownInProgress ? level : null;
    }
}
