package com.cybersicilian.exile.rules.realm.model;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.Comparator;

/** A house's remembered right to a holding: a reason for war. Strength 1..3. FORGED is one a house worked up itself
 * (a player house's FABRICATE order, docs/plans/ck3-layer.md). TRIBUTE is a protector's right against a realm that
 * refused it tribute or stopped paying (#1917). */
public record Claim(HouseId house, HoldingId on, Kind kind, int strength, int sinceTurn, Cause cause) {
    public enum Kind { BLOOD, MARRIAGE, LOST, DE_JURE, FORGED, TRIBUTE }

    /** Claims sort (and are keyed) by house, holding, kind. */
    public static final Comparator<Claim> ORDER = Comparator.comparing(Claim::house).thenComparing(Claim::on)
            .thenComparing(Claim::kind);

    public boolean sameKey(Claim o) {
        return house.equals(o.house) && on.equals(o.on) && kind == o.kind;
    }
}
