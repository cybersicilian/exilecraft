package io.github.stainlessstasis.satiscraftory.world;

import com.mojang.serialization.Codec;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import io.github.stainlessstasis.manifold.port.SavedDataType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

public class SpawnGuaranteeData extends SavedData {
    public static final SavedDataType<SpawnGuaranteeData> TYPE = new SavedDataType<>(
            Satiscraftory.id("spawn_guarantee"),
            SpawnGuaranteeData::new,
            Codec.BOOL.xmap(SpawnGuaranteeData::new, SpawnGuaranteeData::isIronGuaranteed)
    );

    @Override // 1.21.1 port: SavedData saves itself; the codec lives in TYPE
    public @org.jetbrains.annotations.NotNull CompoundTag save(@org.jetbrains.annotations.NotNull CompoundTag tag, HolderLookup.@org.jetbrains.annotations.NotNull Provider registries) {
        return TYPE.save(this, tag, registries);
    }

    private boolean ironGuaranteed;

    public SpawnGuaranteeData() {
        this(false);
    }

    private SpawnGuaranteeData(boolean ironGuaranteed) {
        this.ironGuaranteed = ironGuaranteed;
    }

    public static SpawnGuaranteeData get(ServerLevel overworld) {
        return TYPE.get(overworld.getDataStorage());
    }

    public boolean isIronGuaranteed() {
        return ironGuaranteed;
    }

    public void markIronGuaranteed() {
        ironGuaranteed = true;
        setDirty();
    }
}