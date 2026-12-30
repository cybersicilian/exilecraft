package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMods;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Who wrote each program on each CC: Tweaked computer (Programming, #1000). CC keeps no author, so a file written
 * while a player has that computer's terminal open is their character's ({@link CcPrograms}); a move or copy carries
 * the author. When a program of theirs is opened to run, its author trains if awake (a sleeper earns nothing), once
 * per program per day. Lua's {@code loadfile} and the editor open a file the same way, so a day's first edit-open
 * counts too. Holds no CC types; tested without it.
 */
public final class ProgramAuthors extends SavedData {
    static final String NAME = "exile_core_program_authors";
    /** Files remembered per computer; the oldest goes first. */
    static final int MAX_FILES = 256;

    /** {@code author} is a character id ({@link Characters#id}); data from before characters holds the account's. */
    record Entry(UUID author, long paidDay, LineNotes notes) {}

    // Runtime attribution only. A new server session needs a new run of an authored program.
    private final Map<Integer, UUID> lastRun = new HashMap<>();

    public static double fuelBonus(MinecraftServer server, int computer) {
        UUID writer = get(server).lastRun.get(computer);
        return writer == null ? 0 : ExileSkills.bonus(Characters.awake(server, writer), "programming.fuel_item_turtles");
    }

    private final Map<Integer, LinkedHashMap<String, Entry>> computers = new HashMap<>();

    static ProgramAuthors get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(ProgramAuthors::new, ProgramAuthors::load, null), NAME);
    }

    /** A Lua program: a {@code .lua} file, or a file with no extension (how {@code edit} names them). */
    public static boolean isProgram(String path) {
        String name = norm(path);
        name = name.substring(name.lastIndexOf('/') + 1);
        return !name.isEmpty() && (name.endsWith(".lua") || name.indexOf('.') < 0);
    }

    /** CC's paths without leading, trailing or doubled slashes ({@code /a//b/} and {@code a/b} are one file). */
    static String norm(String path) {
        return path.replace('\\', '/').replaceAll("/+", "/").replaceAll("^/|/$", "");
    }

    public static void written(MinecraftServer server, int computer, String path, UUID author) {
        ProgramAuthors data = get(server);
        LinkedHashMap<String, Entry> files = data.computers.computeIfAbsent(computer, k -> new LinkedHashMap<>());
        Entry previous = files.remove(norm(path));
        Entry current = previous != null && author.equals(previous.author())
                ? new Entry(author, previous.paidDay(), previous.notes().copy())
                : new Entry(author, Long.MIN_VALUE, new LineNotes());
        files.put(norm(path), current);
        while (files.size() > MAX_FILES) files.remove(files.keySet().iterator().next());
        data.setDirty();
    }

    /** {@code fs.move} or {@code fs.copy}: the file at {@code to} keeps the author of {@code from}. */
    public static void carried(MinecraftServer server, int computer, String from, String to, boolean move) {
        ProgramAuthors data = get(server);
        Map<String, Entry> files = data.computers.get(computer);
        if (files == null) return;
        String source = norm(from), dest = norm(to);
        if (source.equals(dest)) return;
        Map<String, Entry> carried = new LinkedHashMap<>();
        files.forEach((key, e) -> {
            if (key.equals(source) || key.startsWith(source + "/"))
                carried.put(dest + key.substring(source.length()), new Entry(e.author(), e.paidDay(), e.notes().copy()));
        });
        if (move) data.deleted(computer, source);
        data.deleted(computer, dest);
        for (var entry : carried.entrySet()) {
            files.put(entry.getKey(), entry.getValue());
            if (files.size() > MAX_FILES) files.remove(files.keySet().iterator().next());
        }
        if (!carried.isEmpty()) data.setDirty();
    }

    /** A program opened to run: its author, if awake, trains, once per program per Minecraft day. */
    public static void ran(MinecraftServer server, int computer, String path) {
        if (!isProgram(path)) return;
        ProgramAuthors data = get(server);
        Map<String, Entry> files = data.computers.get(computer);
        Entry e = files == null ? null : files.get(norm(path));
        long day = server.overworld().getDayTime() / 24000L;
        if (e == null) { data.lastRun.remove(computer); return; }
        e.notes().seen();
        data.lastRun.put(computer, e.author());
        if (e.paidDay() == day) return;
        var author = Characters.awake(server, e.author());
        if (author == null) return;
        files.put(norm(path), new Entry(e.author(), day, e.notes()));
        data.setDirty();
        NicheActs.credit(author, NicheMods.PROGRAM, ResourceLocation.fromNamespaceAndPath("computercraft", "program"), 0);
    }

    @Nullable
    static UUID author(MinecraftServer server, int computer, String path) {
        Map<String, Entry> files = get(server).computers.get(computer);
        Entry e = files == null ? null : files.get(norm(path));
        return e == null ? null : e.author();
    }

    @Nullable
    Entry file(int computer, String path) {
        var files = computers.get(computer);
        return files == null ? null : files.get(norm(path));
    }

    void deleted(int computer, String path) {
        var files = computers.get(computer);
        if (files == null) return;
        String key = norm(path);
        if (files.keySet().removeIf(p -> p.equals(key) || p.startsWith(key + "/"))) setDirty();
    }

    private static ProgramAuthors load(CompoundTag tag, HolderLookup.Provider registries) {
        ProgramAuthors data = new ProgramAuthors();
        for (String id : tag.getAllKeys()) {
            CompoundTag files = tag.getCompound(id);
            LinkedHashMap<String, Entry> map = new LinkedHashMap<>();
            for (String path : files.getAllKeys()) {
                CompoundTag f = files.getCompound(path);
                if (f.hasUUID("author")) map.put(path, new Entry(f.getUUID("author"), f.getLong("paid"), LineNotes.load(f)));
            }
            try {
                data.computers.put(Integer.parseInt(id), map);
            } catch (NumberFormatException ignored) {
                // not a computer id; dropped
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        computers.forEach((id, files) -> {
            CompoundTag t = new CompoundTag();
            files.forEach((path, e) -> {
                CompoundTag f = new CompoundTag();
                f.putUUID("author", e.author());
                f.putLong("paid", e.paidDay());
                e.notes().save(f);
                t.put(path, f);
            });
            tag.put(Integer.toString(id), t);
        });
        return tag;
    }
}
