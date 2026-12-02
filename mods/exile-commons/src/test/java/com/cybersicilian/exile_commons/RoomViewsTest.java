package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_commons.room.RoomJudge;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomViews;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RoomViewsTest {
    private static final RoomViews.Place HERE = new RoomViews.Place("minecraft:overworld", 0, 64, 0, 6, 68, 6);

    private static byte[] png(int size) {
        byte[] b = new byte[size];
        byte[] magic = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
        System.arraycopy(magic, 0, b, 0, magic.length);
        for (int i = magic.length; i < size; i++) {
            b[i] = (byte) i;
        }
        return b;
    }

    private static RoomSummary mixed() {
        // A bed and a stove: a close call between bedroom and kitchen.
        return new RoomSummary(40, Map.of("bed", 1, "stove", 1), Map.of(), Map.of("oak_planks", 60), Set.of(), 12, 2, 1, 0);
    }

    @Test
    void onlySmallPngsAreKeptAndAtMostThree() {
        assertTrue(RoomViews.acceptable(png(1000)));
        assertFalse(RoomViews.acceptable(new byte[1000]));
        assertFalse(RoomViews.acceptable(png(RoomViews.MAX_VIEW_BYTES + 1)));
        List<JudgeService.View> v = RoomViews.clean(List.of(png(100), new byte[100], png(200), png(300), png(400)));
        assertEquals(3, v.size());
        assertEquals(200, v.get(1).png().length);
        assertTrue(v.get(0).label().contains("1 of 3"));
    }

    @Test
    void picturesTravelInPartsAndReassemble() {
        byte[] big = png(70_000);
        List<byte[]> parts = RoomViews.split(big);
        assertEquals(3, parts.size());
        assertTrue(parts.stream().allMatch(p -> p.length <= RoomViews.PART_BYTES));

        RoomViews.Assembler a = new RoomViews.Assembler();
        // Out of order, with a duplicate.
        assertTrue(a.add(0, 2, 3, parts.get(2)));
        assertTrue(a.add(0, 0, 3, parts.get(0)));
        assertTrue(a.views().isEmpty(), "incomplete pictures are not used");
        assertTrue(a.add(0, 0, 3, parts.get(0)));
        assertTrue(a.add(0, 1, 3, parts.get(1)));
        assertArrayEquals(big, a.views().get(0).png());
    }

    @Test
    void aBadPartDropsTheWholeRequest() {
        RoomViews.Assembler a = new RoomViews.Assembler();
        assertTrue(a.add(0, 0, 1, png(500)));
        assertFalse(a.add(5, 0, 1, png(10)), "view index out of range");
        assertTrue(a.views().isEmpty());

        RoomViews.Assembler b = new RoomViews.Assembler();
        assertFalse(b.add(0, 0, RoomViews.MAX_PARTS + 1, png(10)), "too many parts");
        RoomViews.Assembler c = new RoomViews.Assembler();
        assertFalse(c.add(0, 0, 1, new byte[RoomViews.PART_BYTES + 1]), "part too big");
    }

    @Test
    void closeCallsSendPicturesAndTheJudgeMayOnlyPickWhatTheBlocksSupport() {
        AtomicReference<List<JudgeService.View>> seen = new AtomicReference<>();
        AtomicReference<Set<String>> allowed = new AtomicReference<>();
        JudgeService judge = new JudgeService() {
            public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema) {
                fail("pictures were available, so the picture form should be used");
                return null;
            }

            public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema,
                                                                        List<JudgeService.View> views) {
                seen.set(views);
                allowed.set(schema.get("type"));
                return CompletableFuture.completedFuture(Optional.of(Map.of("type", "kitchen", "reason", "a stove and a table")));
            }
        };
        List<RoomViews.Place> askedAt = new ArrayList<>();
        RoomViews.Source cams = (room, where) -> {
            askedAt.add(where);
            return CompletableFuture.completedFuture(RoomViews.clean(List.of(png(800), png(900))));
        };
        RoomJudge rj = new RoomJudge(judge, cams, () -> 1_000_000L);
        assertEquals(RoomJudge.Source.PENDING, rj.type(mixed(), 0, HERE).source());
        assertEquals(List.of(HERE), askedAt);
        assertEquals(2, seen.get().size());
        assertTrue(allowed.get().contains("kitchen"));
        assertTrue(allowed.get().contains("bedroom"));
        assertFalse(allowed.get().contains("shrine"), "a picture can't make a room with no altar a shrine");
        RoomJudge.Typed t = rj.type(mixed(), 0, HERE);
        assertEquals(RoomJudge.Source.JUDGE, t.source());
        assertEquals(RoomType.KITCHEN, t.type());
    }

    @Test
    void anAnswerOutsideTheAllowedTypesIsIgnored() {
        JudgeService judge = new JudgeService() {
            public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema) {
                return CompletableFuture.completedFuture(Optional.empty());
            }

            public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema,
                                                                        List<JudgeService.View> views) {
                return CompletableFuture.completedFuture(Optional.of(Map.of("type", "shrine")));
            }
        };
        RoomViews.Source cams = (room, where) -> CompletableFuture.completedFuture(RoomViews.clean(List.of(png(800))));
        RoomJudge rj = new RoomJudge(judge, cams, () -> 1_000_000L);
        rj.type(mixed(), 0, HERE);
        assertNotEquals(RoomJudge.Source.JUDGE, rj.type(mixed(), 0, HERE).source());
    }

    @Test
    void noPicturesOrNoPlaceMeansTheTextOnlyQuestion() {
        int[] textCalls = {0};
        JudgeService judge = (q, s, schema) -> {
            textCalls[0]++;
            assertTrue(schema.get("type").contains("shrine"), "without pictures every type stays allowed");
            return CompletableFuture.completedFuture(Optional.empty());
        };
        RoomViews.Source failing = (room, where) -> CompletableFuture.failedFuture(new IllegalStateException("nobody there"));
        RoomJudge rj = new RoomJudge(judge, failing, () -> 1_000_000L);
        rj.type(mixed(), 0, HERE);
        assertEquals(1, textCalls[0]);

        RoomJudge noPlace = new RoomJudge(judge, (r, w) -> fail("no place, no pictures"), () -> 1_000_000L);
        noPlace.type(mixed(), 0);
        assertEquals(2, textCalls[0]);
    }

    @Test
    void placeContainsUsesBlockBounds() {
        assertTrue(HERE.contains(6.9, 64.0, 0.1));
        assertFalse(HERE.contains(7.0, 64.0, 0.1));
    }
}
