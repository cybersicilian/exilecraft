package com.cybersicilian.exile_commons.law.fence;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.FenceRules;
import com.cybersicilian.exile.rules.crime.Standing;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Crimes carried to each town's law, counted up to what a fence waits for ({@link FenceRules#arrives}). */
public final class FenceData extends SavedData {
    private static final String NAME = "exile_commons_fences";
    private final Map<UUID, Integer> crimes = new HashMap<>();

    private FenceData() {}

    public static FenceData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FenceData::new, FenceData::load, null), NAME);
    }

    /** Crimes carried to {@code town}'s law so far (counting stops once a fence would come). */
    public int crimes(UUID town) {
        return crimes.getOrDefault(town, 0);
    }

    /** The law's listener: a crime that raised someone's heat with a town counts toward a fence there. */
    static void heard(ServerLevel level, Standing before, Standing now, Optional<Crime> cause) {
        if (cause.isEmpty() || now.heat() <= before.heat()) return;
        get(level.getServer()).count(now.town());
    }

    void count(UUID town) {
        if (crimes(town) >= FenceRules.CRIMES_TO_ARRIVE) return;
        crimes.merge(town, 1, Integer::sum);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        crimes.forEach((town, n) -> tag.putInt(town.toString(), n));
        return tag;
    }

    private static FenceData load(CompoundTag tag, HolderLookup.Provider registries) {
        FenceData data = new FenceData();
        for (String key : tag.getAllKeys()) data.crimes.put(UUID.fromString(key), tag.getInt(key));
        return data;
    }
}
