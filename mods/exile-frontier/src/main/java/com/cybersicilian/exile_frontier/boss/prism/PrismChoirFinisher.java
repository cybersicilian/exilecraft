package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;

/**
 * Held Note, the Prism Choir's finisher (docs/bosses/finishers.md, row 19): it draws a spent player up under the heart
 * and sings one held note at them until they ring like glass and shatter. Death: "was held on a note by". Its verb
 * frees them: a mirror turned to return the note to its bell (slice 2's beam tracer calls {@code finisher().free()}
 * on any return while a player is held). Listed in {@code BossFinishers}.
 */
public final class PrismChoirFinisher {
    private PrismChoirFinisher() {
    }

    /** The grip ring's radius, under the heart, and how far below the heart's centre the held player hangs. */
    static final double RING = 3.0, HANG = -1.6;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("prism_choir", BossFinisher.Rung.LATE, RING, 0.0,
            BossFinisher.Grip.at(0.0, HANG),
            // Its own four beats, cut from held_note (prism_choir_clips.finishers, #3148): seize 10, shatter 30 in.
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 10, "finisher_kill", 30, "finisher_break"),
            List.of(),
            (level, at) -> {
                level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SHARD), at.x, at.y + 1.0, at.z,
                        40, 0.5, 0.9, 0.5, 0.15);
                level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_GLINT), at.x, at.y + 1.0, at.z,
                        16, 0.4, 0.6, 0.4, 0.05);
                BossSound.play(level, at, PrismChoirRig.S_SHATTER, 3.0F, 1.4F);
                BossImpact.shake(level, at, 12.0, 0.4F, 10);
            });
}
