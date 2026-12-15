package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Tutelage.Way;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #1716 step 6 (#3456): a trade taught between a character and a figure makes the mentor's or the apprentice's tie. */
class TutelageTest {
    private static final UUID ME = new UUID(0, 7);
    private static final int NOW = 400;

    private static Person figure(int id, int years, TraitTag... traits) {
        Set<TraitTag> t = traits.length == 0 ? Set.of() : EnumSet.copyOf(List.of(traits));
        return new Person(new PersonId(id), new HouseId(1), "Test" + id, 1, NOW - years * StoryWorld.TURNS_A_YEAR, 0,
                Person.Sex.FEMALE, Optional.empty(), Optional.empty(), Optional.empty(), t, List.of(), Optional.empty());
    }

    @Test
    void aFiguresCraftIsTheirFirstLeaningsAndTheirYearsSetTheLevel() {
        assertEquals("warding", Tutelage.craft(figure(5, 40, TraitTag.PIOUS)));
        assertEquals("trade", Tutelage.craft(figure(5, 40, TraitTag.CRAFTY, TraitTag.GREEDY)), "trait order, not the order named");
        assertEquals(Tutelage.craft(figure(6, 40)), Tutelage.craft(figure(6, 20)), "no leanings: the same plain craft for life");
        assertEquals(1, Tutelage.level(10));
        assertEquals(Tutelage.FIRST_LEVEL, Tutelage.level(Tutelage.FIRST_YEAR));
        assertEquals(Tutelage.FIRST_LEVEL + 2 * 10, Tutelage.level(Tutelage.FIRST_YEAR + 10));
        assertEquals(Tutelage.MOST, Tutelage.level(90));
    }

    @Test
    void theBetterOfTheTwoTeaches() {
        Person old = figure(5, 44, TraitTag.CRUEL);   // level 75 at hunting
        Tutelage.Offer taught = Tutelage.offer(old, NOW, 20, Optional.empty(), 1.0);
        assertEquals(Way.FIGURE_TEACHES, taught.way());
        assertEquals("hunting", taught.skill());
        assertTrue(taught.lesson().offered() && taught.lesson().price() > 0, "a figure's lesson is paid for as a town's is");
        Tutelage.Offer teaches = Tutelage.offer(figure(6, 16, TraitTag.CRUEL), NOW, 60, Optional.empty(), 1.0);
        assertEquals(Way.CHARACTER_TEACHES, teaches.way());
        assertFalse(teaches.lesson().offered(), "the character teaches for nothing");
        assertEquals(Way.NEITHER, Tutelage.offer(old, NOW, 73, Optional.empty(), 1.0).way(), "too close to teach either way");
        Bond rival = new Bond(ME, old.id(), Bond.Kind.RIVAL, "q0", "made", NOW);
        assertEquals(Way.NEITHER, Tutelage.offer(old, NOW, 20, Optional.of(rival), 1.0).way(), "a rival teaches nothing");
    }

    @Test
    void theFirstLessonMakesTheTieAndAnOlderTieStays() {
        PersonId teacher = new PersonId(5), pupil = new PersonId(3), friend = new PersonId(9);
        List<Bond> none = List.of(new Bond(ME, friend, Bond.Kind.FRIEND, "q0", "made", 12));
        List<Bond> one = Tutelage.after(ME, none, teacher, Way.FIGURE_TEACHES, "hunting", NOW);
        Bond b = Bonds.with(one, teacher).orElseThrow();
        assertEquals(Bond.Kind.MENTOR, b.kind(), "the figure who taught is the character's mentor");
        assertEquals(Tutelage.LESSON, b.questline());
        assertEquals("hunting", b.ending());
        List<Bond> two = Tutelage.after(ME, one, pupil, Way.CHARACTER_TEACHES, "trade", NOW + 1);
        assertEquals(Bond.Kind.APPRENTICE, Bonds.with(two, pupil).orElseThrow().kind());
        assertEquals(List.of(3, 5, 9), two.stream().map(x -> x.other().v()).toList(), "kept in figure order");
        assertSame(two, Tutelage.after(ME, two, teacher, Way.FIGURE_TEACHES, "hunting", NOW + 2), "a second lesson changes nothing");
        assertSame(two, Tutelage.after(ME, two, friend, Way.FIGURE_TEACHES, "trade", NOW + 2), "a friend who teaches stays a friend");
        assertSame(two, Tutelage.after(ME, two, new PersonId(11), Way.NEITHER, "trade", NOW + 2));
    }
}
