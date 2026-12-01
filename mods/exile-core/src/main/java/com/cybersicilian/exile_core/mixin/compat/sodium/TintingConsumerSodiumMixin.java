package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.render.client.TintingConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Sodium's raw vertex path through {@link TintingConsumer} (paint on block entities, dyes on armour): Sodium writes whole
 * vertices to memory and pushes them; the tint is applied to that memory and the vertices go on to the wrapped
 * consumer's own writer, so a painted chest or dyed armour keeps Sodium's fast path. Where the wrapped consumer has no
 * writer, this one reports none and Sodium falls back to the per-vertex calls, which tint as well.
 */
@Mixin(TintingConsumer.class)
abstract class TintingConsumerSodiumMixin implements VertexBufferWriter {
    @Override
    public void push(MemoryStack stack, long ptr, int count, VertexFormat format) {
        TintingConsumer self = (TintingConsumer) (Object) this;
        self.tintRaw(ptr, count, format);
        VertexBufferWriter.of(self.inner()).push(stack, ptr, count, format);
    }

    @Override
    public boolean canUseIntrinsics() {
        return VertexBufferWriter.tryOf(((TintingConsumer) (Object) this).inner()) != null;
    }

    @Override
    public boolean canUseIntrinsics(VertexFormat format) {
        return VertexBufferWriter.tryOf(((TintingConsumer) (Object) this).inner(), format) != null;
    }
}
