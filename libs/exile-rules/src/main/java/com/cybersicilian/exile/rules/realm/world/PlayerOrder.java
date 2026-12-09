package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

/**
 * A player house's choice from the map table or a court day. It replaces the AI's choice for that house in unrest
 * (GRANT or REFUSE a demand), matchmaking (MARRY: target is a person id) and war (DECLARE: target is a holding id the
 * house has a reason to fight for, as any house needs: a claim, or a hostile or conquered border; HOLD_PEACE: never
 * declare). The court step reads the rest (docs/plans/ck3-layer.md): FABRICATE works a forged claim on a holding in
 * reach (target holding id), SCHEME plots a murder (target person id) and STEAL a theft (target artifact id), each
 * only with a motive the ledger holds, as an NPC's plot needs. A player house with no order this season does nothing
 * in those steps.
 */
public record PlayerOrder(HouseId house, Kind kind, int target) {
    public enum Kind { GRANT, REFUSE, MARRY, DECLARE, HOLD_PEACE, FABRICATE, SCHEME, STEAL }
}
