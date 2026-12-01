package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

/**
 * A player house's choice from the map table or a court day. It replaces the AI's choice for that house in unrest
 * (GRANT or REFUSE a demand), matchmaking (MARRY: target is a person id) and war (DECLARE: target is a holding id;
 * HOLD_PEACE: never declare). A player house with no order this season does nothing in those steps.
 */
public record PlayerOrder(HouseId house, Kind kind, int target) {
    public enum Kind { GRANT, REFUSE, MARRY, DECLARE, HOLD_PEACE }
}
