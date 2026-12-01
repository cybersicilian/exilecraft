package com.cybersicilian.exile.rules.names;

/** Whose name is drawn: a woman's, a man's, or anyone's. A part named {@code given_female} serves FEMALE first. */
public enum Sex {
    FEMALE("_female"), MALE("_male"), ANY("");

    /** What a sexed part's name ends with ({@code given_female}); empty for ANY. */
    public final String suffix;

    Sex(String suffix) {
        this.suffix = suffix;
    }

    public static Sex of(boolean female) {
        return female ? FEMALE : MALE;
    }
}
