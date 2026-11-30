package com.cybersicilian.exile_core.world.weather;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What the weather hazards must remember across a restart, per world: when each area last saw rain (so drought is
 * real time without rain, not time since the server started), and every flood's state, above all the blocks of water
 * it placed, so that the water always drains when the flood ends.
 */
public final class WeatherSaved extends SavedData {
    private static final String NAME = "exile_core_weather";
    private static final Factory<WeatherSaved> FACTORY = new Factory<>(WeatherSaved::new, WeatherSaved::load);

    /** One flood area: its normal water level, how high it stands now, soak and last downpour, and its placed water. */
    public static final class FloodCell {
        public int base = Integer.MIN_VALUE;
        public int rise;
        public double soak;
        public long lastPour;
        public final LongOpenHashSet placed = new LongOpenHashSet();

        public boolean active() { return rise > 0 || !placed.isEmpty(); }
    }

    /** Drought cell key to the game time it last rained there. */
    final Long2LongOpenHashMap lastRain = new Long2LongOpenHashMap();
    /** Flood cell key to its state; cells drop out once dry and drained. */
    final Long2ObjectOpenHashMap<FloodCell> floods = new Long2ObjectOpenHashMap<>();

    public static WeatherSaved get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** A cell's key from its cell coordinates. */
    public static long key(int cx, int cz) { return ((long) cx << 32) | (cz & 0xFFFFFFFFL); }

    public static int keyX(long key) { return (int) (key >> 32); }

    public static int keyZ(long key) { return (int) key; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] rain = new long[lastRain.size() * 2];
        int i = 0;
        for (Long2LongOpenHashMap.Entry e : lastRain.long2LongEntrySet()) {
            rain[i++] = e.getLongKey();
            rain[i++] = e.getLongValue();
        }
        tag.putLongArray("rain", rain);
        ListTag list = new ListTag();
        for (Map.Entry<Long, FloodCell> e : floods.entrySet()) {
            FloodCell c = e.getValue();
            CompoundTag t = new CompoundTag();
            t.putLong("key", e.getKey());
            t.putInt("base", c.base);
            t.putInt("rise", c.rise);
            t.putDouble("soak", c.soak);
            t.putLong("last_pour", c.lastPour);
            t.putLongArray("placed", c.placed.toLongArray());
            list.add(t);
        }
        tag.put("floods", list);
        return tag;
    }

    private static WeatherSaved load(CompoundTag tag, HolderLookup.Provider registries) {
        WeatherSaved d = new WeatherSaved();
        long[] rain = tag.getLongArray("rain");
        for (int i = 0; i + 1 < rain.length; i += 2) d.lastRain.put(rain[i], rain[i + 1]);
        for (Tag t : tag.getList("floods", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            FloodCell f = new FloodCell();
            f.base = c.getInt("base");
            f.rise = c.getInt("rise");
            f.soak = c.getDouble("soak");
            f.lastPour = c.getLong("last_pour");
            for (long p : c.getLongArray("placed")) f.placed.add(p);
            d.floods.put(c.getLong("key"), f);
        }
        return d;
    }
}
