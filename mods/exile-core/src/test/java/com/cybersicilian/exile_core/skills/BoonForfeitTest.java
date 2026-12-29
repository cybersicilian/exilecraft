package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Progress;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BoonForfeitTest {
    @Test void survivesSavingAndRejectsEveryGrantRoute() {
        Progress p = new Progress();
        assertFalse(p.forfeitBoon("diver"));
        assertTrue(p.takeBoon("diver"));
        assertTrue(p.takeBoon("other"));
        assertTrue(p.forfeitBoon("diver"));
        assertFalse(p.forfeitBoon("diver"));
        Progress loaded = ProgressNbt.read(ProgressNbt.write(p));
        assertEquals(Set.of("diver"), loaded.forfeited());
        loaded.restoreBoon("diver");
        loaded.restoreFeat("diver");
        String key = new Draft.Card(Draft.Kind.FEAT,"diver").key();
        loaded.restoreOffer(List.of(key));
        assertFalse(loaded.offer().contains(key));
        assertFalse(loaded.hasFeat("diver"));
        assertFalse(loaded.takeBoon("diver"));
        assertTrue(loaded.hasFeat("other"));
        assertTrue(loaded.knacks(Set.of("diver")).isEmpty());
        assertTrue(loaded.eligible(List.of(),List.of("diver")).isEmpty());
        assertTrue(new Progress().takeBoon("diver"));
    }

    @Test void oldSavesPreserveBoonsAndOrdinaryFeatsCannotPay() {
        var old = new Progress();
        old.restoreFeat("diver");
        old.takeBoon("other");
        var tag = ProgressNbt.write(old);
        assertFalse(tag.contains("forfeited_boons"));
        var loaded = ProgressNbt.read(tag);
        assertFalse(loaded.forfeitBoon("diver"));
        assertTrue(loaded.hasFeat("diver"));
        assertTrue(loaded.hasFeat("other"));
        assertTrue(loaded.forfeited().isEmpty());
    }
}
