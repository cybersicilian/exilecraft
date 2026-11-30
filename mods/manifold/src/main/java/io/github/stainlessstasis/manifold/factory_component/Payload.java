package io.github.stainlessstasis.manifold.factory_component;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Representation of "a thing moving through the factory."
 */
public record Payload(ResourceLocation itemId, int count, @Nullable Map<String, Object> extraData) {
    public Payload(ResourceLocation itemId) {
        this(itemId, 1, null);
    }

    public Payload(ResourceLocation itemId, int count) {
        this(itemId, count, null);
    }

    public boolean hasExtraData() {
        return extraData != null && !extraData.isEmpty();
    }

    public Payload withCount(int newCount) {
        return new Payload(itemId, newCount, extraData);
    }

    @Override
    public @NotNull String toString() {
        return "Payload(" + itemId + (count != 1 ? " x" + count : "") + ")";
    }
}

