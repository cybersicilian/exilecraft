package com.cybersicilian.exile_legends.tale;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/** {@link Tale}s as saved with the townsfolk ({@code FolkData}). */
public final class TaleCodec {
    private TaleCodec() {}

    public static ListTag save(Iterable<Tale> tales) {
        ListTag out = new ListTag();
        for (Tale x : tales) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", x.id);
            t.putUUID("town", x.town);
            t.putString("kind", x.kind.id());
            t.putUUID("a", x.a);
            t.putString("aName", x.aName);
            t.putUUID("b", x.b);
            t.putString("bName", x.bName);
            t.putString("cause", x.cause);
            t.putString("detail", x.detail);
            put(t, "about", x.about);
            t.putLong("since", x.since);
            t.putInt("heat", x.heat);
            t.putLong("owed", x.owed);
            put(t, "broker", x.broker);
            put(t, "agreed", x.agreed);
            t.putString("gift", x.gift);
            t.putLong("helped", x.helped);
            ListTag takers = new ListTag();
            for (UUID id : x.takers) takers.add(NbtUtils.createUUID(id));
            t.put("takers", takers);
            t.putString("ended", x.ended);
            t.putLong("endedOn", x.endedOn);
            ListTag beats = new ListTag();
            for (Tale.Beat b : x.beats) {
                CompoundTag bt = new CompoundTag();
                bt.putLong("day", b.day());
                bt.putString("what", b.what());
                beats.add(bt);
            }
            t.put("beats", beats);
            out.add(t);
        }
        return out;
    }

    /** One saved tale, or empty when its kind is no longer one. */
    public static Optional<Tale> load(CompoundTag t) {
        Tale.Kind kind = Tale.Kind.byId(t.getString("kind"));
        if (kind == null) return Optional.empty();
        Tale x = new Tale(t.getUUID("id"), t.getUUID("town"), kind, t.getUUID("a"), t.getString("aName"), t.getUUID("b"),
                t.getString("bName"), t.getString("cause"), t.getString("detail"), get(t, "about"), t.getLong("since"));
        x.heat = t.getInt("heat");
        x.owed = t.getLong("owed");
        x.broker = get(t, "broker");
        x.agreed = get(t, "agreed");
        x.gift = t.getString("gift");
        x.helped = t.contains("helped") ? t.getLong("helped") : -1;
        for (Tag id : t.getList("takers", Tag.TAG_INT_ARRAY)) x.takers.add(NbtUtils.loadUUID(id));
        x.ended = t.getString("ended");
        x.endedOn = t.getLong("endedOn");
        for (Tag raw : t.getList("beats", Tag.TAG_COMPOUND)) {
            CompoundTag bt = (CompoundTag) raw;
            x.beats.add(new Tale.Beat(bt.getLong("day"), bt.getString("what")));
        }
        return Optional.of(x);
    }

    private static void put(CompoundTag t, String key, UUID id) {
        if (id != null) t.putUUID(key, id);
    }

    private static UUID get(CompoundTag t, String key) {
        return t.hasUUID(key) ? t.getUUID(key) : null;
    }
}
