package com.cybersicilian.exile.rules.sea.pit;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PitBoutTest {
    @Test void participationDefeatWinAndRetry() {
        UUID player = UUID.randomUUID(), stranger = UUID.randomUUID();
        PitBout first = PitBout.start(UUID.randomUUID(), player, 2);
        assertEquals(first, first.opponentDefeated(stranger, 0));
        PitBout one = first.opponentDefeated(player, 0);
        assertEquals(one, one.opponentDefeated(player, 0));
        PitBout lost = one.defeat();
        assertEquals(lost, lost.opponentDefeated(player, 1));
        PitBout retry = PitBout.start(UUID.randomUUID(), player, 2);
        PitBout won = retry.opponentDefeated(player, 0).opponentDefeated(player, 1);
        assertEquals(PitBout.Status.WON, won.status());
        assertEquals(won, won.opponentDefeated(player, 1));
        assertEquals(won, won.defeat());
        assertNotEquals(first.id(), retry.id());
    }

    @Test void rejectsImpossibleStates() {
        UUID id = UUID.randomUUID(), player = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> PitBout.start(id, player, 0));
        assertThrows(IllegalArgumentException.class, () -> new PitBout(id, player, 2, 2, PitBout.Status.ACTIVE));
        assertThrows(IllegalArgumentException.class, () -> new PitBout(id, player, 0, 2, PitBout.Status.WON));
    }
}
