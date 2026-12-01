package com.cybersicilian.exile.rules.stealth;

/**
 * How well an observer notices a target, 0 unseen to 1 plainly seen (#1429): the stronger of what it sees and what it
 * hears. {@code Sight.sees} draws the line at {@link #SEEN}.
 *
 * <p>Sight needs light on the target, the target inside the observer's view, and a clear line; distance thins it, a
 * crouch shrinks the silhouette, cover hides it. Darkness never hides someone close enough to touch. Hearing needs
 * movement: a still target makes no sound, a sprinting one in plate is heard well behind; a crouch muffles steps and
 * the Rogue's Stealth perk muffles them more. Blindness leaves only hearing; invisibility leaves a shimmer up close.
 */
public final class Notice {
    private Notice() {}

    /** The line between noticed and seen well enough to tell on someone ({@code Sight.sees}). */
    public static final double SEEN = 0.5;
    /** How far an observer sees a lit target at all, in blocks. */
    public static final double SIGHT_RANGE = 32;
    /** How far the loudest steps (a sprint in heavy plate) carry, in blocks. */
    public static final double HEARING_RANGE = 16;
    /** Within this many blocks a target is felt whatever the light (but not from behind). */
    public static final double TOUCH = 1.5;
    /** Cosine of the half-angle seen clearly (60 degrees) and of the edge of peripheral vision (about 100 degrees). */
    public static final double CLEAR_VIEW = 0.5, PERIPHERY = -0.2;
    /** How much of a lit target the edge of vision still catches. */
    public static final double PERIPHERAL = 0.35;
    /** The light a night sky gives under a full moon, as a share of daylight. */
    public static final double MOONLIGHT = 0.3;
    /** A crouch's silhouette, as a share of a standing one. */
    public static final double CROUCH_SILHOUETTE = 0.7;
    /** How much of a target an invisibility effect leaves to see. */
    public static final double SHIMMER = 0.1;
    /** A sprint's speed in blocks per tick: the loudest footsteps. */
    public static final double SPRINT = 0.28;
    /** Footstep noise kept by a crouch, and by a crouch with the Rogue's Stealth perk. */
    public static final double CROUCH_NOISE = 0.4, QUIET_NOISE = 0.15;
    /** How much of a solid block's cover a leafy one gives. */
    public static final double FOLIAGE_COVER = 0.6;

    /** The notice, 0..1: the stronger of sight and hearing. */
    public static double of(Glimpse g) {
        return Math.max(seen(g), heard(g));
    }

    public static boolean sees(Glimpse g) { return of(g) >= SEEN; }

    /** What the observer's eyes give, 0..1. */
    public static double seen(Glimpse g) {
        if (g.blind()) return 0;
        double view = view(g.facing());
        if (view <= 0) return 0;
        double light = light(g.blockLight(), g.skyLight(), g.daylight(), g.moon());
        double range = clamp01(1 - sq(g.distance() / SIGHT_RANGE));
        double touch = g.distance() <= TOUCH ? 1 : 0;
        double v = view * Math.max(light * range, touch) * open(g.cover(), g.foliage());
        if (g.sneaking()) v *= CROUCH_SILHOUETTE;
        if (g.invisible()) v *= SHIMMER;
        return clamp01(v);
    }

    /** What the observer's ears give, 0..1; nothing for a target standing still. */
    public static double heard(Glimpse g) {
        double n = noise(g.speed(), g.armour(), g.sneaking(), g.quiet());
        if (n <= 0) return 0;
        return clamp01(n * (1 - g.distance() / (HEARING_RANGE * n)));
    }

    /** How loud the target moves, 0..1: speed, the armour clanking with it, muffled by a crouch. */
    public static double noise(double speed, double armour, boolean sneaking, boolean quiet) {
        double pace = clamp01(speed / SPRINT);
        if (pace < 0.05) return 0;
        double n = pace * (0.5 + 0.5 * clamp01(armour));
        if (sneaking) n *= quiet ? QUIET_NOISE : CROUCH_NOISE;
        return clamp01(n);
    }

    /** Light on the target, 0..1: block light, or the sky's (sun by day, the moon's phase by night), whichever is more. */
    public static double light(int block, int sky, double daylight, double moon) {
        double skyGlow = clamp01(daylight) + (1 - clamp01(daylight)) * MOONLIGHT * clamp01(moon);
        return Math.max(block / 15.0, sky / 15.0 * skyGlow);
    }

    /** How much of the target the observer's view takes in by angle: 1 ahead, fading to 0 past the periphery. */
    public static double view(double facing) {
        if (facing >= CLEAR_VIEW) return 1;
        if (facing <= PERIPHERY) return 0;
        return PERIPHERAL * (facing - PERIPHERY) / (CLEAR_VIEW - PERIPHERY);
    }

    /** How much of the target cover leaves showing. */
    public static double open(double cover, double foliage) {
        return clamp01(1 - clamp01(cover) - FOLIAGE_COVER * clamp01(foliage));
    }

    private static double sq(double x) { return x * x; }

    static double clamp01(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }
}
