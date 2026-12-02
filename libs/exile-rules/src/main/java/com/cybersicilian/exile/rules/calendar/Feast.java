package com.cybersicilian.exile.rules.calendar;

/**
 * A day kept every year. {@code month} is the month's index (0 is the year's first month) and {@code day} the day of
 * that month (1 is the first). {@code verb} is the one thing the day does; {@code about} is the line a calendar shows.
 */
public record Feast(String id, String name, int month, int day, String verb, String about) {
    public Feast {
        if (id.isBlank() || name.isBlank()) throw new IllegalArgumentException("a feast needs an id and a name");
    }
}
