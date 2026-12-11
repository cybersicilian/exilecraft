package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Knighted, the Dread Queen's finisher (docs/bosses/finishers.md, side bosses): she holds a spent player up on her
 * sword over the court, then lets them fall on the dais. Death: "was knighted by". Her verb frees them: unseat any
 * rider and the held player is dropped ({@code DreadQueenEntity.unseated} calls {@code finisher().free()}). Listed in
 * {@code BossFinishers}. Its clip is the seated one; standing, she gives it seated (#3113).
 */
public final class DreadQueenFinisher {
    private DreadQueenFinisher() {
    }

    /** The grip ring's radius and how far before her it stands: where the sword reaches. */
    static final double RING = 2.0, RING_FORWARD = 2.5;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("dread_queen", BossFinisher.Rung.MID, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 3.5),
            // Its own four beats, cut from knight (dread_queen_clips.finishers, #3157): seize 12, the dubbing 24 in.
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 12, "finisher_kill", 24, "finisher_break"),
            List.of(DreadQueenRig.SWORD_BLADE),
            (level, at) -> {
                level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_DUST), at.x, at.y + 0.2, at.z, 30, 0.6, 0.2, 0.6, 0.06);
                level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), at.x, at.y + 0.5, at.z, 16, 0.4, 0.4, 0.4, 0.02);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.0F, 0.5F);
                BossImpact.shake(level, at, 12.0, 0.4F, 12);
            });
}
