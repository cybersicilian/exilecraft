package com.cybersicilian.exile.rules.agility;

/** Only the shared stamina wheel and training rate are configurable. */
public record AgilityConfig(
        double baseStamina,
        double staminaPerPoint,
        double armorCostPerPoint,
        double xpPerMove) {

    public static final AgilityConfig DEFAULTS = new AgilityConfig(
            100, 1.0,                       // a Stamina Vessel's +10 adds 10 to the bar
            0.02,                           // each armour point makes a move cost 2% more (full diamond, 20 points: +40%)
            6);                             // Agility XP per move done
}
