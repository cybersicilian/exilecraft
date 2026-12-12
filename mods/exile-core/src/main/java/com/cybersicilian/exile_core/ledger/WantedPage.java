package com.cybersicilian.exile_core.ledger;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Wanted page (#3376): named Hollowed or bandit nemesis killers that took a character's item and hunt
 * them across the world. Synced under {@value #KEY}; Exile Legends installs {@link Service} at mod load so Exile Core
 * stays decoupled. Clients keep the last received snapshot in {@link #latest}.
 */
public record WantedPage(List<Entry> entries) {
    public static final String KEY = "wanted";
    public static final WantedPage EMPTY = new WantedPage(List.of());
    /** Client: the snapshot from the last Ledger packet received. */
    public static WantedPage latest = EMPTY;

    public WantedPage {
        entries = List.copyOf(entries);
    }

    /**
     * One wanted nemesis killer.
     *
     * @param name        drawn Peoples name (e.g. {@code "Vrakgath"})
     * @param rank        nemesis rank title (e.g. {@code "Tracker"}, {@code "Warchief"})
     * @param species     entity type id of the killer (e.g. {@code "minecraft:pillager"})
     * @param takenItem   plain display name of the item taken from the character
     * @param targetName  name of the character it hunts
     * @param killedDay   Chronicle day when the killing blow landed
     * @param defeated    true once the nemesis has been slain
     */
    public record Entry(String name, String rank, String species, String takenItem, String targetName,
                        long killedDay, boolean defeated) {}

    @FunctionalInterface
    public interface Service {
        List<Entry> entries(ServerPlayer player);
    }

    private static volatile Service service = p -> List.of();

    public static void install(Service s) {
        service = s == null ? p -> List.of() : s;
    }

    public static WantedPage forPlayer(ServerPlayer p) {
        return new WantedPage(service.entries(p));
    }

    public boolean any() {
        return !entries.isEmpty();
    }

    public static CompoundTag write(ServerPlayer p) {
        return forPlayer(p).tag();
    }

    public CompoundTag tag() {
        CompoundTag t = new CompoundTag();
        ListTag list = new ListTag();
        for (Entry e : entries) {
            CompoundTag c = new CompoundTag();
            c.putString("name", e.name());
            c.putString("rank", e.rank());
            c.putString("species", e.species());
            c.putString("takenItem", e.takenItem());
            c.putString("targetName", e.targetName());
            c.putLong("killedDay", e.killedDay());
            c.putBoolean("defeated", e.defeated());
            list.add(c);
        }
        t.put("entries", list);
        return t;
    }

    public static WantedPage read(CompoundTag t) {
        if (t == null || t.isEmpty()) return EMPTY;
        List<Entry> out = new ArrayList<>();
        ListTag list = t.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            out.add(new Entry(
                    c.getString("name"),
                    c.getString("rank"),
                    c.getString("species"),
                    c.getString("takenItem"),
                    c.getString("targetName"),
                    c.getLong("killedDay"),
                    c.getBoolean("defeated")));
        }
        return new WantedPage(out);
    }
}
