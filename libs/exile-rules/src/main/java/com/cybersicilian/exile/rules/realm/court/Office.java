package com.cybersicilian.exile.rules.realm.court;

/**
 * A seat on a ruling house's council (docs/realms.md R8, #1441) and the one verb it has. A seated councillor answers
 * its office's asks when players leave them be, by its own leanings; an empty seat answers by the ruler's. Only the
 * steward and the chancellor act alone: war and guarding are the players' to choose.
 */
public enum Office {
    /** Remits: grants a faction's demand to cut its tithe (by 30%), unless its leanings keep the tithe. */
    STEWARD,
    /** Matches: weds an heir of the house to the best match the rules would make unasked. */
    CHANCELLOR,
    /** Marches: names the claims the house may press; only players declare. */
    MARSHAL,
    /** Watches: reads the signs of plots against the house; guarding is done in the world. */
    SPYMASTER
}
