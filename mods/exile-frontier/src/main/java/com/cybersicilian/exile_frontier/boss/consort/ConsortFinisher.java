package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Digested, the Gleam Consort's finisher (docs/bosses/finishers.md, rung 9; #3025): its swallow, faster, on a spent
 * player. The doors swing open and slam on them ({@code digest}, the seize at {@link ConsortRig#DIGEST_IMPACT}), and the
 * gel closes round them until the hold runs out. Death: "was digested by". Its verb frees them: cut them out. Breaking
 * either door (the {@code grips}) lets them go, as does a blow worth the finisher's flinch, and it spits them out.
 * Listed in {@code BossFinishers}.
 */
public final class ConsortFinisher {
    private ConsortFinisher() {
    }

    /** The grip ring's radius and how far before it the ring stands: before its doors. */
    static final double RING = 3.0, RING_FORWARD = 3.0;
    /** Where a held player hangs: in the gel behind the doors, a block and a half up. */
    static final double HOLD_FORWARD = 0.8, HOLD_UP = 1.6;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("gleam_consort", BossFinisher.Rung.LATE, RING,
            RING_FORWARD,
            BossFinisher.Grip.at(HOLD_FORWARD, HOLD_UP),
            // its own clips (gleam_consort_moves.finishers): the doors slam at 8, the gel heaves at 6
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 8, "finisher_kill", 6, "finisher_break"),
            List.of(ConsortRig.DOOR_L, ConsortRig.DOOR_R),
            (level, at) -> {
                level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), at.x, at.y + 0.5, at.z, 40, 0.8, 0.6, 0.8, 0.12);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 3.0F, 0.4F);
                BossImpact.shake(level, at, 16.0, 0.5F, 12);
            });
}
