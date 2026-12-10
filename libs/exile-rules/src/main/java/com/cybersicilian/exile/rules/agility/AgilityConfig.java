package com.cybersicilian.exile.rules.agility;

/**
 * Every tunable number of the Agility skill (design bible: Body, movement and implants; the Agility skill's unlocks in
 * {@code data/exile_core/exile/skills/agility.json}). Unlock levels are the Agility level a move needs. Stamina is
 * the movement fork's bar: a base, plus each point of the stamina bonus (Stamina Vessels and gear) times
 * {@code staminaPerPoint}.
 */
public record AgilityConfig(
        int rollLevel,
        int ledgeClimbLevel,
        int wallRunLevel,
        int slideLevel,
        int wallJumpChainLevel,
        int airDashLevel,
        int ropeSwingLevel,
        int rollCancelsFallLevel,
        int fenceHopLevel,
        double baseStamina,
        double staminaPerPoint,
        double armorCostPerPoint,
        double xpPerMove) {

    public static final AgilityConfig DEFAULTS = new AgilityConfig(
            1, 1, 20, 30, 40, 45, 60, 99,   // the bible: rolls and ledge climbs at Act 0, wall runs ~20, chains and dashes in the 40s
            10,                             // the fence hop (Jump Over Fences, #670): Act 2
            100, 1.0,                       // a Stamina Vessel's +10 adds 10 to the bar
            0.02,                           // each armour point makes a move cost 2% more (full diamond, 20 points: +40%)
            6);                             // Agility XP per move done
}
