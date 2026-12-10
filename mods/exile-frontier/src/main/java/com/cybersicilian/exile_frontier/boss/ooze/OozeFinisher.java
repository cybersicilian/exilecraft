package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Subsume, the Ooze Regent's finisher (docs/bosses/finishers.md, rung 2): it rears, its front gaping, flows over a spent
 * player and gulps them back to its middle, where they hang beside the beating nucleus; then it clenches round them.
 * Death: "was subsumed by". Its verb frees them: the held player is inside ({@link OozeInside} counts a pinned player
 * in), so their own blows on the nucleus land, as do a diver's; {@link #SPIT_AT} of its health struck on the nucleus
 * from inside and it spits them out ({@code OozeRegentEntity.hurtPart} calls {@code finisher().free()}, and
 * {@link OozeInside} throws a let-go player out of its front). Nothing grips but the gel, so no part breaks it.
 * Listed in {@code BossFinishers} (#3023).
 */
public final class OozeFinisher {
    private OozeFinisher() {
    }

    /** Nucleus damage from inside, as a share of its max health, that spits the held player out. */
    static final float SPIT_AT = 0.03F;
    /** The grip ring's radius and how far before it the ring stands: under its gaping front. */
    static final double RING = 1.5, RING_FORWARD = 3.5;
    /** Ticks into {@code subsume} its gulp closes, and into {@code subsume_kill} its clench lands (the clips' impacts). */
    static final int GULP = 28, CLENCH = 20;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("ooze_regent", BossFinisher.Rung.EARLY, RING,
            RING_FORWARD, BossFinisher.Grip.at(0.0, 1.0),
            new BossFinisher.Clips(null, OozeRig.SUBSUME, GULP, OozeRig.SUBSUME_KILL, CLENCH, OozeRig.EXPEL),
            List.of(),
            (level, at) -> {
                level.sendParticles(OozeRig.fx(OozeRig.P_GLOB), at.x, at.y, at.z, 24, 0.8, 0.6, 0.8, 0.12);
                level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), at.x, at.y + 0.5, at.z, 16, 0.5, 0.8, 0.5, 0.05);
                OozeRig.sound(level, at, "clench", 2.0F, 0.6F);
                OozeRig.sound(level, at, "gulp", 1.6F, 0.7F);
                BossImpact.shake(level, at, 12.0, 0.4F, 10);
            });
}
