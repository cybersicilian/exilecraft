package com.cybersicilian.exile_legends.raids.invasion;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What outriders have told their forces, per invasion and town (#2185): how many came home, the herald held back by a
 * slain one, the bearing of the camp they rode home to, and the day one was last sent. Saved with the overworld. The
 * riders themselves are not saved: one left in an unloaded chunk is gone ({@link OutriderManager}).
 */
public final class OutriderData extends SavedData {
    private static final String NAME = "exile_legends_outriders";

    /** One force's word on one town. */
    public static final class Word {
        public int reports;
        /** The force can't be heralded against the town before this day. */
        public long heldUntil = -1;
        /** The bearing (radians) from the town's centre to the camp its outriders ride home to; NaN for none yet. */
        public double camp = Double.NaN;
        /** The day an outrider was last sent (or the day's roll failed). */
        public long lastDay = -1;
    }

    private final Map<String, Word> words = new HashMap<>();

    public static OutriderData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(OutriderData::new, OutriderData::load, null), NAME);
    }

    private static String key(String invasion, UUID town) {
        return invasion + "|" + town;
    }

    public Word word(String invasion, UUID town) {
        return words.computeIfAbsent(key(invasion, town), k -> new Word());
    }

    /** Whether a slain outrider still holds the force's herald back from the town. */
    public boolean held(String invasion, UUID town, long day) {
        Word w = words.get(key(invasion, town));
        return w != null && day < w.heldUntil;
    }

    /** The herald's chance against the town, raised by the reports that came home. */
    public double odds(String invasion, UUID town, double chance) {
        Word w = words.get(key(invasion, town));
        return Outriders.odds(chance, w == null ? 0 : w.reports);
    }

    /** The camp's bearing from the town, once an outrider has ridden home to it. */
    public OptionalDouble camp(String invasion, UUID town) {
        Word w = words.get(key(invasion, town));
        return w == null || Double.isNaN(w.camp) ? OptionalDouble.empty() : OptionalDouble.of(w.camp);
    }

    /** The force was heralded against the town: what its outriders told it is spent. */
    public void heralded(String invasion, UUID town) {
        Word w = words.get(key(invasion, town));
        if (w == null) return;
        w.reports = 0;
        w.camp = Double.NaN;
        setDirty();
    }

    /** Records an outrider's end: reports and the hold move by {@link Outriders}' rules, and a camp it reached is kept. */
    public void end(String invasion, UUID town, Outriders.Outcome outcome, long day, double campBearing) {
        Word w = word(invasion, town);
        w.reports = Outriders.reportsAfter(w.reports, outcome);
        w.heldUntil = Outriders.heldAfter(w.heldUntil, day, outcome);
        if (outcome != Outriders.Outcome.SLAIN) w.camp = campBearing;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        words.forEach((k, w) -> {
            CompoundTag c = new CompoundTag();
            c.putInt("reports", w.reports);
            c.putLong("held", w.heldUntil);
            if (!Double.isNaN(w.camp)) c.putDouble("camp", w.camp);
            c.putLong("last", w.lastDay);
            all.put(k, c);
        });
        tag.put("words", all);
        return tag;
    }

    private static OutriderData load(CompoundTag tag, HolderLookup.Provider registries) {
        OutriderData d = new OutriderData();
        CompoundTag all = tag.getCompound("words");
        for (String k : all.getAllKeys()) {
            CompoundTag c = all.getCompound(k);
            Word w = new Word();
            w.reports = c.getInt("reports");
            w.heldUntil = c.getLong("held");
            w.camp = c.contains("camp") ? c.getDouble("camp") : Double.NaN;
            w.lastDay = c.getLong("last");
            d.words.put(k, w);
        }
        return d;
    }
}
