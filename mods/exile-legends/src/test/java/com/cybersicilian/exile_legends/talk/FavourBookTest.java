package com.cybersicilian.exile_legends.talk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.FeederTree.Group;
import com.cybersicilian.exile_legends.talk.FavourBook.Job;
import com.cybersicilian.exile_legends.talk.FavourBook.Promise;
import com.cybersicilian.exile_legends.talk.FavourBook.Step;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FavourBookTest {
    private final UUID town = UUID.randomUUID(), seat = UUID.randomUUID(), crown = UUID.randomUUID();
    private final UUID giver = UUID.randomUUID(), neighbour = UUID.randomUUID();
    private final FavourBook book = new FavourBook();

    private Promise promise(Job job) {
        return new Promise(town, giver, "Aster", job, job.road() ? seat : null, 0);
    }

    @ParameterizedTest
    @EnumSource(Job.class)
    void onlyTheNamedGiverPaysOnceAfterTheLastStep(Job job) {
        Promise first = promise(job);
        assertTrue(book.start(first));
        assertFalse(book.start(first));
        for (Step step : job.steps) {
            assertFalse(book.finish(book.active(), town, giver, seat, false));
            assertFalse(book.advance(Step.RETURN));
            assertFalse(book.advance(step == Step.CATCH ? Step.WATCH : Step.CATCH));
            assertTrue(book.advance(step));
        }
        assertFalse(book.cancel(first));
        Promise ready = book.active();
        assertFalse(book.finish(ready, town, neighbour, seat, false));
        assertFalse(book.finish(ready, crown, giver, seat, false));
        assertFalse(book.finish(ready, town, giver, town, false));
        if (job.road()) assertFalse(book.finish(ready, town, giver, crown, false));
        assertTrue(book.finish(ready, town, giver, seat, false));
        assertFalse(book.finish(ready, town, giver, seat, false));
        assertFalse(book.start(first));
        assertEquals(1, book.renown(town));
        assertEquals(1, book.renown(seat));
        assertEquals(0, book.renown(crown));
        assertTrue(book.helped(town, giver));
        assertFalse(book.helped(town, neighbour));
        assertFalse(book.available(town, neighbour, job, true, true, true));
    }

    @Test
    void twoWitnessesAreDifferentPeopleInTheRightPlaces() {
        book.start(promise(Job.ROLL));
        assertFalse(book.active().canSpeak(town, giver));
        assertFalse(book.active().canSpeak(seat, neighbour));
        assertTrue(book.active().canSpeak(town, neighbour));
        assertTrue(book.advance(Step.NEIGHBOUR));
        assertFalse(book.active().canSpeak(town, neighbour));
        assertTrue(book.active().canSpeak(seat, neighbour));
        assertFalse(book.active().canSpeak(seat, giver));
        assertTrue(book.cancel(book.active()));
        assertNull(book.active());
        assertEquals(0, book.renown(town));
        assertTrue(book.start(promise(Job.REEDS)));
    }

    @Test
    void aGiftOpensRoutesButConfidencesNeedPersonalHistoryOrFriendship() {
        assertFalse(book.available(town, giver, Job.CHALK, false, false, false));
        assertFalse(book.available(town, giver, Job.ROAD, true, true, true));
        for (Job job : List.of(Job.LINE, Job.REEDS)) {
            assertTrue(book.available(town, giver, job, false, false, false));
            book.start(promise(job));
            book.advance(job.steps.getFirst());
            assertTrue(book.finish(book.active(), town, giver, null, true));
            assertTrue(book.available(town, giver, Job.ROAD, false, false, true));
            assertFalse(book.available(town, giver, Job.ROAD, true, true, false));
        }
        assertEquals(4, book.renown(town));
        assertTrue(book.available(town, giver, Job.ECHO, false, false, false));
        assertFalse(book.available(town, neighbour, Job.ECHO, false, false, false));
        assertTrue(book.available(town, neighbour, Job.ECHO, true, false, false));
        var restored = new FavourBook();
        book.history().forEach(restored::record);
        book.history().forEach(restored::record);
        assertEquals(4, restored.renown(town));
        assertEquals(0, restored.renown(seat));
        assertEquals(0, new FavourBook().renown(town));
        assertThrows(IllegalArgumentException.class, () -> new Promise(town, giver, "", Job.ROAD, null, 0));
        assertThrows(IllegalArgumentException.class, () -> new Promise(town, giver, "", Job.LINE, null, 2));
    }

    @Test
    void onlyTheCurrentActionCountsForTheTracker() {
        assertTrue(book.start(promise(Job.LANTERNS)));
        assertEquals(1, book.active().remaining());
        assertTrue(book.advance(Step.NIGHT));
        assertEquals(2, book.active().remaining());
        assertTrue(book.advance(Step.WATCH));
        assertEquals(1, book.active().remaining());
        assertTrue(book.advance(Step.WATCH));
        assertEquals(0, book.active().remaining());
    }

    @Test
    void circumstancesChangeTheOffers() {
        assertTrue(Job.SEED.fits("miner", true, false, "human", "human"));
        assertFalse(Job.SEED.fits("miner", false, true, "human", "human"));
        assertTrue(Job.SEED.fits("farmer", false, false, "human", "human"));
        assertTrue(Job.FOLD.fits(null, false, true, "", ""));
        assertFalse(Job.FOLD.fits(null, false, false, "", ""));
        assertTrue(Job.FOLD.fits("shepherd", false, false, "", ""));
        assertFalse(Job.TABLE.fits(null, false, false, "", "human"));
        assertFalse(Job.TABLE.fits(null, false, false, "human", "human"));
        assertTrue(Job.TABLE.fits(null, false, false, "wrought", "human"));
    }

    @Test
    void onlyTheNextDistinctCapitalHears() {
        Group<UUID> village = Group.of(seat, List.of(seat, town));
        Group<UUID> repeated = new Group<>(seat, List.of(), List.of(village));
        var tree = List.of(new Group<>(crown, List.of(crown), List.of(repeated)));
        assertEquals(seat, FavourBook.seat(tree, town).orElseThrow());
        assertEquals(crown, FavourBook.seat(tree, seat).orElseThrow());
        assertTrue(FavourBook.seat(tree, crown).isEmpty());
        assertTrue(FavourBook.seat(tree, UUID.randomUUID()).isEmpty());
    }
}
