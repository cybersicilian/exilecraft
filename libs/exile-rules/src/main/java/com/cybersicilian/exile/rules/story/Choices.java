package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.calc.Dice;

/**
 * The director's two judgment calls: how well a lead would play (a nudge on the weight the history gives it) and
 * which arc shape its facts fit. The seeded default is pure and repeatable; Jev's scores and choices slot in here
 * behind the same contract, with the seeded call as the fallback when it is off or unsure (#1656).
 */
public interface Choices {
    /** 0..1: how well the lead would play, beyond what its facts weigh. */
    double score(Lead lead);

    /** One of {@link Lead#shapes()}. */
    ArcShape shape(Lead lead);

    static Choices seeded(long seed) {
        return new Choices() {
            @Override
            public double score(Lead l) {
                return Dice.roll(seed, 0, 9001, l.subject().hashCode(), l.archetype().ordinal());
            }

            @Override
            public ArcShape shape(Lead l) {
                return l.shapes().get(Dice.pick(seed, 0, 9002, l.subject().hashCode(), l.archetype().ordinal(),
                        l.shapes().size()));
            }
        };
    }
}
