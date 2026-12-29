package com.cybersicilian.exile.rules.body;

import com.cybersicilian.exile.rules.body.Herbalism.Herb;
import com.cybersicilian.exile.rules.body.Herbalism.Verdict;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile.rules.body.Herbalism.Herb.*;
import static org.junit.jupiter.api.Assertions.*;

class HerbalismTest {
    @Test void everyPlantHasItsOwnTimerAndStableName() {
        var ids = new HashSet<String>();
        long mask = 0;
        for (Herb h : Herb.values()) {
            assertTrue(ids.add(h.id));
            assertEquals(0, mask & h.bit());
            mask |= h.bit();
            var m = new Herbalism();
            assertTrue(m.apply(h, ignored -> true));
            assertEquals(h.cost(), m.load());
            assertEquals(Verdict.ACTIVE, Herbalism.assess(m.mask(), m.load(), h));
            for (int i = 1; i < h.duration(); i++) m.tick();
            assertTrue(m.active(h));
            m.tick();
            assertFalse(m.active(h));
            assertEquals(0, m.mask());
        }
        assertEquals(35, ids.size());
    }

    @Test void treatmentHasNoSideEffectsOnRefusal() {
        var m = new Herbalism();
        assertFalse(m.apply(FLICKERROOT, h -> false));
        assertEquals(0, m.load());
        assertEquals(0, m.mask());
        assertTrue(m.apply(MANDRAKE, h -> true));
        for (var h : new Herb[]{MANDRAKE, NETTLE, NIGHTLACE, HENBANE, FOXGLOVE, FLICKERROOT})
            assertFalse(m.apply(h, x -> fail("treatment called")));
        assertEquals(MANDRAKE.cost(), m.load());
    }

    @Test void conflictsWorkInEitherOrder() {
        for (Herb h : Herb.values()) for (Herb other : Herb.values())
            assertEquals(Herbalism.incompatible(h.family, other.family), Herbalism.incompatible(other.family, h.family));
        assertEquals(Verdict.CONFLICT, Herbalism.assess(MINT.bit(), 1, CINDERBLOOM));
        assertEquals(Verdict.CONFLICT, Herbalism.assess(SNOW_GENTIAN.bit(), 1, ALOE));
        assertEquals(Verdict.READY, Herbalism.assess(SNOW_GENTIAN.bit(), 1, GINGER));
    }

    @Test void patientLimitAndExactRecoveryBoundary() {
        var m = new Herbalism();
        assertTrue(m.apply(FOXGLOVE, h -> true));
        assertTrue(m.apply(GRAVEBELL, h -> true));
        assertEquals(6, m.load());
        assertEquals(Verdict.OVERDOSE, Herbalism.assess(m.mask(), m.load(), GARLIC));
        assertFalse(m.apply(GARLIC, h -> fail()));
        for (int i = 0; i < 29; i++) m.tick();
        assertEquals(6, m.load());
        m.tick();
        assertEquals(5, m.load());
        assertTrue(m.apply(GARLIC, h -> true));
        assertEquals(6, m.load());
        for (int i = 0; i < 180; i++) m.tick();
        assertEquals(0, m.load());
        assertEquals(0, m.mask());
    }

    @Test void loadAndDurationsSurviveReloadIndependently() {
        var m = new Herbalism();
        m.apply(LAVENDER, h -> true);
        m.apply(RAINLEAF, h -> true);
        m.tick();
        m.finish(LAVENDER);
        var saved = new Herbalism();
        saved.restoreLoad(m.burden());
        m.save(saved::restore);
        assertEquals(59, saved.burden());
        assertEquals(RAINLEAF.bit(), saved.mask());
        for (int i = 0; i < 44; i++) saved.tick();
        assertEquals(0, saved.mask());
        assertEquals(1, saved.load());
        saved.restoreLoad(Integer.MAX_VALUE);
        saved.restore(FOXGLOVE, Integer.MAX_VALUE);
        saved.restore(GARLIC, -3);
        assertEquals(6, saved.load());
        assertFalse(saved.active(GARLIC));
        for (int i = 0; i < 180; i++) saved.tick();
        assertEquals(0, saved.mask());
        assertEquals(0, saved.load());
    }
}
