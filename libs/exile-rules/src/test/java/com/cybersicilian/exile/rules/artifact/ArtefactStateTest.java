package com.cybersicilian.exile.rules.artifact;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArtefactStateTest {
    private final UUID token = UUID.randomUUID(), ann = UUID.randomUUID(), bo = UUID.randomUUID();

    @Test
    void madeOnceThenNoMore() {
        ArtefactState held = ArtefactState.UNMADE.claim(token, ann);
        assertFalse(held.claimable());
        assertThrows(IllegalStateException.class, () -> held.claim(UUID.randomUUID(), bo));
    }

    @Test
    void onlyTheTokenIsGenuine() {
        ArtefactState held = ArtefactState.UNMADE.claim(token, null);
        assertTrue(held.genuine(token));
        assertFalse(held.genuine(UUID.randomUUID()));
        assertFalse(ArtefactState.UNMADE.genuine(token));
    }

    @Test
    void holdersAreKeptInOrderWithoutRepeats() {
        ArtefactState s = ArtefactState.UNMADE.claim(token, ann).heldBy(ann).heldBy(bo).heldBy(bo).heldBy(ann);
        assertEquals(List.of(ann, bo, ann), s.holders());
        for (int i = 0; i < 40; i++) s = s.heldBy(UUID.randomUUID());
        assertEquals(ArtefactState.HOLDERS_KEPT, s.holders().size());
    }

    @Test
    void lostReturnsToItsSourceAfterSevenDays() {
        ArtefactState lost = ArtefactState.UNMADE.claim(token, ann).lose(1_000L);
        assertEquals(ArtefactState.Phase.LOST, lost.phase());
        assertFalse(lost.genuine(token));
        assertFalse(lost.claimable());
        assertSame(lost, lost.settle(1_000L + ArtefactState.RETURN_TICKS - 1));
        assertTrue(lost.settle(1_000L + ArtefactState.RETURN_TICKS).claimable());
    }

    @Test
    void onlyAHeldArtefactCanBeLost() {
        assertSame(ArtefactState.UNMADE, ArtefactState.UNMADE.lose(5L));
    }
}
