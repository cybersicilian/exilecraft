package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Entomb, the Dread Lich's finisher (docs/bosses/finishers.md, side bosses): he points the staff at a spent player and
 * the grave fire drags them down under his feet; the earth shuts over them. Death: "was entombed by". His verb frees
 * them: shut any lid in the court and the held player is thrown out ({@code DreadLichEntity.lidShut} calls
 * {@code finisher().free()}). Listed in {@code BossFinishers}.
 */
public final class DreadLichFinisher {
    private DreadLichFinisher() {
    }

    /** The grip ring's radius and how far before him it stands: where the staff points. */
    static final double RING = 2.0, RING_FORWARD = 2.5;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("dread_lich", BossFinisher.Rung.MID, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, -1.2),
            // Its own four beats, cut from entomb (dread_lich_clips.finishers, #3157): seize 10, the lid shut 6 in.
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 10, "finisher_kill", 6, "finisher_break"),
            List.of(DreadLichRig.STAFF),
            (level, at) -> {
                level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), at.x, at.y + 0.2, at.z, 30, 0.6, 0.2, 0.6, 0.06);
                level.sendParticles(DreadLichRig.fx(DreadLichRig.P_FIRE), at.x, at.y + 0.5, at.z, 16, 0.4, 0.4, 0.4, 0.02);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GRAVEL_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
                BossImpact.shake(level, at, 12.0, 0.4F, 12);
            });
}
