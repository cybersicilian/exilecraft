package com.cybersicilian.exile_core.regard;

import com.cybersicilian.exile.rules.regard.Regard;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The pack's one store of regard a character holds (#2490 M3, {@link Regard}): toward a faction, a house or a figure,
 * keyed by {@code Characters.id} and the subject. Core-faction standing (#2112) and opinion between people (#2314) are
 * rows here, never stores of their own. A row not written yet reads as {@code rest} (a first impression, a faction's
 * start). Kept on the overworld; saved as {@code holder|kind|id -> value}.
 */
public final class RegardLedger extends SavedData {
    static final String NAME = "exile_core_regard";

    private final Map<Regard.Key, Integer> rows = new HashMap<>();

    public static RegardLedger get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(RegardLedger::new, RegardLedger::load, null), NAME);
    }

    /** What {@code holder} feels toward {@code subject}, or {@code rest} before anything moved it. */
    public int of(UUID holder, Regard.Subject subject, int rest) {
        return rows.getOrDefault(new Regard.Key(holder, subject), Regard.clamp(rest));
    }

    /** Moves a row by a deed's {@code delta}, good deeds grown by {@code warmth}; returns the new regard. */
    public int move(UUID holder, Regard.Subject subject, int rest, int delta, double warmth, double roll) {
        int after = Regard.move(of(holder, subject, rest), delta, warmth, roll);
        rows.put(new Regard.Key(holder, subject), after);
        setDirty();
        return after;
    }

    /** A day's fading of every row toward {@code rest} of its subject's kind; rows back at rest are dropped. */
    public void fade(java.util.function.ToIntFunction<Regard.Subject> rest) {
        rows.replaceAll((k, v) -> Regard.fade(v, rest.applyAsInt(k.subject())));
        rows.entrySet().removeIf(e -> e.getValue() == rest.applyAsInt(e.getKey().subject()));
        setDirty();
    }

    /** Every row {@code holder} holds. */
    public void forEach(UUID holder, BiConsumer<Regard.Subject, Integer> each) {
        rows.forEach((k, v) -> {
            if (k.holder().equals(holder)) each.accept(k.subject(), v);
        });
    }

    static RegardLedger load(CompoundTag tag, HolderLookup.Provider provider) {
        RegardLedger l = new RegardLedger();
        for (String key : tag.getAllKeys()) {
            String[] p = key.split("\\|", 3);
            if (p.length != 3) continue;
            try {
                l.rows.put(new Regard.Key(UUID.fromString(p[0]), new Regard.Subject(Regard.Kind.valueOf(p[1]), p[2])),
                        tag.getInt(key));
            } catch (IllegalArgumentException ignored) {
                // a row from a kind or holder this build doesn't know: skip it
            }
        }
        return l;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        rows.forEach((k, v) -> tag.putInt(k.holder() + "|" + k.subject().kind().name() + "|" + k.subject().id(), v));
        return tag;
    }
}
