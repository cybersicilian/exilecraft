package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;

/**
 * Counted Out, the Archon's finisher (docs/bosses/finishers.md, row 22): he counts a spent player down on his raised
 * hand, and at zero the pods put them back to nothing. Death: "was counted out by". Its verb frees them: anyone standing
 * on the held player's own mark (their put-back point) when the count ends, and the Count puts them back there instead
 * (slice 2's patterns call {@code finisher().free()}). Listed in {@code BossFinishers}.
 */
public final class ArchonFinisher {
    private ArchonFinisher() {
    }

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("archon", BossFinisher.Rung.LATE, 2.5, 2.0,
            BossFinisher.Grip.at(2.0, 0.6),
            // His own four beats, cut from counted_out (archon_clips.finishers, #3148): seize 12, the fist closing 36 in.
            new BossFinisher.Clips("finisher_mark", "finisher_seize", 12, "finisher_kill", 36, "finisher_break"),
            List.of(),
            (level, at) -> {
                level.sendParticles(ArchonRig.fx(ArchonRig.P_LAMP), at.x, at.y + 1.0, at.z, 30, 0.4, 0.9, 0.4, 0.08);
                level.sendParticles(ArchonRig.fx(ArchonRig.P_RIME), at.x, at.y + 1.0, at.z, 20, 0.5, 0.9, 0.5, 0.05);
                BossSound.play(level, at, ArchonRig.S_PUT_BACK, 3.0F, 0.6F);
                BossImpact.shake(level, at, 10.0, 0.3F, 8);
            });
}
