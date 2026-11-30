package io.github.stainlessstasis.manifold.port;

import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.jetbrains.annotations.Nullable;

/**
 * 1.21.1 port (FORK.md): the slice of 26.1's {@code net.minecraft.world.level.storage.ValueOutput} that Manifold and
 * Satiscraftory use, over a 1.21.1 {@link CompoundTag}, so upstream's save code ports unchanged.
 */
public record ValueOutput(CompoundTag tag, HolderLookup.Provider registries) {
    public <T> void store(String key, Codec<T> codec, T value) {
        codec.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), value)
                .ifSuccess(encoded -> tag.put(key, encoded));
    }

    public <T> void storeNullable(String key, Codec<T> codec, @Nullable T value) {
        if (value != null) store(key, codec, value);
    }

    public void putString(String key, String value) { tag.putString(key, value); }
    public void putBoolean(String key, boolean value) { tag.putBoolean(key, value); }
    public void putInt(String key, int value) { tag.putInt(key, value); }
    public void putLong(String key, long value) { tag.putLong(key, value); }
    public void putDouble(String key, double value) { tag.putDouble(key, value); }
    public void putFloat(String key, float value) { tag.putFloat(key, value); }
}
