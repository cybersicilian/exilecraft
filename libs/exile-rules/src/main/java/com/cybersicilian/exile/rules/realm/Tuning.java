package com.cybersicilian.exile.rules.realm;

/**
 * Every threshold the world turn uses that is not a people's own, so balance lives in data. Rates are permille,
 * spans are turns (seasons).
 *
 * @param opinionPct         share of the gap to its target that opinion closes each season, percent
 * @param allianceTurns      how long an alliance lasts
 * @param truceTurns         the truce after a white peace
 * @param siegeDeadline      turns an on-screen siege waits for players before it settles off-screen
 * @param artifactsPerYear   most heirlooms commissioned in a year: 1 (was 3, and every won war and rich seat made one,
 *                           195 in three centuries)
 * @param majorsPerRealm     most major (told) events per realm per season
 * @param majorSalience      salience at or above which an event is major
 * @param lineageAfter       turns after death a person folds into the lineage
 * @param adultTurns         age of majority
 * @param marryMaxAge        oldest age at which a house still seeks a match
 * @param outgrowTurns       seasons a vassal must outgrow its liege, unhappy, before it is elevated
 * @param fealtyPermille     chance per season a small free barony swears to a strong neighbour
 * @param marryPermille      chance per season a suitable match is made
 * @param marryScore         least match score
 * @param declarePermille    war score above which a ruler declares
 * @param exhaustPermille    levy share below which both sides make white peace
 * @param witnessPermille    the same, when Starwatch witnesses
 * @param bloodLapse         turns a BLOOD claim lasts (three generations)
 * @param reachHops          farthest a war goal may lie from the attacker's land
 * @param commissionTreasury a seat's treasury, copper, below which its ruler commissions nothing
 * @param commissionPermille chance a wealthy ruler marks an occasion (coronation, victory, wedding, founding) with an
 *                           heirloom: 450, so about 70 to 120 are made in three centuries over ~40 regions
 * @param lossPermille       chance a year that a kept heirloom is lost to a mishap (fire, flood, a wreck): 2, which
 *                           with sacks and houses ending leaves 20 to 80 kept at the Wake (RealmHistoryTest)
 * @param plunderPermille    chance a sacked house's heirloom is carried off (half of those carried off are lost)
 * @param regnalPermille     chance a titled couple names a child for a dead grandparent of the house
 * @param lowOpinion         opinion at or below which a vassal counts its seasons of discontent toward revolt: -25
 *                           (was -50, which a vassal's baseline almost never reached, so no realm ever revolted; now
 *                           most 300-year runs see a few to a couple of dozen revolts and realms still stand)
 * @param factionOpinion     opinion at or below which a vassal joins a faction of the like-aggrieved: -10 (was -25)
 */
public record Tuning(int opinionPct, int allianceTurns, int truceTurns, int siegeDeadline, int artifactsPerYear,
                     int majorsPerRealm, int majorSalience, int lineageAfter, int adultTurns, int marryMaxAge,
                     int outgrowTurns, int fealtyPermille, int marryPermille, int marryScore, int declarePermille,
                     int exhaustPermille, int witnessPermille, int bloodLapse, int reachHops, long commissionTreasury,
                     int commissionPermille, int lossPermille, int plunderPermille, int regnalPermille, int lowOpinion,
                     int factionOpinion) {
    public static final Tuning DEFAULTS = new Tuning(15, 40, 8, 2, 1, 1, 50, 120, 64, 200, 8, 100, 500, 40, 200,
            400, 550, 300, 2, 20_000, 450, 2, 300, 350, -25, -10);
}
