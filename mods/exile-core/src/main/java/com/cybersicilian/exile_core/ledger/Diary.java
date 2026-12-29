package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talker;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

/** Personal recollections, separate from the short, rotating HUD notes. No entity or chunk lookups on read. */
public final class Diary extends SavedData {
    public enum Kind { PERSON, SAID, ACTIVE, READY, DONE, FOLLOW_UP }

    /** Person: name, public description, meeting place. Speech: chosen reply, heard answer.
     * Work: title, objective or receipt, giver, destination or terms. Null person means no known individual. */
    public record Line(Kind kind, UUID person, long day, Component title, Component body, Component by, Component extra,
                       CompoundTag portrait) {
        public Line(Kind kind, UUID person, long day, Component title, Component body, Component by, Component extra) {
            this(kind, person, day, title, body, by, extra, null);
        }

        public CompoundTag save() {
            CompoundTag row = new LedgerNotes.Note(kind.name(), day, List.of(title, body, by, extra)).save();
            if (person != null) row.putUUID("who", person);
            if (kind == Kind.PERSON && portrait != null) row.put("face", portrait);
            return row;
        }

        public static Line read(CompoundTag row) {
            var n = LedgerNotes.Note.load(row);
            var a = n.args();
            if (a.size() != 4) return null;
            try {
                return new Line(Kind.valueOf(n.key()), row.hasUUID("who") ? row.getUUID("who") : null,
                        n.day(), a.get(0), a.get(1), a.get(2), a.get(3),
                        row.contains("face", Tag.TAG_COMPOUND) ? row.getCompound("face") : null);
            } catch (IllegalArgumentException unknown) {
                return null;
            }
        }
    }

    private record Key(UUID person, Kind kind, Component title, Component body, long day) {}
    private final Map<UUID, LinkedHashMap<Key, CompoundTag>> books = new HashMap<>();

    static Diary get(ServerPlayer p) {
        return p.server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Diary::new, Diary::load, null), "exile_core_diary");
    }

    /** Repeated visits update the last sighting. Re-reading a conversation moves it up without copying it. */
    void remember(UUID reader, Line line, CompoundTag row) {
        boolean profile = line.kind == Kind.PERSON;
        Key key = new Key(line.person, line.kind, profile ? null : line.title, profile ? null : line.body,
                line.kind == Kind.DONE ? line.day : 0);
        var book = books.computeIfAbsent(reader, ignored -> new LinkedHashMap<>());
        book.putLast(key, row);
    }

    List<CompoundTag> rows(UUID reader) {
        var book = books.get(reader);
        return book == null ? List.of() : List.copyOf(book.reversed().values());
    }

    /** A provider can attach a reminder to an existing acquaintance without scanning every resident. */
    public static List<UUID> people(ServerPlayer p) {
        var book = get(p).books.get(Characters.id(p));
        return book == null ? List.of() : book.keySet().stream().filter(k -> k.kind == Kind.PERSON).map(Key::person).toList();
    }

    public static void heard(ServerPlayer p, Entity speaker, Component question, Component answer) {
        if (speaker instanceof Player || p.isSpectator()) return;
        var pos = speaker.blockPosition();
        Component where = Component.translatable("exile_core.ledger.diary.at",
                speaker.level().dimension().location().getPath().replace('_', ' '), pos.getX(), pos.getY(), pos.getZ());
        long day = WorldCalendar.today(p.server);
        Component description = speaker instanceof Talker t ? t.diaryDescription(p) : Component.empty();
        Diary book = get(p);
        UUID reader = Characters.id(p);
        book.write(reader, new Line(Kind.PERSON, speaker.getUUID(), day, speaker.getName().copy(), description, where, Component.empty(),
                speaker instanceof Talker t ? t.diaryPortrait() : null));
        book.write(reader, new Line(Kind.SAID, speaker.getUUID(), day, question.copy(), answer.copy(), Component.empty(), Component.empty()));
    }

    private void write(UUID reader, Line line) {
        remember(reader, line, line.save());
        setDirty();
    }

    /** Only call after the exchange commits. Never infer completion from a vanished or expired ask. */
    public static void delivered(ServerPlayer p, Ask ask, Component giver, Component what, long pay) {
        get(p).write(Characters.id(p), new Line(Kind.DONE, ask.giver(), WorldCalendar.today(p.server),
                what, Component.translatable("exile_core.ledger.diary.paid", ask.amount(), pay), giver, Component.empty()));
    }

    /** Providers can supply a specific objective instead of an icon, and add their own saved receipts. */
    public interface Source {
        void collect(ServerPlayer player, Map<Ask, Line> tasks, List<Line> finished);
    }
    private static final List<Source> sources = new java.util.concurrent.CopyOnWriteArrayList<>();
    public static void source(Source source) { sources.add(source); }

    static List<Line> tasks(ServerPlayer p) {
        long today = WorldCalendar.today(p.server);
        Map<Ask, Line> open = new LinkedHashMap<>();
        List<Line> done = new java.util.ArrayList<>();
        for (var held : Asks.held(p)) open.put(held.ask(), task(held, today));
        for (Source source : sources) source.collect(p, open, done);
        done.addAll(0, open.values());
        return done;
    }

    /** Fallback for tracker providers. Keep the tracker's public text, never an internal want or quest id. */
    public static Line task(Asks.Held held, long today) {
        Ask a = held.ask();
        Component kind = Component.translatable("exile_core.ledger.diary." + a.kind().name().toLowerCase(Locale.ROOT));
        Component title = held.icon().isEmpty() ? kind : kind.copy().append(" · ").append(held.icon().getHoverName());
        var body = Component.translatable("exile_core.ledger.diary.progress", a.done(), a.amount());
        if (a.due() != Long.MAX_VALUE) body.append(" · ").append(a.due() == today
                ? Component.translatable("exile_core.ledger.diary.today_due")
                : Component.translatable("exile_core.ledger.diary.days", Math.max(0, a.due() - today + 1)));
        return new Line(held.ready() ? Kind.READY : Kind.ACTIVE, a.giver(), today, title, body, held.giver(), held.where());
    }

    static Diary load(CompoundTag tag, HolderLookup.Provider lookup) {
        Diary book = new Diary();
        for (String id : tag.getAllKeys()) {
            UUID reader;
            try { reader = UUID.fromString(id); } catch (IllegalArgumentException invalid) { continue; }
            for (Tag raw : tag.getList(id, Tag.TAG_COMPOUND)) {
                CompoundTag row = (CompoundTag) raw;
                Line line = Line.read(row);
                if (line != null) book.remember(reader, line, row);
            }
        }
        return book;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        books.forEach((reader, book) -> {
            ListTag rows = new ListTag();
            book.values().forEach(rows::add);
            tag.put(reader.toString(), rows);
        });
        return tag;
    }
}
