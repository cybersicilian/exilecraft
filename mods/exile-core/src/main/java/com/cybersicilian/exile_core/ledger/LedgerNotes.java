package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Lines other systems write into a player's Diary (#694), as translation keys with the calendar day, beside the first-steps hints. A
 * town writes one when a station worker quits unpaid, so an employer who was away still finds out. Kept per player on
 * the overworld, so a note reaches someone offline; the newest {@link #KEEP} are kept.
 *
 * <p>Other mods may also register a live {@link #source}: lines worked out afresh each time the book opens, never stored,
 * such as what a town is waiting on before it serves you (#26). The Ledger is the pack's only objective surface, so an
 * outstanding objective is a live line, gone the moment it is met.
 */
public final class LedgerNotes extends SavedData {
    static final String NAME = "exile_core_ledger_notes";
    /** Notes kept per player; older ones fall off. */
    public static final int KEEP = 32;

    /** The day of what was written before days were kept. */
    public static final long UNDATED = Long.MIN_VALUE;

    /**
     * A line of the Diary: its translation key, the calendar day it was written (or {@link #UNDATED}), and the
     * arguments its translation takes (plain components: text and translation keys, nothing that needs registries).
     */
    public record Note(String key, long day, List<Component> args) {
        public Note {
            args = List.copyOf(args);
        }

        public Note(String key, long day) { this(key, day, List.of()); }

        /** The line as it reads: its key translated with its arguments. */
        public Component text() { return Component.translatable(key, args.toArray()); }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("key", key);
            if (day != UNDATED) t.putLong("day", day);
            if (!args.isEmpty()) {
                ListTag list = new ListTag();
                for (Component a : args) {   // wrapped: plain text encodes as a string, the rest as compounds, and a list holds one type
                    CompoundTag c = new CompoundTag();
                    ComponentSerialization.CODEC.encodeStart(NbtOps.INSTANCE, a).result().ifPresent(v -> c.put("c", v));
                    list.add(c);
                }
                t.put("args", list);
            }
            return t;
        }

        public static Note load(CompoundTag t) {
            List<Component> args = new ArrayList<>();
            for (Tag a : t.getList("args", Tag.TAG_COMPOUND)) {
                Tag v = ((CompoundTag) a).get("c");
                args.add(v == null ? Component.empty() : ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, v).result().orElse(Component.empty()));
            }
            return new Note(t.getString("key"), t.contains("day") ? t.getLong("day") : UNDATED, args);
        }
    }

    private static final List<Function<ServerPlayer, List<Note>>> SOURCES = new java.util.concurrent.CopyOnWriteArrayList<>();

    private final Map<UUID, List<Note>> notes = new HashMap<>();

    /** Registers lines worked out for a player each time their Ledger opens (an outstanding objective); never stored. */
    public static void source(Function<ServerPlayer, List<Note>> source) { SOURCES.add(source); }

    /** Every registered source's lines for {@code player}, in registration order. */
    public static List<Note> live(ServerPlayer player) {
        List<Note> out = new ArrayList<>();
        for (Function<ServerPlayer, List<Note>> s : SOURCES) out.addAll(s.apply(player));
        return out;
    }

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

    /**
     * Writes {@code key} with the arguments its translation takes into {@code player}'s Diary today (the Journal's
     * lines of an undertaking, #1660): plain components only, as a {@link Note} keeps them.
     */
    public static void add(MinecraftServer server, UUID player, String key, List<Component> args) {
        LedgerNotes n = get(server);
        List<Note> list = n.notes.computeIfAbsent(player, u -> new ArrayList<>());
        list.add(new Note(key, WorldCalendar.today(server), args));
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
