package com.cybersicilian.exile.rules.annals;

/** What sort of thing a recorded event was: all that a glimpse of it tells (docs/history-skill.md). */
public enum EventSort {
    BATTLE, DEATH, FOUNDING, PEOPLES, DISASTER, MAKING, LIFE;

    /** The sort of a Chronicle kind, read off its id ({@code raid_begun}, {@code townsperson_died}); LIFE otherwise. */
    public static EventSort of(String kind) {
        for (Word w : WORDS) if (kind.contains(w.part)) return w.sort;
        return LIFE;
    }

    private record Word(String part, EventSort sort) {}

    /** Tried in order, so a raid leader's end is a battle and not a death. */
    private static final Word[] WORDS = {
            new Word("razed", DISASTER), new Word("sacked", BATTLE), new Word("raid", BATTLE), new Word("invasion", BATTLE), new Word("siege", BATTLE), new Word("war", BATTLE),
            new Word("boss", BATTLE), new Word("slain", BATTLE), new Word("robbed", BATTLE),
            new Word("died", DEATH), new Word("buried", DEATH), new Word("headstone", DEATH), new Word("shade", DEATH),
            new Word("memorial", DEATH), new Word("killed", DEATH), new Word("lost", DEATH), new Word("grief", DEATH),
            new Word("founded", FOUNDING), new Word("crowned", FOUNDING), new Word("succession", FOUNDING), new Word("fell", DISASTER),
            new Word("treaty", PEOPLES), new Word("grudge", PEOPLES), new Word("claim", PEOPLES), new Word("marriage", PEOPLES), new Word("raised", FOUNDING), new Word("town_tier", FOUNDING), new Word("wake", FOUNDING),
            new Word("faction", PEOPLES), new Word("merchant", PEOPLES), new Word("peddler", PEOPLES), new Word("wanderer", PEOPLES),
            new Word("disaster", DISASTER), new Word("starfall", DISASTER), new Word("ring_fell", DISASTER), new Word("fire", DISASTER),
            new Word("flood", DISASTER), new Word("plague", DISASTER), new Word("famine", DISASTER),
            new Word("calling", MAKING), new Word("storied", MAKING), new Word("relic", MAKING), new Word("book", MAKING), new Word("artifact", MAKING), new Word("forged", MAKING)};
}
