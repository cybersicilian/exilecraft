package com.cybersicilian.exile.rules.calendar;

import java.util.Locale;

/** The four seasons in the order a year runs. Serene Seasons opens its year in spring, and so does a {@link Reckoning}. */
public enum Season {
    SPRING, SUMMER, AUTUMN, WINTER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
