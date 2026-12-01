package com.cybersicilian.exile.rules.realm;

/**
 * Every threshold the world turn uses that is not a people's own, so balance lives in data. Rates are permille,
 * spans are turns (seasons).
 *
 * @param opinionPct        share of the gap to its target that opinion closes each season, percent
 * @param allianceTurns     how long an alliance lasts
 * @param truceTurns        the truce after a white peace
 * @param siegeDeadline     turns an on-screen siege waits for players before it settles off-screen
 * @param artifactsPerYear  most artifacts made in a year, by salience
 * @param majorsPerRealm    most major (told) events per realm per season
 * @param majorSalience     salience at or above which an event is major
 * @param lineageAfter      turns after death a person folds into the lineage
 * @param adultTurns        age of majority
 * @param marryMaxAge       oldest age at which a house still seeks a match
 * @param outgrowTurns      seasons a vassal must outgrow its liege, unhappy, before it is elevated
 * @param fealtyPermille    chance per season a small free barony swears to a strong neighbour
 * @param marryPermille     chance per season a suitable match is made
 * @param marryScore        least match score
 * @param declarePermille   war score above which a ruler declares
 * @param exhaustPermille   levy share below which both sides make white peace
 * @param witnessPermille   the same, when Starwatch witnesses
 * @param bloodLapse        turns a BLOOD claim lasts (three generations)
 * @param reachHops         farthest a war goal may lie from the attacker's land
 * @param relicTreasury     a seat's treasury, copper, at which its ruler commissions a relic
 */
public record Tuning(int opinionPct, int allianceTurns, int truceTurns, int siegeDeadline, int artifactsPerYear,
                     int majorsPerRealm, int majorSalience, int lineageAfter, int adultTurns, int marryMaxAge,
                     int outgrowTurns, int fealtyPermille, int marryPermille, int marryScore, int declarePermille,
                     int exhaustPermille, int witnessPermille, int bloodLapse, int reachHops, long relicTreasury) {
    public static final Tuning DEFAULTS = new Tuning(15, 40, 8, 2, 3, 1, 50, 120, 64, 200, 8, 100, 500, 40, 200,
            400, 550, 300, 2, 60_000);
}
