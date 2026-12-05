package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Aesthetics.Aspect;
import com.cybersicilian.exile.rules.Aesthetics.Grade;
import com.cybersicilian.exile.rules.Aesthetics.Verdict;
import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_commons.room.RoomAppraiser;
import com.cybersicilian.exile_commons.room.RoomViews;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

/** The Realtor's eye: the judge's grade within what the room's decoration allows, and the count's without one. */
class RoomAppraiserTest {
    private static final RoomSummary ROOM = new RoomSummary(60, Map.of("bed", 1, "picture", 2), Map.of(), Map.of("oak_planks", 40), Set.of(), 12, 2, 1, 0);
    private static final RoomScore PLAIN = new RoomScore(8, 3, 1, 1, 1, 0, List.of(new RoomScore.Part("bed", 1, 8, 0, null), new RoomScore.Part("picture", 2, 3, 0, null)));
    private static final RoomViews.Place HERE = new RoomViews.Place("minecraft:overworld", 0, 0, 0, 5, 3, 5);

    private Map<String, Set<String>> asked;
    private String summary;

    private Verdict judged(Map<String, String> answer) {
        JudgeService judge = (question, json, schema) -> {
            assertEquals(RoomAppraiser.QUESTION, question);
            asked = schema;
            summary = json;
            return CompletableFuture.completedFuture(Optional.ofNullable(answer));
        };
        return new RoomAppraiser(judge, RoomViews.Source.NONE).appraise(ROOM, PLAIN, "bedroom", HERE).join();
    }

    @Test
    void theJudgeGradesTheRoomAndSaysWhy() {
        assertEquals(new Verdict(Grade.BEAUTIFUL, Aspect.COLOUR, Aspect.SPACE), judged(Map.of("grade", "beautiful", "praise", "colour", "fault", "space")));
        assertTrue(asked.get("grade").contains("beautiful"));
        assertFalse(asked.get("grade").contains("splendid"), "a plain room's pictures can't make it splendid");
        assertTrue(summary.contains("\"used_as\":\"bedroom\""));
    }

    @Test
    void offOrOutOfBoundsItIsTheCount() {
        assertEquals(Grade.PLAIN, judged(null).grade());
        assertEquals(Grade.PLAIN, judged(Map.of("grade", "splendid", "praise", "light", "fault", "none")).grade());
        assertEquals(Grade.PLAIN, judged(Map.of("praise", "light")).grade());
        JudgeService failing = (q, s, schema) -> CompletableFuture.failedFuture(new IllegalStateException("off"));
        assertEquals(Grade.PLAIN, new RoomAppraiser(failing, RoomViews.Source.NONE).appraise(ROOM, PLAIN, "bedroom", HERE).join().grade());
    }

    @Test
    void oneSideIsNeverBothPraisedAndFaulted() {
        assertEquals(new Verdict(Grade.PLAIN, Aspect.LIGHT, Aspect.NONE), judged(Map.of("grade", "plain", "praise", "light", "fault", "light")));
    }
}
