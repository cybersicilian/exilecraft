package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile.rules.WaterCapture;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The water under each region (#475): one aquifer per 8 by 8 chunks, shared by every well on it. Wells draw from it;
 * it recharges by the day ({@link WaterCapture#rechargeMb}), lazily, from the downfall where a well asks. An untouched
 * region is full. Saved with the level ({@code data/exile_core_aquifer.dat}).
 */
public final class AquiferData extends SavedData {
    private static final String NAME = "exile_core_aquifer";
    private static final Factory<AquiferData> FACTORY = new Factory<>(AquiferData::new, AquiferData::load);
    static final int REGION_SHIFT = 3;

    /** One region's water table: what it holds and the day it last recharged. */
    private record Table(int heldMb, long day) {}

    private final Map<Long, Table> tables = new HashMap<>();

    public static AquiferData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** The region a chunk is in. */
    public static long region(ChunkPos chunk) {
        return ChunkPos.asLong(chunk.x >> REGION_SHIFT, chunk.z >> REGION_SHIFT);
    }

    /** What the region holds today, mB, after the days since it was last read have recharged it. */
    public int held(long region, long today, int rechargeMbDay) {
        Table t = tables.get(region);
        if (t == null) return WaterCapture.AQUIFER_MB;
        long days = Math.max(0, today - t.day());
        return days == 0 ? t.heldMb() : WaterCapture.recharged(t.heldMb(), (int) Math.min(Integer.MAX_VALUE, days * rechargeMbDay));
    }

    /** Draws up to {@code wantMb} from the region; returns what it gave. */
    public int draw(long region, long today, int rechargeMbDay, int wantMb) {
        WaterCapture.Draw d = WaterCapture.draw(held(region, today, rechargeMbDay), wantMb);
        tables.put(region, new Table(d.heldMb(), today));
        setDirty();
        return d.givenMb();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        tables.forEach((region, t) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("r", region);
            e.putInt("mb", t.heldMb());
            e.putLong("day", t.day());
            list.add(e);
        });
        tag.put("tables", list);
        return tag;
    }

    private static AquiferData load(CompoundTag tag, HolderLookup.Provider registries) {
        AquiferData data = new AquiferData();
        for (Tag t : tag.getList("tables", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            data.tables.put(e.getLong("r"), new Table(e.getInt("mb"), e.getLong("day")));
        }
        return data;
    }
}
