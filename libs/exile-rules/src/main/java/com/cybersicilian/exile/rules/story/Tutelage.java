package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.work.Lessons;
import com.cybersicilian.exile.rules.work.Watching;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A trade taught between a player's character and a figure of the ledger (docs/exile-ai.md § Relationships, #1716
 * step 6, #3456): the mentor's and the apprentice's tie given a player's end, as Legends' townsfolk make theirs from
 * days at one trade. A figure knows one craft, the one their leanings point to, as well as their years allow. Whoever
 * is {@link Watching#GAP} levels the better teaches the other: the figure for the price of a town lesson
 * ({@link Lessons}), the character for nothing. The first lesson between two with no tie yet makes the tie: the figure
 * is the character's {@link Bond.Kind#MENTOR}, or their {@link Bond.Kind#APPRENTICE}. A tie already there (a friend,
 * a rival, an oath) stays what it is. Pure rule, no Minecraft.
 */
public final class Tutelage {
    /** The questline a taught tie names, where an ending's tie names its questline. */
    public static final String LESSON = "lesson";
    /** The age a figure starts their craft at, and the level they start it with. */
    public static final int FIRST_YEAR = 14;
    public static final int FIRST_LEVEL = 15;
    /** Levels a year of practice adds, and where a court's craft tops out (a master, not a legend). */
    public static final int LEVELS_A_YEAR = 2;
    public static final int MOST = 80;
    /** What a figure with no leanings knows, by their id. */
    private static final List<String> PLAIN = List.of("hunting", "trade", "warrior", "farming");

    private Tutelage() {
    }

    /** Who teaches whom. */
    public enum Way { FIGURE_TEACHES, CHARACTER_TEACHES, NEITHER }

    /**
     * What a lesson between the two would be.
     *
     * @param way    who teaches
     * @param skill  the figure's craft, a skill id
     * @param lesson what the character gains and pays when the figure teaches; {@link Lessons.Lesson#NONE} otherwise
     */
    public record Offer(Way way, String skill, Lessons.Lesson lesson) {
    }

    /** The craft a figure knows: their first leaning's, in trait order; one of four plain crafts for a figure with none. */
    public static String craft(Person p) {
        return p.traits().stream().sorted().findFirst().map(Tutelage::craft)
                .orElseGet(() -> PLAIN.get(Math.floorMod(p.id().v(), PLAIN.size())));
    }

    private static String craft(TraitTag t) {
        return switch (t) {
            case GREEDY -> "trade";
            case GENEROUS -> "cooking";
            case AMBITIOUS -> "warrior";
            case CONTENT -> "farming";
            case PROUD -> "sentinel";
            case HUMBLE -> "husbandry";
            case JUST -> "exploration";
            case CRUEL -> "hunting";
            case PIOUS -> "warding";
            case CRAFTY -> "alchemy";
        };
    }

    /** How well a figure knows their craft at an age in years: nothing before they start, then two levels a year. */
    public static int level(int years) {
        if (years < FIRST_YEAR) return 1;
        return Math.min(MOST, FIRST_LEVEL + LEVELS_A_YEAR * (years - FIRST_YEAR));
    }

    /**
     * The lesson between a figure and a character at {@code characterLevel} in the figure's craft. A figure who is the
     * character's rival or nemesis teaches nothing and learns nothing from them.
     */
    public static Offer offer(Person figure, int turn, int characterLevel, Optional<Bond> tie, double priceLevel) {
        String skill = craft(figure);
        if (tie.isPresent() && !tie.get().kind().warm()) return new Offer(Way.NEITHER, skill, Lessons.Lesson.NONE);
        int theirs = level(figure.age(turn) / StoryWorld.TURNS_A_YEAR);
        Lessons.Lesson lesson = Lessons.offer(theirs, characterLevel, priceLevel);
        if (lesson.offered()) return new Offer(Way.FIGURE_TEACHES, skill, lesson);
        if (characterLevel - theirs >= Watching.GAP) return new Offer(Way.CHARACTER_TEACHES, skill, Lessons.Lesson.NONE);
        return new Offer(Way.NEITHER, skill, Lessons.Lesson.NONE);
    }

    /**
     * The character's ties after a lesson: a new tie with a figure they had none with (the figure their mentor when the
     * figure taught, their apprentice when the character did), named by the craft; every other tie as it was.
     */
    public static List<Bond> after(UUID character, List<Bond> ties, PersonId figure, Way way, String skill, int turn) {
        if (way == Way.NEITHER || Bonds.with(ties, figure).isPresent()) return ties;
        List<Bond> next = new ArrayList<>(ties);
        next.add(new Bond(character, figure, way == Way.FIGURE_TEACHES ? Bond.Kind.MENTOR : Bond.Kind.APPRENTICE,
                LESSON, skill, turn));
        next.sort(Comparator.comparingInt(b -> b.other().v()));
        return List.copyOf(next);
    }
}
