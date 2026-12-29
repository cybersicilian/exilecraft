package com.cybersicilian.exile_core.ledger;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ledger.Diary.Kind;
import com.cybersicilian.exile_core.ledger.Diary.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class DiaryTest {
    @org.junit.jupiter.api.BeforeAll static void components() {
        // The chat codec includes hover items. A plain JUnit JVM has no mod list or registries yet.
        if (net.neoforged.fml.loading.LoadingModList.get() == null)
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static Line line(Kind kind, UUID speaker, long day, String title, String heard) {
        return new Line(kind, speaker, day, Component.literal(title), Component.literal(heard),
                Component.empty(), Component.empty());
    }

    private static void write(Diary diary, UUID reader, Line line) {
        diary.remember(reader, line, line.save());
    }

    @Test void sameNameSeparatePeopleAndCharacters() {
        var diary = new Diary();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID(), a = UUID.randomUUID(), b = UUID.randomUUID();
        write(diary, first, line(Kind.PERSON, a, 1, "Fern", "Fisher"));
        write(diary, first, line(Kind.PERSON, b, 1, "Fern", "Mason"));
        write(diary, first, line(Kind.SAID, a, 1, "Who?", "The ferryman"));
        write(diary, first, line(Kind.SAID, a, 3, "Who?", "The ferryman"));
        write(diary, first, line(Kind.PERSON, a, 3, "Fern", "Cook"));
        write(diary, second, line(Kind.SAID, a, 2, "Who?", "A stranger"));
        var copy = Diary.load(diary.save(new CompoundTag(), null), null);
        var rows = copy.rows(first).stream().map(Line::read).toList();
        assertEquals(3, rows.size());
        assertEquals("Cook", rows.getFirst().body().getString());
        assertEquals(3, rows.get(1).day());
        assertEquals(b, rows.getLast().person());
        assertEquals(1, copy.rows(second).size());
        assertEquals("A stranger", Line.read(copy.rows(second).getFirst()).body().getString());
        assertTrue(copy.rows(UUID.randomUUID()).isEmpty());
    }

    @Test void translatedAndPartlyHeardSurvive() {
        var q = Component.translatable("question", Component.literal("pie"));
        var answer = Component.literal("…").append(Component.literal(" door").withColor(0x884400));
        var heard = new Line(Kind.SAID, UUID.randomUUID(), 11, q, answer, Component.empty(), Component.empty());
        var copy = Line.read(heard.save());
        assertEquals(q.getString(), copy.title().getString());
        assertEquals("… door", copy.body().getString());
        assertNull(Line.read(new CompoundTag()));
    }

    @Test void longArchiveSpansPacketsInOrder() {
        var diary = new Diary();
        UUID speaker = UUID.randomUUID(), reader = UUID.randomUUID();
        for (int i = 0; i < 400; i++) write(diary, reader, line(Kind.SAID, speaker, i, "Where?", "Word " + i));
        var original = diary.rows(reader);
        var rest = original.iterator();
        List<CompoundTag> received = new ArrayList<>();
        int count = 0;
        do {
            var part = DiarySync.slice(42, rest);
            assertEquals(rest.hasNext(), part.more());
            assertEquals(42, part.token());
            var rows = part.data().getList("rows", Tag.TAG_COMPOUND);
            assertTrue(rows.size() <= 128);
            for (int i = 0; i < rows.size(); i++) received.add(rows.getCompound(i));
            count++;
        } while (rest.hasNext());
        assertTrue(count >= 4);
        assertEquals(400, received.size());
        assertEquals(original, received);
    }

    @Test void portraitIsOptionalAndOnlyStoredOnProfiles() {
        var id = UUID.randomUUID();
        var face = new CompoundTag();
        face.putUUID("seed", id);
        var blank = Component.empty();
        var profile = new Line(Kind.PERSON, id, 2, blank, blank, blank, blank, face);
        assertEquals(face, Line.read(profile.save()).portrait());
        assertNull(Line.read(line(Kind.PERSON, id, 1, "A", "B").save()).portrait());
        assertNull(Line.read(new Line(Kind.SAID, id, 2, blank, blank, blank, blank, face).save()).portrait());
    }
}
