package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Hoof-Pinned, the Selenarch's finisher (docs/bosses/finishers.md, rung 9): it rears over a spent player and brings a
 * forehoof down on them, then grinds them into the regolith. Death: "was hoof-pinned by". Its verb frees them: any push
 * that moves it lifts the hoof and skids it off ({@code SelenarchEntity.moved} calls {@code finisher().free()}), and
 * rearing is light, so a heavy hit while it rears moves it fully. Listed in {@code BossFinishers}.
 */
public final class SelenarchFinisher {
    private SelenarchFinisher() {
    }

    /** The grip ring's radius and how far before it the ring stands: under its forehoof. */
    static final double RING = 3.0, RING_FORWARD = 4.5;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("selenarch", BossFinisher.Rung.LATE, RING,
            RING_FORWARD,
            BossFinisher.Grip.bone(SelenarchRig.HOOF_FL, SelenarchRig.HOOF_PIN, SelenarchRig.HOOF_PIN_IMPACT, RING_FORWARD, 0.0),
            new BossFinisher.Clips(null, SelenarchRig.HOOF_PIN, SelenarchRig.HOOF_PIN_IMPACT, null, 0, SelenarchRig.SKID),
            List.of(),
            (level, at) -> {
                level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), at.x, at.y + 0.3, at.z,
                        40, 1.0, 0.2, 1.0, 0.15);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.BASALT_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
                BossImpact.shake(level, at, 16.0, 0.6F, 14);
            });
}
