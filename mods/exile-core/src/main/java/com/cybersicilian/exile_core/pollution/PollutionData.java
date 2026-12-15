package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirMix;
import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import java.util.EnumMap;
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
 *
 * <p>What the air is made of (#977): beside the total, a sparse map per compound ({@link AirMix}), stepped with it, so
 * a chunk's {@link #shares} say how much of its air is sulphur dioxide, carbon dioxide, soot, mercury or arsenic. Air
 * saved before #977 has no compound record: its chunks have no shares until new smoke reaches them.</p>
 */
public final class PollutionData extends SavedData {
    private static final String NAME = "exile_core_pollution";
    private static final Factory<PollutionData> FACTORY = new Factory<>(PollutionData::new, PollutionData::load);

    private Map<Long, Double> air = new HashMap<>();
    private double cumulative;
    private Map<Compound, Map<Long, Double>> mix = new EnumMap<>(Compound.class);

    public static PollutionData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** The live map, read-only by contract: replace it with {@link #set}. */
    public Map<Long, Double> air() { return air; }

    public double at(long chunk) { return air.getOrDefault(chunk, 0.0); }

    /** Adds (or, when negative, scrubs) air in one chunk now, never below zero; new air is the default smoke. */
    public void add(long chunk, double amount) { add(chunk, amount, AirMixes.INSTANCE.fallback()); }

    /**
     * Adds air of a known makeup to one chunk now; a negative amount scrubs, taking from every compound by its share,
     * so scrubbing never changes what the air is made of.
     */
    public void add(long chunk, double amount, Mix makeup) {
        double v = Math.max(0, at(chunk) + amount);
        if (v <= 0) air.remove(chunk); else air.put(chunk, v);
        if (amount > 0) {
            AirMix.split(amount, makeup).forEach((c, a) -> mix.computeIfAbsent(c, k -> new HashMap<>()).merge(chunk, a, Double::sum));
        } else if (amount < 0) {
            Map<Compound, Double> shares = shares(chunk);
            for (Map.Entry<Compound, Double> e : shares.entrySet()) {
                Map<Long, Double> m = mix.get(e.getKey());
                double left = m.getOrDefault(chunk, 0.0) + amount * e.getValue();
                if (left <= 0 || v <= 0) m.remove(chunk); else m.put(chunk, left);
            }
            mix.values().removeIf(Map::isEmpty);
        }
        setDirty();
    }

    /**
     * Takes up to {@code amount} of one compound out of a chunk's air (a grow room's crops taking carbon dioxide,
     * #3120), leaving the other compounds as they were, so the air left is made of less of it. Returns what was taken.
     */
    public double take(long chunk, Compound c, double amount) {
        Map<Long, Double> m = mix.get(c);
        if (m == null || !(amount > 0)) return 0;
        double has = Math.min(m.getOrDefault(chunk, 0.0), at(chunk));
        double taken = Math.min(has, amount);
        if (taken <= 0) return 0;
        double left = m.get(chunk) - taken;
        if (left <= 0) m.remove(chunk); else m.put(chunk, left);
        if (m.isEmpty()) mix.remove(c);
        double v = at(chunk) - taken;
        if (v <= 0) air.remove(chunk); else air.put(chunk, v);
        setDirty();
        return taken;
    }

    /** The live compound maps, read-only by contract: replace them with {@link #setMix}. */
    public Map<Compound, Map<Long, Double>> mix() { return mix; }

    /** Each compound's share of a chunk's air; empty when it has none on record. */
    public Map<Compound, Double> shares(long chunk) { return AirMix.shares(mix, chunk); }

    public void setMix(Map<Compound, Map<Long, Double>> next) {
        mix = new EnumMap<>(Compound.class);
        next.forEach((c, m) -> { if (!m.isEmpty()) mix.put(c, new HashMap<>(m)); });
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
        CompoundTag mixTag = tag.getCompound("mix");
        for (Compound c : Compound.values()) {
            if (!mixTag.contains(c.id())) continue;
            CompoundTag one = mixTag.getCompound(c.id());
            long[] at = one.getLongArray("cells");
            net.minecraft.nbt.ListTag amounts = one.getList("values", net.minecraft.nbt.Tag.TAG_DOUBLE);
            Map<Long, Double> m = new HashMap<>();
            for (int i = 0; i < Math.min(at.length, amounts.size()); i++) m.put(at[i], amounts.getDouble(i));
            if (!m.isEmpty()) d.mix.put(c, m);
        }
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
        CompoundTag mixTag = new CompoundTag();
        for (Map.Entry<Compound, Map<Long, Double>> c : mix.entrySet()) {
            long[] at = new long[c.getValue().size()];
            net.minecraft.nbt.ListTag amounts = new net.minecraft.nbt.ListTag();
            int j = 0;
            for (Map.Entry<Long, Double> e : c.getValue().entrySet()) {
                at[j++] = e.getKey();
                amounts.add(net.minecraft.nbt.DoubleTag.valueOf(e.getValue()));
            }
            CompoundTag one = new CompoundTag();
            one.putLongArray("cells", at);
            one.put("values", amounts);
            mixTag.put(c.getKey().id(), one);
        }
        tag.put("mix", mixTag);
        return tag;
    }
}
