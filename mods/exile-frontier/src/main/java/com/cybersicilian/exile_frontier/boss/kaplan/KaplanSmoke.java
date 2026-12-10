package com.cybersicilian.exile_frontier.boss.kaplan;

import org.jetbrains.annotations.Nullable;

/**
 * The smoke Kaplan's clamp puffs (docs/bosses/23-kaplan.md, Attacks: smoke is the phase). His clips throw it white
 * ({@code kaplan_rig.effects}); as it is thrown it takes his phase's colour: white while the stack still steams, yellow
 * as the burn draws hot, thin blue when it is nearly done, none once the clamp is gone and the fire open. A stoker
 * tipped into the clamp makes him <b>Flared</b> for {@link #FLARED_TICKS} ticks: the smoke goes brown-black at any phase,
 * and his Clamp attacks throw twice as much (#1942 wires the stokers and the doubling; {@link #flared} is what they
 * read). Flared is cued to every watching client by entity event {@link #FLARE_EVENT}, and kept on both sides by game
 * time.
 */
final class KaplanSmoke {
    /** Entity event: he is Flared (after his clips' 70 to 96). */
    static final byte FLARE_EVENT = 97;
    static final int FLARED_TICKS = 300;
    /** The smoke his clips puff from the clamp's vents. */
    static final String WHITE = "exile_frontier:kaplan/smoke_white";
    static final String BROWN = "exile_frontier:kaplan/smoke_brown";

    private long flaredUntil = Long.MIN_VALUE;

    /** Server: a stoker got through. Flared from now, on every client watching him too. */
    void flare(KaplanEntity him) {
        flaredUntil = him.level().getGameTime() + FLARED_TICKS;
        him.level().broadcastEntityEvent(him, FLARE_EVENT);
    }

    /** Whether he is Flared now: the smoke brown-black, the Clamp's throws doubled. */
    boolean flared(KaplanEntity him) {
        return him.level().getGameTime() < flaredUntil;
    }

    /** Client: entity event {@code id} if it is the flare. True when it was. */
    boolean play(KaplanEntity him, byte id) {
        if (id != FLARE_EVENT) return false;
        flaredUntil = him.level().getGameTime() + FLARED_TICKS;
        return true;
    }

    /** The particle {@code effect} becomes as he throws it ({@code FxSwap}): the smoke takes his phase or Flared. */
    @Nullable String swap(KaplanEntity him, String effect) {
        if (!effect.equals(WHITE)) return effect;
        if (flared(him)) return BROWN;
        return switch (him.phase()) {
            case 1 -> effect;
            case 2 -> "exile_frontier:kaplan/smoke_yellow";
            case 3 -> "exile_frontier:kaplan/smoke_blue";
            default -> null;
        };
    }
}
