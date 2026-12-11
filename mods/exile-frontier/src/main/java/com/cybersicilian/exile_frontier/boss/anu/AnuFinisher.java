package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Weighed, Anu's finisher (docs/bosses/finishers.md, side bosses): he lifts a spent player into his heart's pan and
 * lets the beam drop; the pan slams them into the floor under the heart's weight. Death: "was weighed by". His verb
 * frees them: ground the feather's pan instead (tip the beam the other way), and the heart's pan swings up and throws
 * them out ({@code AnuScales.ground} calls {@code finisher().free()}). Listed in {@code BossFinishers}.
 */
public final class AnuFinisher {
    private AnuFinisher() {
    }

    /** The grip ring's radius and how far before him it stands: under the heart's pan, off his left shoulder. */
    static final double RING = 2.5, RING_FORWARD = 1.0;
    /** Ticks into the ground clip the pan meets the floor. */
    static final int GROUND_IMPACT = 18;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("anu", BossFinisher.Rung.MID, RING, RING_FORWARD,
            BossFinisher.Grip.bone(AnuRig.PAN_L, "finisher_seize", GROUND_IMPACT, RING_FORWARD, 0.0),
            // Its own four beats (anu_clips.finishers, #3157): the seize ends where the pan meets the floor, kill 6 in.
            new BossFinisher.Clips("finisher_mark", "finisher_seize", GROUND_IMPACT, "finisher_kill", 6, "finisher_break"),
            List.of(AnuRig.PAN_L),
            (level, at) -> {
                level.sendParticles(AnuRig.fx(AnuRig.P_ASH), at.x, at.y + 0.3, at.z, 40, 0.8, 0.2, 0.8, 0.08);
                level.sendParticles(AnuRig.fx(AnuRig.P_FEATHER), at.x, at.y + 1.0, at.z, 8, 0.6, 0.4, 0.6, 0.01);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3.0F, 0.5F);
                BossImpact.shake(level, at, 16.0, 0.6F, 14);
            });
}
