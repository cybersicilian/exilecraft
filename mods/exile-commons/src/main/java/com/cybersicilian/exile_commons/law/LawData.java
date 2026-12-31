package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.ExileCommons;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The law's records (#1427, docs/crime/law.md), saved with the overworld: each town's heat on each character, each
 * town's rolled temper, the reports witnesses are still carrying, and where each resident sleeps (for ownership while
 * they are away). Heat is kept as of the day it last changed and fades from there when read, so nothing ticks it.
 */
final class LawData extends SavedData {
    private static final String NAME = ExileCommons.MOD_ID + "_law";

    /** Heat with one town as it stood on {@code day}. */
    record Record(int heat, long day) {}

    /** A report on its way, with the report it is one witness's copy of (siblings drop once one is carried). */
    private record Carrying(Law.Pending pending, UUID report) {}

    private final Map<UUID, Map<UUID, Record>> heat = new HashMap<>();
    private final Map<UUID, Charter.Temper> tempers = new HashMap<>();
    private final List<Carrying> carrying = new ArrayList<>();
    final CompoundTag rumours=new CompoundTag();
    private final Map<UUID, Long> beds = new HashMap<>();
    /** Which heat records are a court's warrants rather than a town's (docs/crime/realm.md). */
    private final java.util.Set<UUID> courts = new java.util.HashSet<>();

    static LawData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LawData::new, LawData::load, null), NAME);
    }

    // ---- heat ------------------------------------------------------------------------------------------------------

    /** {@code player}'s heat with {@code town} on day {@code today}, faded. */
    int heat(UUID town, UUID player, long today) {
        Record r = heat.getOrDefault(town, Map.of()).get(player);
        return r == null ? 0 : Heat.fade(r.heat(), today - r.day());
    }

    /** Sets the heat as of {@code today}; none forgets the record. */
    void setHeat(UUID town, UUID player, int value, long today) {
        if (value <= 0) {
            Map<UUID, Record> m = heat.get(town);
            if (m != null && m.remove(player) != null && m.isEmpty()) heat.remove(town);
        } else {
            heat.computeIfAbsent(town, t -> new HashMap<>()).put(player, new Record(value, today));
        }
        setDirty();
    }

    /** Notes that {@code id}'s heat records are a court's warrants, kept apart from the towns'. */
    void court(UUID id) {
        if (courts.add(id)) setDirty();
    }

    /** Every court where {@code player} has a warrant on day {@code today}, by court. */
    Map<UUID, Integer> warrantsOf(UUID player, long today) {
        Map<UUID, Integer> out = new LinkedHashMap<>();
        for (UUID c : courts) {
            int h = heat(c, player, today);
            if (h > 0) out.put(c, h);
        }
        return out;
    }

    /** Every town where {@code player} has heat on day {@code today}, by town. */
    Map<UUID, Integer> heatOf(UUID player, long today) {
        Map<UUID, Integer> out = new LinkedHashMap<>();
        heat.forEach((town, m) -> {
            if (courts.contains(town)) return;
            Record r = m.get(player);
            int h = r == null ? 0 : Heat.fade(r.heat(), today - r.day());
            if (h > 0) out.put(town, h);
        });
        return out;
    }

    // ---- charters --------------------------------------------------------------------------------------------------

    Optional<Charter.Temper> temper(UUID town) {
        return Optional.ofNullable(tempers.get(town));
    }

    void temper(UUID town, Charter.Temper temper) {
        tempers.put(town, temper);
        setDirty();
    }

    // ---- reports on their way --------------------------------------------------------------------------------------

    /** Every report still on its way. */
    List<Law.Pending> pending() {
        List<Law.Pending> out = new ArrayList<>(carrying.size());
        for (Carrying c : carrying) out.add(c.pending());
        return out;
    }

    /** True when {@code witness} carries anything against {@code offender}: the "!" over their head. */
    boolean carries(UUID witness, UUID offender) {
        for (Carrying c : carrying) {
            if (c.pending().witness().equals(witness) && c.pending().offender().equals(offender)) return true;
        }
        return false;
    }

    /** Adds one witness's copy of {@code report}. */
    void add(Law.Pending p, UUID report) {
        carrying.add(new Carrying(p, report));
        setDirty();
    }

    /** The reports due by game time {@code now}, soonest first. */
    List<Law.Pending> due(long now) {
        List<Law.Pending> out = new ArrayList<>();
        for (Carrying c : carrying) if (c.pending().dueGameTime() <= now) out.add(c.pending());
        out.sort(java.util.Comparator.comparingLong(Law.Pending::dueGameTime));
        return out;
    }

    /** All copies of precisely the incidents this witness is carrying, including their own. */
    List<Law.Pending> copies(UUID witness, UUID offender) {
        var reports = new java.util.HashSet<UUID>();
        for (Carrying c : carrying) {
            if (c.pending().witness().equals(witness) && c.pending().offender().equals(offender))
                reports.add(c.report());
        }
        return carrying.stream().filter(c -> reports.contains(c.report()) && c.pending().offender().equals(offender))
                .map(Carrying::pending).toList();
    }

    /** Takes {@code p} and every other witness's copy of its report off the road; false when it was already gone. */
    boolean carried(Law.Pending p) {
        UUID report = null;
        for (Carrying c : carrying) if (c.pending().id().equals(p.id())) report = c.report();
        if (report == null) return false;
        UUID r = report;
        removeIf(c -> c.report().equals(r));
        return true;
    }

    /** Drops the reports {@code which} picks; how many. */
    int drop(Predicate<Law.Pending> which) {
        return removeIf(c -> which.test(c.pending()));
    }

    private int removeIf(Predicate<Carrying> which) {
        int before = carrying.size();
        carrying.removeIf(which);
        int dropped = before - carrying.size();
        if (dropped > 0) setDirty();
        return dropped;
    }

    // ---- beds ------------------------------------------------------------------------------------------------------

    /** Where {@code resident} last slept, if known. */
    Optional<BlockPos> bed(UUID resident) {
        Long b = beds.get(resident);
        return b == null ? Optional.empty() : Optional.of(BlockPos.of(b));
    }

    void bed(UUID resident, BlockPos bed) {
        Long was = beds.put(resident, bed.asLong());
        if (was == null || was != bed.asLong()) setDirty();
    }

    // ---- saving ----------------------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag h = new ListTag();
        heat.forEach((town, m) -> m.forEach((player, r) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("town", town);
            t.putUUID("player", player);
            t.putInt("heat", r.heat());
            t.putLong("day", r.day());
            h.add(t);
        }));
        tag.put("heat", h);
        ListTag ch = new ListTag();
        tempers.forEach((town, temper) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("town", town);
            t.putString("temper", temper.name());
            ch.add(t);
        });
        tag.put("tempers", ch);
        ListTag pl = new ListTag();
        for (Carrying c : carrying) pl.add(saved(c));
        tag.put("pending", pl);
        ListTag bl = new ListTag();
        beds.forEach((who, at) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("who", who);
            t.putLong("bed", at);
            bl.add(t);
        });
        tag.put("beds", bl);
        tag.put("rumours",rumours.copy());
        ListTag cl = new ListTag();
        for (UUID c : courts) cl.add(net.minecraft.nbt.NbtUtils.createUUID(c));
        tag.put("courts", cl);
        return tag;
    }

    private static CompoundTag saved(Carrying c) {
        Law.Pending p = c.pending();
        CompoundTag t = new CompoundTag();
        t.putUUID("id", p.id());
        t.putUUID("report", c.report());
        t.putUUID("town", p.town());
        t.putUUID("witness", p.witness());
        t.putUUID("offender", p.offender());
        t.putString("kind", p.crime().kind().name());
        t.putUUID("by", p.crime().offender());
        p.crime().victim().ifPresent(v -> t.putUUID("victim", v));
        t.putLong("value", p.crime().valueCopper());
        t.putDouble("noticed", p.noticed());
        t.putLong("due", p.dueGameTime());
        return t;
    }

    private static LawData load(CompoundTag tag, HolderLookup.Provider registries) {
        LawData d = new LawData();
        d.rumours.merge(tag.getCompound("rumours"));
        ListTag h = tag.getList("heat", Tag.TAG_COMPOUND);
        for (int i = 0; i < h.size(); i++) {
            CompoundTag t = h.getCompound(i);
            d.heat.computeIfAbsent(t.getUUID("town"), k -> new HashMap<>())
                    .put(t.getUUID("player"), new Record(t.getInt("heat"), t.getLong("day")));
        }
        ListTag ch = tag.getList("tempers", Tag.TAG_COMPOUND);
        for (int i = 0; i < ch.size(); i++) {
            CompoundTag t = ch.getCompound(i);
            temperNamed(t.getString("temper")).ifPresent(temper -> d.tempers.put(t.getUUID("town"), temper));
        }
        ListTag pl = tag.getList("pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) readCarrying(pl.getCompound(i)).ifPresent(d.carrying::add);
        ListTag bl = tag.getList("beds", Tag.TAG_COMPOUND);
        for (int i = 0; i < bl.size(); i++) d.beds.put(bl.getCompound(i).getUUID("who"), bl.getCompound(i).getLong("bed"));
        ListTag cl = tag.getList("courts", Tag.TAG_INT_ARRAY);
        for (Tag c : cl) d.courts.add(net.minecraft.nbt.NbtUtils.loadUUID(c));
        return d;
    }

    private static Optional<Carrying> readCarrying(CompoundTag t) {
        CrimeKind kind;
        try {
            kind = CrimeKind.valueOf(t.getString("kind"));
        } catch (IllegalArgumentException gone) {
            return Optional.empty();
        }
        Crime crime = Crime.of(kind, t.getUUID("by"), t.hasUUID("victim") ? t.getUUID("victim") : null, t.getLong("value"));
        Law.Pending p = new Law.Pending(t.getUUID("id"), t.getUUID("town"), t.getUUID("witness"), t.getUUID("offender"),
                crime, t.getDouble("noticed"), t.getLong("due"));
        return Optional.of(new Carrying(p, t.getUUID("report")));
    }

    private static Optional<Charter.Temper> temperNamed(String name) {
        try {
            return Optional.of(Charter.Temper.valueOf(name));
        } catch (IllegalArgumentException gone) {
            return Optional.empty();
        }
    }
}
