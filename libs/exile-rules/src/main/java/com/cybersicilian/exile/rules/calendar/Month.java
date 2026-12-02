package com.cybersicilian.exile.rules.calendar;

/**
 * One month of a {@link Reckoning}: its id, the name folk use for it, its season, and the work it is known for (the
 * line a calendar or an almanac shows).
 */
public record Month(String id, String name, Season season, String work) {
    public Month {
        if (id.isBlank() || name.isBlank()) throw new IllegalArgumentException("a month needs an id and a name");
    }
}
