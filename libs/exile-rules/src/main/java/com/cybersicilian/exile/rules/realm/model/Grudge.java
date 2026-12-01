package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;

import java.util.Optional;

/** A house's grievance against another, citing the event that caused it. Heat 0..100; it passes to the heir. */
public record Grudge(GrudgeId id, HouseId holder, HouseId against, Tag tag, int heat, Optional<PersonId> wronged,
                     int sinceTurn, Cause cause) {
    public enum Tag { TAXED, BLED_IN_WAR, DISPUTED_HEIR, SACKED, BETRAYED, KIN_SLAIN }

    public Grudge withHeat(int h) {
        return new Grudge(id, holder, against, tag, h, wronged, sinceTurn, cause);
    }

    public Grudge passedTo(HouseId heir) {
        return new Grudge(id, heir, against, tag, Math.max(1, heat / 2), wronged, sinceTurn, cause);
    }
}
