package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.Wages;
import java.util.Objects;
import java.util.UUID;

/**
 * A townsperson hired to work a station (docs/station-work.md, #690): where the station is ({@code station} is a
 * packed block position in {@code dimension}), who hired them, and their pay so far. Hired only from a Command Post;
 * while hired they are left out of the town's job market, the watch and the day's trade output.
 */
public final class Employment {
    public final long station;
    public final String dimension;
    public final UUID employer;
    public Wages.Account account;

    public Employment(long station, String dimension, UUID employer, Wages.Account account) {
        this.station = station;
        this.dimension = Objects.requireNonNull(dimension);
        this.employer = Objects.requireNonNull(employer);
        this.account = Objects.requireNonNull(account);
    }
}
