package com.cybersicilian.exile.rules.calendar;

/**
 * A day of a {@link Reckoning}: the year of its era (1 is the era's first year; 0 and below count back before it), the
 * month's index, the day of the month (1 is the first) and the day of the year (0 is the first).
 */
public record CalendarDate(long year, int month, int day, int dayOfYear) {
    public boolean beforeEra() {
        return year < 1;
    }

    /** How many years before the era's first year: 1 for year 0, the year before the era began. */
    public long yearsBefore() {
        return 1 - year;
    }
}
