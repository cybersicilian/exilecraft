package com.cybersicilian.exile.rules.alchemy;

/**
 * Every tunable alchemy number that is not a skill unlock (Alchemy tab; first draft, starting values). Skill unlock
 * levels live in {@link AlchemySkill}, as the Skills and perks tab gives them.
 *
 * @param ungroundScale     share of its full path an unground ingredient moves the marker
 * @param grindStep         grind gained per turn of the pestle (0 unground, 1 fully ground)
 * @param stirStep          map units one stir of the paddle moves the marker
 * @param fineStirStep      the same with the Steady Paddle perk
 * @param ladleStep         map units one ladle of water pulls the marker toward the centre
 * @param heatPumps         bellows pumps on one node that brew its effect
 * @param maxEffects        effects one brew can hold
 * @param compoundLoreEffects effects with the Compound Lore perk
 * @param gradeStrong       landing accuracy (1 at the node centre, 0 at its edge) for grade III
 * @param gradeGood         landing accuracy for grade II
 * @param deadCentre        share of the node's catch radius that counts as dead centre (masterwork at 99)
 * @param maxGrade          highest grade after every bonus
 * @param potencyPerGrade   extra strength per grade above I
 * @param masterworkDuration duration multiplier of a masterwork
 * @param vialsPerBrew      vials one brew fills
 * @param deepPotVials      vials with the Deep Pot perk
 * @param recipeCardShare   share of full XP for repeating a recipe card by hand
 * @param sludgeXp          XP for a hand-steered brew that curdled into sludge
 * @param finishXp          XP for each finish added at the rack
 * @param saltSamples       points checked along a salt's arc for curdle patches
 * @param blendFloor        field strength a node needs at the marker to blend into a brew beside the strongest field
 */
public record AlchemyConfig(
        double ungroundScale,
        double grindStep,
        double stirStep,
        double fineStirStep,
        double ladleStep,
        int heatPumps,
        int maxEffects,
        int compoundLoreEffects,
        double gradeStrong,
        double gradeGood,
        double deadCentre,
        int maxGrade,
        double potencyPerGrade,
        double masterworkDuration,
        int vialsPerBrew,
        int deepPotVials,
        double recipeCardShare,
        double sludgeXp,
        double finishXp,
        int saltSamples,
        double blendFloor) {

    public static final AlchemyConfig DEFAULTS = new AlchemyConfig(
            0.35, 0.25,
            1.0, 0.5,
            1.0,
            3,
            3, 4,
            0.85, 0.45, 0.10,
            5, 0.25, 2.0,
            3, 6,
            0.15, 4.0, 2.0,
            16,
            0.25);
}
