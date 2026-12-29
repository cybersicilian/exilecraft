package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_legends.emporium.DoorRules.Door;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The Emporium's memory, saved with the overworld: every door it has opened behind, the last one and its day, the
 * visit open now (if any), where each shopper goes back to, who is banned until when, where the lawn flamingos stand,
 * and which towns had a disco ball going on which day.
 */
public final class EmporiumData extends SavedData {
    private static final String NAME = "exile_legends_emporium";

    /** Where a shopper goes back to: in front of the door they came through, facing away from it. */
    public record Return(String dimension, double x, double y, double z, float yaw) {}

    /** The visit open now: its door, who brought it, the game time it opened, and the stock's seed and act. */
    public static final class Visit {
        public final Door door;
        public final UUID opener;
        public final long openedAt;
        public final long seed;
        public final int act;
        public boolean entered;

        Visit(Door door, UUID opener, long openedAt, long seed, int act) {
            this.door = door;
            this.opener = opener;
            this.openedAt = openedAt;
            this.seed = seed;
            this.act = act;
        }
    }

    final SpecimenShelf specimens = new SpecimenShelf();
    final Set<Door> used = new LinkedHashSet<>();
    Door last;
    long lastDay;
    Visit visit;
    boolean built;
    boolean furnished;
    final Map<UUID,java.util.BitSet> pages = new HashMap<>();

    java.util.BitSet bookmark(UUID id) {
        return (java.util.BitSet) pages.getOrDefault(id,new java.util.BitSet()).clone();
    }

    final Set<UUID> signatories = new LinkedHashSet<>();
    final Map<UUID, Return> returns = new HashMap<>();
    final Map<UUID, Long> bans = new HashMap<>();
    final Set<Door> flamingos = new LinkedHashSet<>();
    final Map<UUID, Long> parties = new HashMap<>();

    public static EmporiumData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(EmporiumData::new, EmporiumData::load, null), NAME);
    }

    public boolean open() { return visit != null; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag usedTag = new ListTag();
        used.forEach(d -> usedTag.add(door(d)));
        tag.put("used", usedTag);
        if (last != null) tag.put("last", door(last));
        tag.putLong("last_day", lastDay);
        tag.putBoolean("built", built);
        tag.putBoolean("furnished", furnished);
        ListTag signed = new ListTag();
        signatories.forEach(id -> signed.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
        tag.put("waivers", signed);
        ListTag bookmarks = new ListTag();
        pages.forEach((id,read) -> {
            CompoundTag mark = new CompoundTag();
            mark.putUUID("reader",id);
            mark.putLongArray("pages",read.toLongArray());
            bookmarks.add(mark);
        });
        tag.put("bookmarks",bookmarks);
        tag.put("specimens",specimens.save());
        if (visit != null) {
            CompoundTag v = door(visit.door);
            v.putUUID("opener", visit.opener);
            v.putLong("opened_at", visit.openedAt);
            v.putLong("seed", visit.seed);
            v.putInt("act", visit.act);
            v.putBoolean("entered", visit.entered);
            tag.put("visit", v);
        }
        ListTag ret = new ListTag();
        returns.forEach((id, r) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putString("dim", r.dimension());
            t.putDouble("x", r.x());
            t.putDouble("y", r.y());
            t.putDouble("z", r.z());
            t.putFloat("yaw", r.yaw());
            ret.add(t);
        });
        tag.put("returns", ret);
        tag.put("bans", days(bans));
        tag.put("parties", days(parties));
        ListTag fl = new ListTag();
        flamingos.forEach(d -> fl.add(door(d)));
        tag.put("flamingos", fl);
        return tag;
    }

    static EmporiumData load(CompoundTag tag, HolderLookup.Provider registries) {
        EmporiumData d = new EmporiumData();
        tag.getList("used", Tag.TAG_COMPOUND).forEach(t -> d.used.add(door((CompoundTag) t)));
        if (tag.contains("last")) d.last = door(tag.getCompound("last"));
        d.specimens.load(tag.getList("specimens",Tag.TAG_COMPOUND));
        d.lastDay = tag.getLong("last_day");
        d.built = tag.getBoolean("built");
        d.furnished = tag.getBoolean("furnished");
        for (Tag signed : tag.getList("waivers", Tag.TAG_INT_ARRAY))
            d.signatories.add(net.minecraft.nbt.NbtUtils.loadUUID(signed));
        for (Tag entry : tag.getList("bookmarks", Tag.TAG_COMPOUND)) {
            CompoundTag mark = (CompoundTag) entry;
            if (mark.hasUUID("reader")) d.pages.put(mark.getUUID("reader"),java.util.BitSet.valueOf(mark.getLongArray("pages")));
        }
        if (tag.contains("visit")) {
            CompoundTag v = tag.getCompound("visit");
            d.visit = new Visit(door(v), v.getUUID("opener"), v.getLong("opened_at"), v.getLong("seed"), v.getInt("act"));
            d.visit.entered = v.getBoolean("entered");
        }
        tag.getList("returns", Tag.TAG_COMPOUND).forEach(t -> {
            CompoundTag c = (CompoundTag) t;
            d.returns.put(c.getUUID("id"), new Return(c.getString("dim"), c.getDouble("x"), c.getDouble("y"),
                    c.getDouble("z"), c.getFloat("yaw")));
        });
        readDays(tag.getList("bans", Tag.TAG_COMPOUND), d.bans);
        readDays(tag.getList("parties", Tag.TAG_COMPOUND), d.parties);
        tag.getList("flamingos", Tag.TAG_COMPOUND).forEach(t -> d.flamingos.add(door((CompoundTag) t)));
        return d;
    }

    private static CompoundTag door(Door d) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", d.dimension());
        t.putInt("x", d.x());
        t.putInt("y", d.y());
        t.putInt("z", d.z());
        return t;
    }

    private static Door door(CompoundTag t) {
        return new Door(t.getString("dim"), t.getInt("x"), t.getInt("y"), t.getInt("z"));
    }

    private static ListTag days(Map<UUID, Long> map) {
        ListTag list = new ListTag();
        map.forEach((id, day) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", id);
            t.putLong("day", day);
            list.add(t);
        });
        return list;
    }

    private static void readDays(ListTag list, Map<UUID, Long> into) {
        list.forEach(t -> into.put(((CompoundTag) t).getUUID("id"), ((CompoundTag) t).getLong("day")));
    }
}
