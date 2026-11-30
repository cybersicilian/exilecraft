package com.cybersicilian.exile_core.pollution;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * One dimension's air pollution: a sparse map from chunk (ChunkPos.toLong) to its air level, saved with the level
 * ({@code data/exile_core_pollution.dat}), and the cumulative air the level has ever emitted, which only rises and
 * drives raid evolution (#1115). The model itself is exile-rules' {@code AirModel}.
 */
public final class PollutionData extends SavedData {
    private static final String NAME = "exile_core_pollution";
    private static final Factory<PollutionData> FACTORY = new Factory<>(PollutionData::new, PollutionData::load);

    private Map<Long, Double> air = new HashMap<>();
    private double cumulative;

    public static PollutionData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** The live map, read-only by contract: replace it with {@link #set}. */
    public Map<Long, Double> air() { return air; }

    public double at(long chunk) { return air.getOrDefault(chunk, 0.0); }

    /** Adds (or, when negative, scrubs) air in one chunk now, never below zero. */
    public void add(long chunk, double amount) {
        double v = Math.max(0, at(chunk) + amount);
        if (v <= 0) air.remove(chunk); else air.put(chunk, v);
        setDirty();
    }

    /** All the air this level has emitted, scrubbed or not since. */
    public double cumulative() { return cumulative; }

    /** Counts emitted air into the cumulative total (only positive amounts count). */
    public void addCumulative(double amount) {
        if (amount <= 0) return;
        cumulative += amount;
        setDirty();
    }

    public void set(Map<Long, Double> next) {
        air = new HashMap<>(next);
        setDirty();
    }

    private static PollutionData load(CompoundTag tag, HolderLookup.Provider registries) {
        PollutionData d = new PollutionData();
        long[] cells = tag.getLongArray("cells");
        net.minecraft.nbt.ListTag values = tag.getList("values", net.minecraft.nbt.Tag.TAG_DOUBLE);
        for (int i = 0; i < Math.min(cells.length, values.size()); i++) d.air.put(cells[i], values.getDouble(i));
        d.cumulative = tag.getDouble("cumulative");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] cells = new long[air.size()];
        net.minecraft.nbt.ListTag values = new net.minecraft.nbt.ListTag();
        int i = 0;
        for (Map.Entry<Long, Double> e : air.entrySet()) {
            cells[i++] = e.getKey();
            values.add(net.minecraft.nbt.DoubleTag.valueOf(e.getValue()));
        }
        tag.putLongArray("cells", cells);
        tag.put("values", values);
        tag.putDouble("cumulative", cumulative);
        return tag;
    }
}
