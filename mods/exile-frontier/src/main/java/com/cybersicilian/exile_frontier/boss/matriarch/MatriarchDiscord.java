package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The Splinter Matriarch's phase three, Dissonant and Hollow only (docs/bosses/03-splinter-matriarch.md § Phase three;
 * #2049, #3130). At {@link #AT} of her health, whole and somewhere to start from, she screams and fires
 * {@link #STRANDS} new strands across the widest gaps the group cut in her web: their four anchor points sparkle for
 * {@link #SPARKLE} ticks, the lines fire, and she holds still to the end of the {@link #SCENE}-tick scene. Phase two
 * goes on, with three things more, each in the class that owns its move:
 * <ul>
 *   <li>the <b>harp run</b> ({@link MatriarchStrands#harp}): every standing strand plucks in turn;</li>
 *   <li>the <b>reform burst</b> ({@link MatriarchSwarm}): each reform throws a flat ring of shards at knee height;</li>
 *   <li>the <b>brood trail</b> ({@link MatriarchSwarm}): each shatter-run leaves two splinterlings behind it.</li>
 * </ul>
 * The new strands are strands like any other: their pegs snap, they pluck, and a run frays them. A reset
 * ({@link SplinterMatriarchEntity#rest}) takes her back to phase one and six strands.
 */
final class MatriarchDiscord {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** The health share where phase three begins. */
    static final float AT = 0.25F;
    /** The scene's length, how long the anchor points sparkle before the lines fire, and how many lines. */
    static final int SCENE = 60, SPARKLE = 40, STRANDS = 2;

    private final SplinterMatriarchEntity her;
    private final MatriarchWeb web;

    MatriarchDiscord(SplinterMatriarchEntity her, MatriarchWeb web) {
        this.her = her;
        this.web = web;
    }

    /** Due at a quarter health in phase two, in Dissonant or Hollow, once she is whole and has shown what she owes. */
    boolean due(ServerLevel level) {
        if (her.phase() != 2 || her.getHealth() > her.getMaxHealth() * AT || her.windingUp()
                || !(Resonance.dissonant(level.getServer()) || com.cybersicilian.exile_frontier.boss.Recurrence.evolved(her))) {
            return false;
        }
        Mode m = her.mode();
        return m == Mode.RIDE || m == Mode.FLOOR || m == Mode.WALL;
    }

    /** The scene (the entity has set phase three): her scream, the anchor points' sparkle, the two lines fired, and her hold to its end. */
    void begin(ServerLevel level) {
        her.director().clear(); // the floor is cleared for the scene: nothing she showed before lands in it
        List<MatriarchWeb.Planned> plans = new ArrayList<>();
        for (int i = 0; i < STRANDS; i++) {
            MatriarchWeb.Planned plan = web.gap(level, plans);
            if (plan != null) plans.add(plan);
        }
        Vec3 body = her.position().add(0, her.getBbHeight() * 0.5, 0);
        her.act(Act.RESTRING); // her spinnerets aim; the clip's line fires at 40, with the strands
        level.playSound(null, body.x, body.y, body.z, SoundEvents.SPIDER_DEATH, SoundSource.HOSTILE, 4.0F, 0.4F);
        level.playSound(null, body.x, body.y, body.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 4.0F, 0.5F);
        level.playSound(null, body.x, body.y, body.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 4.0F, 0.53F);
        level.sendParticles(FX.get("glint"), body.x, body.y, body.z, 40, 1.2, 1.2, 1.2, 0.15);
        BossImpact.shake(level, body, 24.0, 0.4F, 20);
        GroundTell sparkle = (l, progress) -> {
            int count = 2 + (int) (progress * 8);
            for (MatriarchWeb.Planned plan : plans) {
                Vec3 low = plan.low().at(), high = plan.high().at();
                l.sendParticles(FX.get("glint"), low.x, low.y, low.z, count, 0.3, 0.3, 0.3, 0.02);
                l.sendParticles(FX.get("glint"), high.x, high.y, high.z, count, 0.3, 0.3, 0.3, 0.02);
            }
        };
        her.windUp(SPARKLE, sparkle, () -> {
            for (MatriarchWeb.Planned plan : plans) {
                MatriarchWeb.Strand s = web.strand(web.restring(level, plan, her));
                MatriarchRider.dust(level, s, FX.get("glint"), 1);
                Vec3 at = plan.low().at();
                level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.HOSTILE, 3.0F, 0.7F);
            }
        });
        her.windUp(SCENE, null, () -> { });
    }
}
