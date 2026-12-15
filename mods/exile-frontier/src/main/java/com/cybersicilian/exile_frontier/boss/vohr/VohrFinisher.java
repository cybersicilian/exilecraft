package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;

/**
 * Curtain Call, Vohr Ym Terat's finisher (docs/bosses/finishers.md, side bosses; #2069): she draws the gold spike up out
 * of her shadow and lifts a spent player on it ({@code pierce}, the grip {@link #SEIZE} ticks in), then reaps along her
 * shadow, over them ({@code shadow_reap}, the kill on its blow frame). Death: "took their curtain call with". Her verb
 * frees them: move the light. She only reaches for someone her shadow lies over, and once the key light is moved,
 * placed or carried so that her shadow falls off the held player for {@link #OFF} ticks, the reap has nobody under it
 * and she lets go, hanging Unpaid as after any empty reap ({@code VohrYmTeratEntity.curtain} calls
 * {@code finisher().free()}). Snapping the spike drops them too. She has no finisher in the Dissonant encore or once
 * the spike or her throwing hand is broken: the spike stays in her shadow ({@link VohrBody#canPierce}). Its own finisher
 * clips are the model's next pass; it borrows her fight's until then. Listed in {@code BossFinishers}.
 */
public final class VohrFinisher {
    private VohrFinisher() {
    }

    /** The grip ring's radius and how far before her it stands: at the spike's point, inside her sweep. */
    static final double RING = 2.5, RING_FORWARD = 2.0;
    /** Where they hang on the spike: before her, at her waist. */
    static final double LIFT = 2.5;
    /** Ticks into the pierce clip the spike is up out of her shadow and under them. */
    static final int SEIZE = 12;
    /** Ticks her shadow must lie off the held player before she lets go: a flicker of the light is not a move. */
    static final int OFF = 5;

    public static final BossFinisher.Spec SPEC = new BossFinisher.Spec("vohr_ym_terat", BossFinisher.Rung.LATE, RING,
            RING_FORWARD, BossFinisher.Grip.at(RING_FORWARD, LIFT),
            new BossFinisher.Clips(null, VohrYmTeratEntity.Act.PIERCE.clip, SEIZE, VohrYmTeratEntity.Act.REAP.clip,
                    VohrAttacks.REAP_TELL, VohrYmTeratEntity.Act.UNPAID.clip),
            List.of("spike"),
            (level, at) -> {
                level.sendParticles(VohrShadow.FX.get("reap"), at.x, at.y, at.z, 24, 0.5, 0.9, 0.5, 0.05);
                level.sendParticles(VohrShadow.FX.get("ink"), at.x, at.y - 1.0, at.z, 30, 0.8, 0.3, 0.8, 0.04);
                level.sendParticles(VohrShadow.FX.get("fare"), at.x, at.y + 0.5, at.z, 6, 0.3, 0.4, 0.3, 0.02);
                BossSound.play(level, at, "entity.vohr_ym_terat.fare", 3.0F, 0.6F);
                BossImpact.shake(level, at, 16.0, 0.4F, 10);
            });
}
