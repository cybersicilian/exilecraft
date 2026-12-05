package com.cybersicilian.exile_legends.pace;

import com.cybersicilian.exile.rules.story.Blow;
import com.cybersicilian.exile.rules.story.Pacing;
import com.cybersicilian.exile.rules.story.Tension;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every town's {@link Tension} (docs/exile-ai.md § The pace, #1718), keyed by settlement and saved with the overworld.
 * Raids and invasions ask {@link #may} before they start or are heralded, and say so with {@link #blow} when they do.
 */
public final class TownPace extends SavedData {
    public static final Pacing PACE = Pacing.defaults();
    private static final String NAME = "exile_legends_pace";
    private final Map<UUID, Tension> towns = new HashMap<>();

    public static TownPace get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TownPace::new, TownPace::load, null), NAME);
    }

    public Tension tension(UUID town) {
        return towns.getOrDefault(town, PACE.fresh());
    }

    /** Whether {@code blow} may start at this town now. */
    public boolean may(UUID town, Blow blow) {
        return PACE.may(tension(town), blow);
    }

    /** A blow falls on this town, or its herald sounds; the same {@code id} again is the same trouble going on. */
    public void blow(UUID town, Blow blow, String id) {
        change(town, t -> PACE.blow(t, blow, id));
    }

    public void hurt(UUID town, double amount) {
        change(town, t -> PACE.hurt(t, amount));
    }

    public void relieved(UUID town) {
        change(town, PACE::relieved);
    }

    /** A player is near this town on {@code day}. */
    void seen(UUID town, long day) {
        change(town, t -> PACE.seen(t, day));
    }

    /** Forgets towns that are no more. */
    void keep(Collection<UUID> standing) {
        if (towns.keySet().retainAll(standing)) setDirty();
    }

    private void change(UUID town, UnaryOperator<Tension> by) {
        Tension was = tension(town), now = by.apply(was);
        if (now.equals(was)) return;
        towns.put(town, now);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        towns.forEach((id, t) -> {
            CompoundTag c = new CompoundTag();
            c.putInt("seen", t.seen());
            c.putLong("day", t.lastDay());
            c.putInt("rest", t.restUntil());
            c.putInt("first", t.first());
            c.putString("last", t.last());
            c.putInt("lastRest", t.lastRest());
            c.putDouble("hurt", t.hurt());
            c.putBoolean("relieved", t.relieved());
            tag.put(id.toString(), c);
        });
        return tag;
    }

    private static TownPace load(CompoundTag tag, HolderLookup.Provider registries) {
        TownPace p = new TownPace();
        for (String k : tag.getAllKeys()) {
            CompoundTag c = tag.getCompound(k);
            p.towns.put(UUID.fromString(k), new Tension(c.getInt("seen"), c.getLong("day"), c.getInt("rest"),
                    c.getInt("first"), c.getString("last"), c.getInt("lastRest"), c.getDouble("hurt"),
                    c.getBoolean("relieved")));
        }
        return p;
    }
}
