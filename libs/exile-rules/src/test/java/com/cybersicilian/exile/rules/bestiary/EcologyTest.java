package com.cybersicilian.exile.rules.bestiary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.bestiary.Ecology.Side;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EcologyTest {
    private static final Map<String, Ecology> WEB = Ecology.web(
            Map.of("m:wolf", Set.of("m:sheep", "m:rabbit", "m:wolf"), "m:fox", Set.of("m:rabbit", Ecology.PEOPLE)),
            Map.of("m:rabbit", Set.of("m:wolf")), Map.of("m:wolf", new int[] {2, 4}));

    @Test
    void huntersAreReadBackFromTheirPrey() {
        assertEquals(List.of("m:rabbit", "m:sheep"), WEB.get("m:wolf").hunts().known(), "never itself");
        assertEquals(List.of("m:fox", "m:wolf"), WEB.get("m:rabbit").huntedBy().known());
        assertEquals(List.of("m:wolf"), WEB.get("m:rabbit").flees().known());
        assertEquals(4, WEB.get("m:wolf").most());
        assertTrue(WEB.get("m:wolf").huntedBy().isEmpty());
        assertFalse(WEB.get("m:sheep").isEmpty(), "known only as prey");
    }

    @Test
    void aReaderSeesOnlyTheCreaturesTheyKnow() {
        Ecology fox = WEB.get("m:fox").seen(id -> false, id -> true);
        assertEquals(new Side(List.of(Ecology.PEOPLE), 1), fox.hunts(), "you need no study; the rabbit is one more");
        assertEquals(new Side(List.of("m:rabbit"), 0), WEB.get("m:wolf").seen("m:rabbit"::equals, "m:rabbit"::equals).hunts(),
                "what this world can't hold isn't counted");
    }

    @Test
    void aSideOfNobodyIsEmpty() {
        assertTrue(Ecology.NONE.isEmpty());
        assertFalse(new Side(List.of(), 2).isEmpty());
    }
}
