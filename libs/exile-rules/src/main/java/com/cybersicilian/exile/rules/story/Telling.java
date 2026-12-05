package com.cybersicilian.exile.rules.story;

/**
 * How a questline is told: the question it puts, the mood it opens in and the mood it closes in. Only a storyline (an
 * order line or a figure's arc) moves from one mood to another; a questline closes as it opened.
 */
public record Telling(Tenor tenor, Mood mood, Mood close) {
    public static Telling of(Tenor tenor, Mood mood) {
        return new Telling(tenor, mood, mood);
    }

    public Telling closing(Mood end) {
        return new Telling(tenor, mood, end);
    }

    public boolean moves() { return mood != close; }
}
