package com.cybersicilian.exile_core.mixin.compat.sodium;

import net.caffeinemc.mods.sodium.client.gl.arena.GlBufferArena;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlMutableBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = GlBufferArena.class, remap = false)
public interface SpareArenaAccess {
    @Accessor("freeBuffers")
    static GlMutableBuffer[] exile$free() { throw new AssertionError(); }

    @Accessor("freeBufferCount")
    static void exile$count(int value) { throw new AssertionError(); }
}
