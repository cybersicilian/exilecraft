package com.cybersicilian.exile.rules.sea.pit;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PitEncounterTest {
    @Test void onlyRegisteredFighterAndOpponentCanWin() {
        UUID fighter = UUID.randomUUID(), opponent = UUID.randomUUID();
        PitEncounter fight = new PitEncounter(PitBout.start(UUID.randomUUID(), fighter, 1), opponent);
        assertSame(fight, fight.opponentDefeated(UUID.randomUUID(), fighter));
        assertSame(fight, fight.opponentDefeated(opponent, UUID.randomUUID()));
        PitEncounter won = fight.opponentDefeated(opponent, fighter);
        assertEquals(PitBout.Status.WON, won.bout().status());
        assertSame(won, won.opponentDefeated(opponent, fighter));
    }

    @Test void leavingCannotBeConvertedIntoAWin() {
        UUID fighter = UUID.randomUUID(), opponent = UUID.randomUUID();
        PitEncounter lost = new PitEncounter(PitBout.start(UUID.randomUUID(), fighter, 1), opponent).abandon();
        assertEquals(PitBout.Status.DEFEATED, lost.bout().status());
        assertSame(lost, lost.opponentDefeated(opponent, fighter));
    }
}
