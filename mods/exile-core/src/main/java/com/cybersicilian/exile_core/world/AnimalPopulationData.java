package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.wild.RegionalPopulations;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-region wild animal populations (#3341), saved with each level ({@code data/exile_core_animal_populations.dat}).
 * Keyed by 8 by 8 chunk region (matching {@link com.cybersicilian.exile_core.world.capture.AquiferData}) and entity
 * species id. Untouched or fully recovered species carry no entry and read at full carrying capacity.
 */
public final class AnimalPopulationData extends SavedData {
    private static final String NAME = "exile_core_animal_populations";
    private static final Factory<AnimalPopulationData> FACTORY = new Factory<>(AnimalPopulationData::new, AnimalPopulationData::load);

    private static final class Entry {
        double count;
        long day;
        int sampleX, sampleY, sampleZ;
        double tempC;
        double humidity;

        Entry(double count, long day, int sampleX, int sampleY, int sampleZ, double tempC, double humidity) {
            this.count = count;
            this.day = day;
            this.sampleX = sampleX;
            this.sampleY = sampleY;
            this.sampleZ = sampleZ;
            this.tempC = tempC;
            this.humidity = humidity;
        }

        BlockPos samplePos() { return new BlockPos(sampleX, sampleY, sampleZ); }

        RoomClimate.Outdoor climate() { return new RoomClimate.Outdoor(tempC, humidity); }
    }

    private final Map<Long, Map<ResourceLocation, Entry>> regions = new HashMap<>();
    private long lastTickDay = Long.MIN_VALUE;

    public static AnimalPopulationData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** The 8 by 8 chunk region key containing {@code pos}. */
    public static long region(BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        return ChunkPos.asLong(RegionalPopulations.regionCoord(chunk.x), RegionalPopulations.regionCoord(chunk.z));
    }

    /** Current count of {@code species} in {@code pos}'s region, applying any elapsed days of climate regrowth. */
    public double count(ServerLevel level, BlockPos pos, ResourceLocation species, long today) {
        long key = region(pos);
        Map<ResourceLocation, Entry> bySpecies = regions.get(key);
        if (bySpecies == null) return RegionalPopulations.DEFAULT_CAPACITY;
        Entry e = bySpecies.get(species);
        if (e == null) return RegionalPopulations.DEFAULT_CAPACITY;
        if (today > e.day) {
            RoomClimate.Outdoor climate = RoomClimates.outdoor(level, pos);
            e.count = RegionalPopulations.regrow(e.count, RegionalPopulations.DEFAULT_CAPACITY, climate, today - e.day);
            e.day = today;
            e.sampleX = pos.getX();
            e.sampleY = pos.getY();
            e.sampleZ = pos.getZ();
            e.tempC = climate.tempC();
            e.humidity = climate.humidity();
            if (e.count >= RegionalPopulations.DEFAULT_CAPACITY) {
                bySpecies.remove(species);
                if (bySpecies.isEmpty()) regions.remove(key);
            }
            setDirty();
            return e.count;
        }
        return e.count;
    }

    /** Records {@code kills} wild kills of {@code species} in {@code pos}'s region on {@code today}. */
    public double recordKills(ServerLevel level, BlockPos pos, ResourceLocation species, int kills, long today) {
        double before = count(level, pos, species, today);
        double after = RegionalPopulations.afterKills(before, kills);
        if (after >= RegionalPopulations.DEFAULT_CAPACITY) return after;
        RoomClimate.Outdoor climate = RoomClimates.outdoor(level, pos);
        long key = region(pos);
        Map<ResourceLocation, Entry> bySpecies = regions.computeIfAbsent(key, k -> new HashMap<>());
        bySpecies.put(species, new Entry(after, today, pos.getX(), pos.getY(), pos.getZ(), climate.tempC(), climate.humidity()));
        setDirty();
        return after;
    }

    /** Advances climate regrowth across all tracked depleted entries when the level's day ticks over. */
    public void tickDay(ServerLevel level, long today) {
        if (today <= lastTickDay) return;
        lastTickDay = today;
        if (regions.isEmpty()) return;
        boolean changed = false;
        Iterator<Map.Entry<Long, Map<ResourceLocation, Entry>>> regIt = regions.entrySet().iterator();
        while (regIt.hasNext()) {
            Map<ResourceLocation, Entry> bySpecies = regIt.next().getValue();
            Iterator<Map.Entry<ResourceLocation, Entry>> spIt = bySpecies.entrySet().iterator();
            while (spIt.hasNext()) {
                Entry e = spIt.next().getValue();
                if (today <= e.day) continue;
                BlockPos sample = e.samplePos();
                RoomClimate.Outdoor climate = level.isLoaded(sample) ? RoomClimates.outdoor(level, sample) : e.climate();
                e.tempC = climate.tempC();
                e.humidity = climate.humidity();
                e.count = RegionalPopulations.regrow(e.count, RegionalPopulations.DEFAULT_CAPACITY, climate, today - e.day);
                e.day = today;
                changed = true;
                if (e.count >= RegionalPopulations.DEFAULT_CAPACITY) spIt.remove();
            }
            if (bySpecies.isEmpty()) regIt.remove();
        }
        if (changed) setDirty();
    }

    /** Clears one species in {@code pos}'s region back to full carrying capacity (for tests and admin resets). */
    public void reset(BlockPos pos, ResourceLocation species) {
        long key = region(pos);
        Map<ResourceLocation, Entry> bySpecies = regions.get(key);
        if (bySpecies == null) return;
        if (bySpecies.remove(species) != null) {
            if (bySpecies.isEmpty()) regions.remove(key);
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        regions.forEach((region, bySpecies) -> bySpecies.forEach((species, e) -> {
            CompoundTag t = new CompoundTag();
            t.putLong("r", region);
            t.putString("s", species.toString());
            t.putDouble("n", e.count);
            t.putLong("day", e.day);
            t.putInt("x", e.sampleX);
            t.putInt("y", e.sampleY);
            t.putInt("z", e.sampleZ);
            t.putDouble("t", e.tempC);
            t.putDouble("h", e.humidity);
            list.add(t);
        }));
        tag.put("entries", list);
        if (lastTickDay != Long.MIN_VALUE) tag.putLong("last_day", lastTickDay);
        return tag;
    }

    private static AnimalPopulationData load(CompoundTag tag, HolderLookup.Provider registries) {
        AnimalPopulationData data = new AnimalPopulationData();
        if (tag.contains("last_day")) data.lastTickDay = tag.getLong("last_day");
        for (Tag raw : tag.getList("entries", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation species = ResourceLocation.tryParse(t.getString("s"));
            if (species == null) continue;
            double count = t.getDouble("n");
            if (count >= RegionalPopulations.DEFAULT_CAPACITY) continue;
            Entry e = new Entry(count, t.getLong("day"), t.getInt("x"), t.getInt("y"), t.getInt("z"),
                    t.getDouble("t"), t.getDouble("h"));
            data.regions.computeIfAbsent(t.getLong("r"), k -> new HashMap<>()).put(species, e);
        }
        return data;
    }
}
