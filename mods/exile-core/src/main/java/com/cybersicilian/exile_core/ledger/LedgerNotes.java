package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Lines other systems write into a player's Diary (#694), as translation keys with the calendar day, beside the first-steps hints. A
 * town writes one when a station worker quits unpaid, so an employer who was away still finds out. Kept per player on
 * the overworld, so a note reaches someone offline; the newest {@link #KEEP} are kept.
 */
public final class LedgerNotes extends SavedData {
    static final String NAME = "exile_core_ledger_notes";
    /** Notes kept per player; older ones fall off. */
    public static final int KEEP = 32;

    /** The day of what was written before days were kept. */
    public static final long UNDATED = Long.MIN_VALUE;

    /** A line of the Diary: its translation key and the calendar day it was written, or {@link #UNDATED}. */
    public record Note(String key, long day) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("key", key);
            if (day != UNDATED) t.putLong("day", day);
            return t;
        }

        static Note load(CompoundTag t) { return new Note(t.getString("key"), t.contains("day") ? t.getLong("day") : UNDATED); }
    }

    private final Map<UUID, List<Note>> notes = new HashMap<>();

    public static LedgerNotes get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LedgerNotes::new, LedgerNotes::load, null), NAME);
    }

    /** Writes {@code key} (a translation key) into {@code player}'s Diary today, newest last. */
    public static void add(MinecraftServer server, UUID player, String key) {
        LedgerNotes n = get(server);
        List<Note> list = n.notes.computeIfAbsent(player, u -> new ArrayList<>());
        list.add(new Note(key, WorldCalendar.today(server)));
        while (list.size() > KEEP) list.remove(0);
        n.setDirty();
    }

    /** {@code player}'s written notes, newest first. */
    public static List<Note> of(MinecraftServer server, UUID player) {
        List<Note> out = new ArrayList<>(get(server).notes.getOrDefault(player, List.of()));
        java.util.Collections.reverse(out);
        return out;
    }

    static LedgerNotes load(CompoundTag tag, HolderLookup.Provider provider) {
        LedgerNotes n = new LedgerNotes();
        for (String id : tag.getAllKeys()) {
            if (!(tag.get(id) instanceof ListTag list)) continue;
            List<Note> lines = new ArrayList<>();
            for (Tag t : list) lines.add(t instanceof CompoundTag c ? Note.load(c) : new Note(t.getAsString(), UNDATED));   // once a bare key
            try {
                n.notes.put(UUID.fromString(id), lines);
            } catch (IllegalArgumentException ignored) {
                // not a player id: skip it
            }
        }
        return n;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        notes.forEach((id, lines) -> {
            ListTag list = new ListTag();
            for (Note l : lines) list.add(l.save());
            tag.put(id.toString(), list);
        });
        return tag;
    }
}
