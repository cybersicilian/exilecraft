package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;

/**
 * Heat Ball, the Thrummother's finisher (docs/bosses/finishers.md, rung 4; #3093): she pipes, sends the swarm onto a
 * spent player before her, and it balls them where they hang and buzzes until it cooks them, as bees ball a hornet.
 * Death: "was balled by". The ball is the one her Dissonant heat dance makes ({@link ThrumHeatBallEntity}), drawn
 * round the held player by {@link ThrumHeat#finishing}. Her verb in reverse frees them: she dances the ball's count
 * while it cooks, so a blow on her from any player through the hold throws the count and the swarm scatters
 * ({@code ThrummotherEntity.hurt}); so do {@link #BREAKS} blows on the ball itself, which the held player, inside it,
 * can land. She balls nobody under her coat of bees, in her cluster, on the wing, mid-dance or with a heat ball
 * already up. Nothing of hers grips, so no part breaks it. Its clips are her fight's until her model's next pass gives
 * her own. Listed in {@code BossFinishers}.
 */
public final class ThrumFinisher {
    private ThrumFinisher() {
    }

    /** Blows on the ball that break it: one fewer than the Dissonant ball's four, for a hold a spent player is in. */
    static final int BREAKS = 3;
    /** The grip ring's radius and how far before her it stands: where her piping points the swarm. */
    static final double RING = 2.5, RING_FORWARD = 4.0;
    /** Where the ball holds them: before her, lifted off the comb. */
    static final double HELD_UP = 0.6;
    /** Ticks into {@code launch} the swarm is on them, and into {@code buzz_fast} the last buzz lands. */
    static final int ON_THEM = 8, LAST_BUZZ = 4;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("thrummother", BossFinisher.Rung.EARLY, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, HELD_UP),
            new BossFinisher.Clips(ThrumRig.PIPE, ThrumRig.LAUNCH, ON_THEM, ThrumRig.BUZZ_FAST, LAST_BUZZ, ThrumRig.DANCE_TURN),
            List.of(),
            (level, at) -> {
                level.sendParticles(ThrumRig.fx(ThrumRig.P_HEAT), at.x, at.y + 0.8, at.z, 40, 0.9, 0.9, 0.9, 0.12);
                level.sendParticles(ThrumRig.fx(ThrumRig.P_SWARM), at.x, at.y + 0.8, at.z, 30, 1.2, 1.0, 1.2, 0.2);
                ThrumRig.sound(level, at, "heat_ball", 2.0F, 1.0F);
                BossImpact.shake(level, at, 10.0, 0.3F, 8);
            });
}
