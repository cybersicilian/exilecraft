package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile_commons.room.RoomJudge;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class RoomTest {
    private static RoomSummary room(Map<String, Integer> furniture, Set<String> work) {
        return new RoomSummary(40, furniture, Map.of(), Map.of("oak_planks", 60, "cobblestone", 20), work, 12, 2, 1, 0);
    }

    /** Misreads the structure upgrade found (#3216). */
    @Test
    void misreadsFromTheStructureUpgrade() {
        RoomSummary lampHall = new RoomSummary(60, Map.of("lamp", 10), Map.of("workshop", 10), Map.of("stone_bricks", 60),
                Set.of(), 12, 2, 1, 0);
        assertNotEquals(RoomType.WORKSHOP, RoomTypeRules.classify(lampHall).best(), "hints alone never make a workshop");
        assertNotEquals(RoomType.KITCHEN, RoomTypeRules.classify(room(Map.of("hearth", 1, "seat", 2), Set.of())).best(),
                "a fire pit alone is a hearth, not a stove");
        assertEquals(RoomType.KITCHEN, RoomTypeRules.classify(room(Map.of("hearth", 1, "pot", 1, "counter", 1), Set.of())).best(),
                "a pot over the fire cooks");
        assertNotEquals(RoomType.FARMHOUSE, RoomTypeRules.classify(room(Map.of("bed", 4, "fodder", 3), Set.of())).best(),
                "a few hay bales in a loft don't make a farmhouse");
    }

    @Test
    void clearRoomsAreTypedByRules() {
        assertEquals(RoomType.BEDROOM, RoomTypeRules.classify(room(Map.of("bed", 1, "storage", 1), Set.of())).best());
        assertTrue(RoomTypeRules.classify(room(Map.of("bed", 1), Set.of())).confident());
        RoomTypeRules.Verdict forge = RoomTypeRules.classify(room(Map.of("tool_rack", 2),
                Set.of("tconstruct:smeltery_controller", "minecraft:anvil")));
        assertEquals(RoomType.SMELTERY, forge.best());   // a smeltery is the Workshop's catalogued child, which outranks it (#3198)
        assertTrue(forge.confident());
        assertEquals(RoomType.TOWN_HALL,
                RoomTypeRules.classify(room(Map.of("meeting_table", 1), Set.of("exile_commons:town_ledger"))).best());
    }

    @Test
    void aRoomOfTrophiesIsAMuseum() {
        RoomTypeRules.Verdict hall = RoomTypeRules.classify(room(Map.of("trophy", 3, "lamp", 1), Set.of()));
        assertEquals(RoomType.MUSEUM, hall.best());
        assertTrue(hall.confident());
        assertEquals(RoomType.MUSEUM, RoomTypeRules.classify(room(Map.of("fossil", 1, "fish_mount", 1), Set.of())).best());
        assertNotEquals(RoomType.MUSEUM, RoomTypeRules.classify(room(Map.of("bed", 1, "trophy", 1), Set.of())).best());
    }

    @Test
    void commandPostRoomIsTypedByItsPost() {
        RoomTypeRules.Verdict post = RoomTypeRules.classify(room(Map.of("command_post", 1, "seat", 1), Set.of()));
        assertEquals(RoomType.COMMAND_POST, post.best());
        assertTrue(post.confident());
        assertNotEquals(RoomType.COMMAND_POST, RoomTypeRules.classify(room(Map.of("desk", 2), Set.of())).best());
    }

    @Test
    void aMarketHallIsABigRoomWithATradingPost() {
        RoomSummary hall = new RoomSummary(144, Map.of("trading_post", 1, "counter", 2), Map.of("market_hall", 1),
                Map.of("stone_bricks", 200), Set.of(), 12, 2, 1, 0);
        assertEquals(RoomType.MARKET_HALL, RoomTypeRules.classify(hall).best());
        RoomSummary stall = new RoomSummary(RoomTypeRules.MARKET_HALL_MIN_VOLUME - 1, Map.of("trading_post", 1, "counter", 2),
                Map.of("market_hall", 1), Map.of("stone_bricks", 200), Set.of(), 12, 2, 1, 0);
        assertNotEquals(RoomType.MARKET_HALL, RoomTypeRules.classify(stall).best(), "too small to be a hall");
        RoomSummary shop = new RoomSummary(144, Map.of("counter", 3, "display", 2), Map.of(), Map.of("stone_bricks", 200),
                Set.of("exile_commons:market_stall"), 12, 2, 1, 0);
        assertEquals(RoomType.SHOP, RoomTypeRules.classify(shop).best(), "no Trading Post, no hall");
    }

    @Test
    void townHallRequiresLedgerFixture() {
        assertNotEquals(RoomType.TOWN_HALL, RoomTypeRules.classify(
                room(Map.of("meeting_table", 3, "banner", 4), Set.of())).best());
        assertEquals(RoomType.TOWN_HALL, RoomTypeRules.classify(
                room(Map.of("town_ledger", 1), Set.of())).best());
    }

    @Test
    void mixedRoomIsNotConfident() {
        // A bed next to a stove: bedroom or kitchen?
        RoomTypeRules.Verdict v = RoomTypeRules.classify(room(Map.of("bed", 1, "stove", 1), Set.of()));
        assertFalse(v.confident());
    }

    @Test
    void fingerprintIgnoresSmallChanges() {
        RoomSummary a = new RoomSummary(40, Map.of("seat", 5), Map.of(), Map.of("oak_planks", 60), Set.of(), 12, 2, 1, 0);
        RoomSummary b = new RoomSummary(44, Map.of("seat", 6), Map.of(), Map.of("oak_planks", 70), Set.of(), 13, 3, 1, 0);
        RoomSummary c = new RoomSummary(40, Map.of("seat", 5, "stove", 1), Map.of(), Map.of("oak_planks", 60), Set.of(), 12, 2, 1, 0);
        assertEquals(a.fingerprint(), b.fingerprint());
        assertNotEquals(a.fingerprint(), c.fingerprint());
        assertTrue(a.toJson().startsWith("{\"volume\":40"));
    }

    @Test
    void judgeIsAskedOnceThenCachedAndRulesStandMeanwhile() {
        AtomicInteger calls = new AtomicInteger();
        CompletableFuture<Optional<Map<String, String>>> reply = new CompletableFuture<>();
        JudgeService judge = (q, s, schema) -> {
            calls.incrementAndGet();
            assertEquals("room_type", q);
            assertTrue(schema.get("type").contains("kitchen"));
            assertTrue(s.contains("\"stove\":1"));
            return reply;
        };
        AtomicLong now = new AtomicLong(1_000_000);
        RoomJudge rj = new RoomJudge(judge, now::get);
        RoomSummary mixed = room(Map.of("bed", 1, "stove", 1), Set.of());

        // Too soon after a change: rules only, no call.
        assertEquals(RoomJudge.Source.RULES, rj.type(mixed, now.get() - 1_000).source());
        assertEquals(0, calls.get());

        RoomJudge.Typed first = rj.type(mixed, now.get() - 120_000);
        assertEquals(RoomJudge.Source.PENDING, first.source());
        assertEquals(RoomJudge.Source.PENDING, rj.type(mixed, now.get() - 120_000).source());
        assertEquals(1, calls.get());

        reply.complete(Optional.of(Map.of("type", "kitchen", "second", "bedroom",
                "reason", "a stove makes it a kitchen", "name", "The Copper Kettle")));
        RoomJudge.Typed judged = rj.type(mixed, now.get() - 120_000);
        assertEquals(RoomJudge.Source.JUDGE, judged.source());
        assertEquals(RoomType.KITCHEN, judged.type());
        assertEquals("The Copper Kettle", judged.name());
        assertEquals(1, calls.get(), "an unchanged room never asks again");
    }

    @Test
    void aDisputeReachesTheJudgeEvenForAClearRoomAndSaysSo() {
        AtomicInteger calls = new AtomicInteger();
        java.util.List<String> asked = new java.util.ArrayList<>();
        JudgeService judge = (q, s, schema) -> {
            calls.incrementAndGet();
            asked.add(s);
            return CompletableFuture.completedFuture(Optional.of(Map.of("type", "clinic")));
        };
        RoomJudge rj = new RoomJudge(judge, () -> 1_000_000L);
        RoomSummary bedroom = room(Map.of("bed", 1, "storage", 1), Set.of());
        assertEquals(RoomJudge.Source.RULES, rj.type(bedroom, 0).source());
        assertEquals(0, calls.get(), "a clear room never asks");
        assertTrue(rj.contest(bedroom));
        assertTrue(asked.get(0).contains("\"disputed\":true"), "a dispute is a different question, so no cached reply");
        RoomJudge.Typed after = rj.type(bedroom, 0);
        assertEquals(RoomJudge.Source.JUDGE, after.source());
        assertEquals(RoomType.CLINIC, after.type());
        assertFalse(rj.contest(bedroom), "once per room change");
    }

    @Test
    void junkAnswersFallBackToRulesAndTheRoomWaitsBeforeAskingAgain() {
        AtomicInteger calls = new AtomicInteger();
        JudgeService junk = (q, s, schema) -> {
            calls.incrementAndGet();
            return CompletableFuture.completedFuture(Optional.of(Map.of("type", "dragon_lair")));
        };
        AtomicLong now = new AtomicLong(5_000_000);
        RoomJudge rj = new RoomJudge(junk, now::get);
        RoomSummary mixed = room(Map.of("bed", 1, "stove", 1), Set.of());
        rj.type(mixed, 0);
        RoomJudge.Typed after = rj.type(mixed, 0);
        assertNotEquals(RoomJudge.Source.JUDGE, after.source(), "an answer outside the list is ignored");
        // No usable answer: the rules stand and the room is quiet for a while, so one close call can't spend the
        // judge's one budget (Core's) scan after scan (#79).
        assertEquals(1, calls.get());
        now.addAndGet(RoomJudge.RETRY_MS);
        rj.type(mixed, 0);
        assertEquals(2, calls.get(), "asked again once the quiet period is over");
        assertTrue(rj.contest(mixed), "a dispute is not held back by the quiet period");
        assertEquals(3, calls.get());

        RoomJudge off = new RoomJudge(JudgeService.NONE, now::get);
        off.type(mixed, 0);
        assertNotEquals(RoomJudge.Source.JUDGE, off.type(mixed, 0).source());
    }

    @Test
    void vanillaFurnitureInCoresVocabularyTypesTheWorkRooms() {
        // What Core's scan reports for vanilla blocks: lectern -> "desk" plus a work block, bookshelf -> "shelf";
        // anvils and composters have no block entity, so they arrive only as furniture.
        assertEquals(RoomType.STUDY, RoomTypeRules.classify(
                room(Map.of("desk", 1, "shelf", 3), Set.of("minecraft:lectern"))).best());
        assertEquals(RoomType.WORKSHOP, RoomTypeRules.classify(
                room(Map.of("anvil", 1, "workbench", 1, "tool_rack", 1), Set.of())).best());
        assertEquals(RoomType.FARMHOUSE, RoomTypeRules.classify(
                room(Map.of("composter", 1, "trough", 2), Set.of())).best());
    }

    @Test
    void lookAlikeRoomsNeedTheirOwnFixture() {
        // A bed with a desk is still a bedroom; a study needs a desk or lectern; seats and tables without a bar or
        // barrel are no tavern.
        assertEquals(RoomType.BEDROOM, RoomTypeRules.classify(
                room(Map.of("bed", 1, "desk", 1, "shelf", 2), Set.of())).best());
        assertEquals(0.0, RoomTypeRules.classify(room(Map.of("shelf", 2), Set.of())).ranked().stream()
                .filter(sc -> sc.type() == RoomType.STUDY).findFirst().orElseThrow().score());
        assertEquals(0.0, RoomTypeRules.classify(room(Map.of("seat", 6, "table", 2), Set.of())).ranked().stream()
                .filter(sc -> sc.type() == RoomType.TAVERN).findFirst().orElseThrow().score());
    }
}
