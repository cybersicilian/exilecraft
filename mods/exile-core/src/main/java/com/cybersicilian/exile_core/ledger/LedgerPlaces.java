package com.cybersicilian.exile_core.ledger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Places (#348): the landmarks the player has walked into. Exile Wilderness writes them on the player
 * ({@code LandmarkDiscovery.record}: persistent data {@value #KEY}, key -> {name, kind, x, y, z, day}); Wilderness
 * does not depend on Exile Core, so the Ledger reads that record by its key, coupled by data alone. Any mod that
 * writes the same shape under the key shows up here too.
 */
public final class LedgerPlaces {
    /** Exile Wilderness' record of discovered places. */
    public static final String KEY = "exile_wilderness:landmarks";
    /** How many places the Ledger has already noted, so each new one is noted once. */
    static final String KNOWN = "exile_core:places_known";

    /** One discovered place as the page draws it. kind: a landmark kind ({@code observatory}) or a structure id. */
    public record Place(String name, String kind, int x, int y, int z, long day) {}

    private LedgerPlaces() {}

    /** Newest first; places found the same day by name. */
    static List<Place> of(ServerPlayer player) {
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        List<Place> out = new ArrayList<>(all.size());
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            out.add(new Place(e.getString("name"), e.getString("kind"), e.getInt("x"), e.getInt("y"), e.getInt("z"), e.getLong("day")));
        }
        out.sort(Comparator.comparingLong(Place::day).reversed().thenComparing(Place::name));
        return out;
    }

    static ListTag write(ServerPlayer player) {
        ListTag list = new ListTag();
        for (Place p : of(player)) {
            CompoundTag e = new CompoundTag();
            e.putString("name", p.name());
            e.putString("kind", p.kind());
            e.putIntArray("at", new int[] {p.x(), p.y(), p.z()});
            e.putLong("day", p.day());
            list.add(e);
        }
        return list;
    }

    static List<Place> read(ListTag list) {
        List<Place> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            int[] at = e.getIntArray("at");
            if (at.length < 3) at = new int[3];
            out.add(new Place(e.getString("name"), e.getString("kind"), at[0], at[1], at[2], e.getLong("day")));
        }
        return out;
    }

    /**
     * Notes each newly discovered place in the Ledger, the way a new hint is noted. The first look only remembers
     * the count, so places found before this existed don't all arrive as news.
     */
    static boolean watch(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        int now = data.getCompound(KEY).size();
        boolean first = !data.contains(KNOWN, Tag.TAG_INT);
        int known = data.getInt(KNOWN);
        if (now == known && !first) return false;
        data.putInt(KNOWN, now);
        if (first || now < known) return false;
        Ledger.placed(player);
        return true;
    }
}
