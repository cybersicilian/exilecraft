package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

/**
 * A player house's choice from the map table or a court day. It replaces the AI's choice for that house in unrest
 * (GRANT or REFUSE a demand), matchmaking (MARRY: target is a person id) and war (DECLARE: target is a holding id the
 * house has a reason to fight for, as any house needs: a claim, or a hostile or conquered border; HOLD_PEACE: never
 * declare). The court step reads the rest (docs/plans/ck3-layer.md): FABRICATE works a forged claim on a holding in
 * reach (target holding id), SCHEME plots a murder (target person id) and STEAL a theft (target artifact id), each
 * only with a motive the ledger holds, as an NPC's plot needs, and SWEAR (target a realm's top holding id) swears
 * the house's free realm to a greater one in reach, or, for a landless house, swears to the realm its seat town stands
 * in, whose ruler grants it the barony under the town (#2311). Matchmaking reads ACCEPT (target one of the house's own
 * people: a seated character or an heir), who takes the best match an NPC house offers this season; the spouse joins
 * the player house (#2313). The court step also reads ABDUCT (target a person: an heir, a child of a titled person of
 * an NPC house who holds nothing, taken to be raised in the house, for a claim on a parent's title or a hot grudge)
 * and EXPOSE (target a plot on the house that has signed: the sign followed up brings it to light, #2315). A player
 * house with no order this season does nothing in those steps. The relations step reads TREAT (target a
 * bordering realm's top holding id): the house asks that realm for a trade pact, which it takes at fair standing
 * (#1916).
 */
public record PlayerOrder(HouseId house, Kind kind, int target) {
    public enum Kind { GRANT, REFUSE, MARRY, DECLARE, HOLD_PEACE, FABRICATE, SCHEME, STEAL, SWEAR, ACCEPT, ABDUCT, EXPOSE, TREAT }
}
