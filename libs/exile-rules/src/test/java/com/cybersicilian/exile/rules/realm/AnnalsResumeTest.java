package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.Annals;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.sim.Prehistory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The live world turn tells its seasons from the records it opens on, not from genesis (#1423): a chronicle resumed
 * part-way, with the heirlooms' titles told before it, reads as the one told from the start, but for how many seasons
 * a siege had held before the break.
 */
class AnnalsResumeTest {
    private static final int BEFORE = 60;
    private static final int AFTER = 40;

    @Test
    void aResumedChronicleTellsWhatTheWholeOneTells() {
        RealmFixture.Setup f = RealmFixture.setup(7, 40);
        Annals whole = new Annals(f.genesis(), f.lands(), f.config(), -300);
        List<String> expected = new ArrayList<>();
        History.run(f.genesis(), f.world(), f.config(), BEFORE + AFTER, (r, w) -> {
            for (RealmEvent e : r.events()) whole.line(e).filter(l -> e.turn() >= BEFORE * 4).ifPresent(expected::add);
        });

        Annals first = new Annals(f.genesis(), f.lands(), f.config(), -300);
        History.Outcome half = History.run(f.genesis(), f.world(), f.config(), BEFORE, (r, w) -> r.events().forEach(first::line));
        Annals resumed = new Annals(half.state(), f.lands(), f.config(), -300);
        resumed.recall(first.titles());
        resumed.resume(first.cards(), first.profiles());
        assertEquals(first.cards(), resumed.cards());
        assertEquals(first.profiles(), resumed.profiles());
        List<String> told = new ArrayList<>();
        History.run(half.state(), half.world(), f.config(), AFTER, (r, w) -> {
            for (RealmEvent e : r.events()) resumed.line(e).ifPresent(told::add);
        });

        assertTrue(expected.size() > 50, "a chronicle worth comparing: " + expected.size());
        assertEquals(strip(expected), strip(told));
        assertTrue(told.stream().noneMatch(l -> l.contains("null")), "every heirloom and beast is named");
    }

    /** The calendar's seasons count on from the history's last turn, which is the Wake's spring. */
    @Test
    void theCalendarCountsTheTurns() {
        Prehistory.Ages ages = new Prehistory.Ages(240, 60, 3, 2, 50, List.of());
        var r = Reckonings.FALL;
        int wake = (240 + 60) * 4;
        assertEquals(wake, ages.turnOn(r, r.seasonStart(61, Season.SPRING)));
        assertEquals(wake, ages.turnOn(r, r.seasonStart(61, Season.SUMMER) - 1));
        assertEquals(wake + 1, ages.turnOn(r, r.seasonStart(61, Season.SUMMER)));
        assertEquals(wake + 4, ages.turnOn(r, r.seasonStart(62, Season.SPRING)));
    }

    /** How long a siege held is the one thing a resumed teller can't know. */
    private static List<String> strip(List<String> lines) {
        return lines.stream().map(l -> l.replaceAll(" after a siege of \\d+ seasons", "")
                .replaceAll("after \\d+ seasons? of siege at [^,]+, ", "")).toList();
    }
}
