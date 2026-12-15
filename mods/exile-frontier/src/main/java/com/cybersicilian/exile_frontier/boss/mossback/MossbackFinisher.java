package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Rolled, the Mossback Engine's finisher (docs/bosses/finishers.md, rung 5; #3096): it rears over a spent player, comes
 * down and rolls shut round them like a pill woodlouse, and grinds them inside its plates. Death: "was rolled up by".
 * What frees them is the underside it has just turned inward: the held player is inside the curl, so every blow of
 * theirs lands on its soft body, and anyone else's does that finds the flesh between the bands or the heart;
 * {@link #UNDERSIDE} of its health struck there while it holds and it springs open
 * ({@code MossbackEngineEntity.hurtPart} calls {@code finisher().free()}). That is half what a flinch on its shell
 * takes. It rolls nobody while it burrows, lies flipped, docks or spins its Gyre: a burrow led into a pier still ends
 * any of those the old way. Nothing but its body grips, so no part breaks it. Its clips are its own
 * ({@code finisher_mark} to {@code finisher_break}, {@code tools/textures/boss_drafts/mossback_engine_moves.py}).
 * Listed in {@code BossFinishers}.
 */
public final class MossbackFinisher {
    private MossbackFinisher() {
    }

    /** Damage on its soft body while it holds, as a share of its max health, that springs it open. */
    static final float UNDERSIDE = 0.015F;
    /** The grip ring's radius and how far before it the ring stands: under its reared front. */
    static final double RING = 2.5, RING_FORWARD = 2.5;
    /** Where they are held: at its middle, inside the wheel it makes. */
    static final double HELD_UP = 0.6;
    /** Ticks into {@code finisher_seize} it has rolled shut, and into {@code finisher_kill} it bears down. */
    static final int SHUT = 12, BEAR_DOWN = 14;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("mossback_engine", BossFinisher.Rung.EARLY, RING,
            RING_FORWARD, BossFinisher.Grip.at(0.0, HELD_UP),
            new BossFinisher.Clips("finisher_mark", "finisher_seize", SHUT, "finisher_kill", BEAR_DOWN, "finisher_break"),
            List.of(),
            (level, at) -> {
                level.sendParticles(MossbackRig.fx(MossbackRig.P_CHIPS), at.x, at.y + 0.5, at.z, 30, 0.9, 0.6, 0.9, 0.12);
                level.sendParticles(MossbackRig.fx(MossbackRig.P_SPARK), at.x, at.y + 0.5, at.z, 20, 1.0, 0.5, 1.0, 0.2);
                MossbackRig.sound(level, at, "slam", 2.0F, 0.5F);
                MossbackRig.sound(level, at, "brake", 1.6F, 0.7F);
                BossImpact.shake(level, at, 14.0, 0.4F, 10);
            });
}
