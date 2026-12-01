package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Each town's standing with each faction (#1239), saved with the overworld: one number per town and faction, keyed
 * {@code town|faction}, missing until it first moves (then the faction's {@code start}). Also the day's gift count, so
 * {@link FactionStanding.Tuning#giftsPerDay} holds, and the last day the herald spoke for a kill, so it speaks once a
 * day. Also each town's enlisted recruits (#1282), by mob, so their upkeep and release reach them without a scan. The
 * rule is {@link FactionStanding}; this only remembers.
 */
public final class FactionStandings extends SavedData {
    private static final String NAME = "exile_legends_faction_standing";
    public static final FactionStanding.Tuning TUNING = FactionStanding.Tuning.DEFAULTS;

    private final Map<String, Integer> standing = new HashMap<>();
    /** {@code town|faction} to day * 64 + gifts that day. */
    private final Map<String, Long> gifts = new HashMap<>();
    private final Map<String, Long> heralded = new HashMap<>();
    /** Recruit mob to {@code town|faction}. */
    private final Map<UUID, String> recruits = new HashMap<>();

    public static FactionStandings get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(FactionStandings::new, FactionStandings::load, null), NAME);
    }

    private static String key(UUID town, Faction f) {
        return town + "|" + f.id();
    }

    public int standing(UUID town, Faction f) {
        if (f.locked()) return FactionStanding.MIN;
        return standing.getOrDefault(key(town, f), FactionStanding.start(f.start(), false));
    }

    public FactionStanding.Tier tier(UUID town, Faction f) {
        return FactionStanding.tier(standing(town, f), f.locked(), TUNING);
    }

    /** Applies one event on {@code day} and remembers the result. */
    public FactionStanding.Change apply(UUID town, Faction f, FactionStanding.Event e, long day) {
        String k = key(town, f);
        long g = gifts.getOrDefault(k, 0L);
        int today = g / 64 == day ? (int) (g % 64) : 0;
        FactionStanding.Change c = FactionStanding.apply(standing(town, f), e, today, f.locked(), TUNING);
        if (e == FactionStanding.Event.GIFT && c.moved()) gifts.put(k, day * 64 + today + 1);
        return remember(k, c);
    }

    /** Lifts the standing to at least {@code floor} (a boss's fall). */
    public FactionStanding.Change lift(UUID town, Faction f, int floor) {
        return remember(key(town, f), FactionStanding.lift(standing(town, f), floor, f.locked(), TUNING));
    }

    /** Whether the herald has not yet spoken today for this town and faction; marks it spoken. */
    public boolean herald(UUID town, Faction f, long day) {
        Long last = heralded.put(key(town, f), day);
        setDirty();
        return last == null || last != day;
    }

    /** Puts a recruit on the town's roll for the faction. */
    public void enlist(UUID mob, UUID town, Faction f) {
        recruits.put(mob, key(town, f));
        setDirty();
    }

    /** Takes a recruit off its roll (discharged, or gone from the world). */
    public void discharge(UUID mob) {
        if (recruits.remove(mob) != null) setDirty();
    }

    /** How many of the faction's fighters serve the town. */
    public int recruits(UUID town, Faction f) {
        String k = key(town, f);
        return (int) recruits.values().stream().filter(k::equals).count();
    }

    /** Every recruit on any roll. */
    public java.util.Set<UUID> recruits() {
        return java.util.Set.copyOf(recruits.keySet());
    }

    private FactionStanding.Change remember(String k, FactionStanding.Change c) {
        if (c.moved()) {
            standing.put(k, c.after());
            setDirty();
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag s = new CompoundTag(), g = new CompoundTag(), h = new CompoundTag(), r = new CompoundTag();
        standing.forEach(s::putInt);
        recruits.forEach((mob, k) -> r.putString(mob.toString(), k));
        tag.put("recruits", r);
        gifts.forEach(g::putLong);
        heralded.forEach(h::putLong);
        tag.put("standing", s);
        tag.put("gifts", g);
        tag.put("heralded", h);
        return tag;
    }

    private static FactionStandings load(CompoundTag tag, HolderLookup.Provider registries) {
        FactionStandings d = new FactionStandings();
        CompoundTag s = tag.getCompound("standing"), g = tag.getCompound("gifts"), h = tag.getCompound("heralded");
        for (String k : s.getAllKeys()) d.standing.put(k, s.getInt(k));
        for (String k : g.getAllKeys()) d.gifts.put(k, g.getLong(k));
        for (String k : h.getAllKeys()) d.heralded.put(k, h.getLong(k));
        CompoundTag r = tag.getCompound("recruits");
        for (String k : r.getAllKeys()) d.recruits.put(UUID.fromString(k), r.getString(k));
        return d;
    }
}
