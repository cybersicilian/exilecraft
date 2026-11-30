package io.github.stainlessstasis.manifold.port;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.slf4j.Logger;

import java.util.function.Supplier;

/**
 * 1.21.1 port (FORK.md): 26.1's {@code SavedDataType} (an id, a constructor and a codec) over 1.21.1's
 * {@link SavedData.Factory}. The codec's value is stored under one {@value #KEY} key of the saved file. A saved data
 * class keeps its {@code TYPE} constant, gets itself with {@code TYPE.get(storage)} (26.1:
 * {@code storage.computeIfAbsent(TYPE)}) and implements {@link SavedData#save} as {@code TYPE.save(this, tag, registries)}.
 */
public record SavedDataType<T extends SavedData>(ResourceLocation id, Supplier<T> constructor, Codec<T> codec) {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String KEY = "data";

    /** The file name under {@code data/}: {@code namespace_path}, slashes as underscores. */
    public String fileName() {
        return (id.getNamespace() + "_" + id.getPath()).replace('/', '_');
    }

    public SavedData.Factory<T> factory() {
        return new SavedData.Factory<>(constructor, this::load, null);
    }

    public T get(DimensionDataStorage storage) {
        return storage.computeIfAbsent(factory(), fileName());
    }

    public CompoundTag save(T data, CompoundTag tag, HolderLookup.Provider registries) {
        codec.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), data)
                .resultOrPartial(error -> LOGGER.error("Could not save {}: {}", id, error))
                .ifPresent(encoded -> tag.put(KEY, encoded));
        return tag;
    }

    private T load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains(KEY)) return constructor.get();
        return codec.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get(KEY))
                .resultOrPartial(error -> LOGGER.error("Could not load {}: {}", id, error))
                .orElseGet(constructor);
    }
}
