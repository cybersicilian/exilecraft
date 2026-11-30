package com.cybersicilian.exile_core.ledger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Lines other systems write into a player's Ledger Notes (#694), as translation keys, beside the first-steps hints. A
 * town writes one when a station worker quits unpaid, so an employer who was away still finds out. Kept per player on
 * the overworld, so a note reaches someone offline; the newest {@link #KEEP} are kept.
 */
public final class LedgerNotes extends SavedData {
    static final String NAME = "exile_core_ledger_notes";
    /** Notes kept per player; older ones fall off. */
    public static final int KEEP = 32;

    private final Map<UUID, List<String>> notes = new HashMap<>();

    public static LedgerNotes get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LedgerNotes::new, LedgerNotes::load, null), NAME);
    }

    /** Writes {@code key} (a translation key) into {@code player}'s Notes, newest last. */
    public static void add(MinecraftServer server, UUID player, String key) {
        LedgerNotes n = get(server);
        List<String> list = n.notes.computeIfAbsent(player, u -> new ArrayList<>());
        list.add(key);
        while (list.size() > KEEP) list.remove(0);
        n.setDirty();
    }

    /** {@code player}'s written notes, newest first. */
    public static List<String> of(MinecraftServer server, UUID player) {
        List<String> out = new ArrayList<>(get(server).notes.getOrDefault(player, List.of()));
        java.util.Collections.reverse(out);
        return out;
    }

    static LedgerNotes load(CompoundTag tag, HolderLookup.Provider provider) {
        LedgerNotes n = new LedgerNotes();
        for (String id : tag.getAllKeys()) {
            ListTag list = tag.getList(id, Tag.TAG_STRING);
            List<String> keys = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) keys.add(list.getString(i));
            try {
                n.notes.put(UUID.fromString(id), keys);
            } catch (IllegalArgumentException ignored) {
                // not a player id: skip it
            }
        }
        return n;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        notes.forEach((id, keys) -> {
            ListTag list = new ListTag();
            for (String k : keys) list.add(StringTag.valueOf(k));
            tag.put(id.toString(), list);
        });
        return tag;
    }
}
