package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile.rules.world.Contamination.Kind;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * One dimension's land contamination (#2524), beside {@code PollutionData} and saved the same way
 * ({@code data/exile_core_contamination.dat}): per {@link Kind}, a sparse map from chunk (ChunkPos.toLong) to its
 * level and the game tick it was last written. Reads decay it lazily from that stamp ({@link Contamination}); writes
 * settle the decay first, then stamp. Each contaminated chunk also keeps which of its 256 columns have been scraped,
 * so a column's topsoil is taken once; fresh contamination on the chunk clears the record.
 */
public final class ContaminationData extends SavedData {
    private static final String NAME = "exile_core_contamination";
    private static final Factory<ContaminationData> FACTORY = new Factory<>(ContaminationData::new, ContaminationData::load);

    /** A chunk's level of one kind, as of game tick {@code stamp}. */
    private record Cell(double level, long stamp) {}

    private final Map<Kind, Map<Long, Cell>> cells = new EnumMap<>(Kind.class);
    /** Scraped columns per chunk, bit {@code (x & 15) + 16 * (z & 15)} of four longs. */
    private final Map<Long, long[]> scraped = new HashMap<>();

    public static ContaminationData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** The chunk's level of {@code kind} at tick {@code now}, decayed since its stamp. */
    public double level(long chunk, Kind kind, long now) {
        Map<Long, Cell> m = cells.get(kind);
        Cell c = m == null ? null : m.get(chunk);
        return c == null ? 0 : Contamination.decayedTicks(c.level(), now - c.stamp(), kind);
    }

    /** The chunk's level of every kind together at tick {@code now}. */
    public double level(long chunk, long now) {
        double sum = 0;
        for (Kind k : cells.keySet()) sum += level(chunk, k, now);
        return sum;
    }

    /** Adds {@code amount} of {@code kind} to the chunk at tick {@code now}; fresh ground can be scraped again. */
    public void add(long chunk, Kind kind, double amount, long now) {
        if (amount <= 0) return;
        put(chunk, kind, level(chunk, kind, now) + amount, now);
        scraped.remove(chunk);
        setDirty();
    }

    /** Multiplies every kind in the chunk by {@code factor} at tick {@code now}; returns how much was taken. */
    public double scale(long chunk, double factor, long now) {
        double taken = 0;
        for (Kind k : Kind.values()) {
            double was = level(chunk, k, now);
            if (was <= 0) continue;
            double left = was * Math.max(0, factor);
            put(chunk, k, left, now);
            taken += was - left;
        }
        if (taken > 0) setDirty();
        return taken;
    }

    /** Marks column ({@code x}, {@code z}) of the chunk scraped; false when it already was. */
    public boolean scrape(long chunk, int x, int z) {
        long[] bits = scraped.computeIfAbsent(chunk, k -> new long[Contamination.COLUMNS / 64]);
        int i = (x & 15) + 16 * (z & 15);
        long bit = 1L << (i & 63);
        if ((bits[i >> 6] & bit) != 0) return false;
        bits[i >> 6] |= bit;
        setDirty();
        return true;
    }

    /** Every chunk with some contamination on record (decayed or not), a copy. */
    public Set<Long> chunks() {
        Set<Long> out = new HashSet<>();
        for (Map<Long, Cell> m : cells.values()) out.addAll(m.keySet());
        return out;
    }

    /** Forgets the chunk entirely (GameTests clean up after themselves). */
    public void clear(long chunk) {
        for (Map<Long, Cell> m : cells.values()) m.remove(chunk);
        cells.values().removeIf(Map::isEmpty);
        scraped.remove(chunk);
        setDirty();
    }

    private void put(long chunk, Kind kind, double level, long now) {
        if (level < Contamination.FLOOR) {
            Map<Long, Cell> m = cells.get(kind);
            if (m != null) {
                m.remove(chunk);
                if (m.isEmpty()) cells.remove(kind);
            }
            for (Map<Long, Cell> other : cells.values()) if (other.containsKey(chunk)) return;
            scraped.remove(chunk);
            return;
        }
        cells.computeIfAbsent(kind, k -> new HashMap<>()).put(chunk, new Cell(level, now));
    }

    private static ContaminationData load(CompoundTag tag, HolderLookup.Provider registries) {
        ContaminationData d = new ContaminationData();
        for (Kind k : Kind.values()) {
            if (!tag.contains(k.id())) continue;
            CompoundTag one = tag.getCompound(k.id());
            long[] at = one.getLongArray("cells");
            long[] stamps = one.getLongArray("stamps");
            ListTag levels = one.getList("values", Tag.TAG_DOUBLE);
            int n = Math.min(at.length, Math.min(stamps.length, levels.size()));
            Map<Long, Cell> m = new HashMap<>();
            for (int i = 0; i < n; i++) m.put(at[i], new Cell(levels.getDouble(i), stamps[i]));
            if (!m.isEmpty()) d.cells.put(k, m);
        }
        CompoundTag scrapedTag = tag.getCompound("scraped");
        for (String key : scrapedTag.getAllKeys()) {
            long[] bits = scrapedTag.getLongArray(key);
            if (bits.length == Contamination.COLUMNS / 64) {
                try {
                    d.scraped.put(Long.parseLong(key), bits);
                } catch (NumberFormatException ignored) {
                    // a hand-edited key: drop it, the column record is only a convenience
                }
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        for (Map.Entry<Kind, Map<Long, Cell>> k : cells.entrySet()) {
            Map<Long, Cell> m = k.getValue();
            long[] at = new long[m.size()];
            long[] stamps = new long[m.size()];
            ListTag levels = new ListTag();
            int i = 0;
            for (Map.Entry<Long, Cell> e : m.entrySet()) {
                at[i] = e.getKey();
                stamps[i++] = e.getValue().stamp();
                levels.add(DoubleTag.valueOf(e.getValue().level()));
            }
            CompoundTag one = new CompoundTag();
            one.putLongArray("cells", at);
            one.putLongArray("stamps", stamps);
            one.put("values", levels);
            tag.put(k.getKey().id(), one);
        }
        CompoundTag scrapedTag = new CompoundTag();
        scraped.forEach((chunk, bits) -> scrapedTag.putLongArray(Long.toString(chunk), bits));
        tag.put("scraped", scrapedTag);
        return tag;
    }
}
