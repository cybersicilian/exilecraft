package com.cybersicilian.exile.rules;

import java.util.Locale;
import java.util.Optional;

/**
 * The attribute pick every character level gives (Skills and perks tab). Attributes are only health, stamina, carry
 * weight, mana and Resonance capacity; damage, crit and armour come from combat skills, never from attributes.
 */
public enum Attribute {
    /** +1 health to every limb. */
    VITALITY(1, 0, 0, 0, 0),
    /** +10 stamina and +5 carry weight. */
    STAMINA(0, 10, 5, 0, 0),
    /** +10 mana and a little more Resonance capacity. */
    FOCUS(0, 0, 0, 10, 5);

    public final int limbHealth;
    public final int stamina;
    public final int carry;
    public final int mana;
    public final int resonance;

    Attribute(int limbHealth, int stamina, int carry, int mana, int resonance) {
        this.limbHealth = limbHealth;
        this.stamina = stamina;
        this.carry = carry;
        this.mana = mana;
        this.resonance = resonance;
    }

    /**
     * Where raises of one attribute start to tell less (Ian, 2026-12-04: "diminishing returns, but still sufficient
     * returns it is worthwhile"; difficulty scaling answers what is left). The nth raise is worth
     * sqrt(KNEE / (KNEE + n)) of the first: the 100th 0.71, the 300th 0.5, the 1,000th 0.3, so a raise always counts.
     */
    public static final double KNEE = 100;

    /** What {@code raises} raises of one attribute are worth, counted in first raises (240 raises are worth 169). */
    public static double worth(int raises) {
        if (raises <= 0) return 0;
        return 2 * Math.sqrt(KNEE) * (Math.sqrt(KNEE + raises) - Math.sqrt(KNEE));
    }

    /** {@link #worth} of {@code raises} raises at {@code per} a raise, to the nearest whole point. */
    public static int points(int raises, int per) { return (int) Math.round(worth(raises) * per); }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<Attribute> byId(String id) {
        try {
            return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
