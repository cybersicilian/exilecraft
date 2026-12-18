package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;

/**
 * Forgotten, the Lich Lord's finisher (docs/bosses/finishers.md, side bosses): a cage of ribs closes on a spent player
 * and they fade while the others watch. Death: "was forgotten by". His verb frees them: anyone on their side stepping
 * within {@link #FREES} blocks ({@code LichLordEntity} asks {@link Company} each tick and calls {@code finisher().free()}).
 * Listed in {@code BossFinishers}. No clips of its own while he borrows the Dread Lich's model.
 */
public final class LichLordFinisher {
    private LichLordFinisher() {
    }

    static final double RING = 2.0, RING_FORWARD = 3.5, FREES = 2.0;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("lich_lord", BossFinisher.Rung.MID, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, 0.2),
            new BossFinisher.Clips(null, null, 10, null, 6, null),
            List.of(LichLordRig.ASKING_HAND),
            (level, at) -> {
                level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), at.x, at.y + 0.8, at.z, 40, 0.5, 0.9, 0.5, 0.04);
                BossSound.play(level, at, LichLordRig.S_BANISH, 3.0F, 0.6F);
                BossImpact.shake(level, at, 12.0, 0.4F, 12);
            });
}
