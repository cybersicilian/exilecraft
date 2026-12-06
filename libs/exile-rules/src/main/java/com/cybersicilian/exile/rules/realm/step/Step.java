package com.cybersicilian.exile.rules.realm.step;

/** The season's steps, in their fixed order. The ordinal is the step's salt in every dice roll. */
public enum Step {
    VITALS, PLOTS, TITHE, OPINION, RELATE, SUCCESSION, UNREST, MATCHMAKING, CLAIMS, WARS, BEASTS, TITLES, FOUNDING, MAKING, PLACES, TELLING, COURT;

    /** Runs this step against a frozen state; it emits its events into the context. */
    public void run(Ctx x) {
        switch (this) {
            case VITALS -> Vitals.run(x);
            case TITHE -> Tithe.run(x);
            case OPINION -> Opinion.run(x);
            case RELATE -> Relate.run(x);
            case SUCCESSION -> Succession.run(x);
            case UNREST -> Unrest.run(x);
            case MATCHMAKING -> Matchmaking.run(x);
            case CLAIMS -> Claims.run(x);
            case WARS -> Wars.run(x);
            case BEASTS -> Beasts.run(x);
            case TITLES -> Titles.run(x);
            case FOUNDING -> Founding.run(x);
            case MAKING -> Making.run(x);
            case PLACES -> Places.run(x);
            case PLOTS -> Plots.run(x);
            case TELLING -> Telling.run(x);
            case COURT -> Court.run(x);
        }
    }
}
