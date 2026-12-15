package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/**
 * The Summons (docs/bosses/23-kaplan.md § Phase 4; #1942 slice 2, not compiled). In phase four, every {@link #EVERY}
 * ticks, he turns to the throne, plants himself and calls on the keep: the ten bands on the throne's back light one
 * by one over {@link #KNEEL} ticks while the hum rises, and the Axe and the Hand are still. He is planted, so a bay
 * ready under him is a Fall. Three things break it: bringing him low or dropping him; a trespasser on the dais; or
 * {@link #HEAD} of his health dealt to his head. If the tenth band lights, the keep answers: over {@link #ANSWER}
 * ticks the chains run out and the Span is re-laid whole, every key re-pegged. It costs the floor you prepared,
 * never a life.
 *
 * <p>While he kneels only the fire rains ({@link KaplanClamp}). He plants facing the throne with the plant clip; the
 * knee-down pose to the throne is art owed.
 */
final class KaplanSummons {
    static final int EVERY = 1800, KNEEL = 200, BANDS = 10, ANSWER = 100, FROM_PHASE = 4;
    /** In Dissonant it comes every sixty seconds. */
    static final int EVERY_DISSONANT = 1200;
    static final float HEAD = 0.06F;
    /** A blow counts on his head when it comes from this share of his height or higher. */
    static final double HEAD_FROM = 0.72;

    private final KaplanEntity him;
    private int in = EVERY;
    /** Ticks into the call, or -1; past {@link #KNEEL} the keep is answering. */
    private int at = -1;
    private float head;

    KaplanSummons(KaplanEntity him) {
        this.him = him;
    }

    boolean calling() {
        return at >= 0;
    }

    /** Bands lit so far. */
    int bands() {
        return at < 0 ? 0 : Math.min(BANDS, at * BANDS / KNEEL);
    }

    void reset() {
        at = -1;
        in = EVERY;
        head = 0.0F;
    }

    /** Brought low, dropped, or a trespasser: the call is cut off. */
    void broken(ServerLevel level) {
        if (at < 0) return;
        if (at < KNEEL) BossSound.play(level, him.arena().throne(), "entity.kaplan.axe_wrench", 4.0F, 0.6F);
        reset();
    }

    /** Server, each tick he stands. True while he calls: the Axe and the Hand are still and he does not stride. */
    boolean tick(ServerLevel level, boolean trespasser, boolean busy) {
        if (him.phase() < FROM_PHASE) return false;
        if (at < 0) {
            if (com.cybersicilian.exile_frontier.boss.Resonance.dissonant(level.getServer())) in = Math.min(in, EVERY_DISSONANT);
            if (--in > 0 || busy) return false;
            at = 0;
            head = 0.0F;
            him.stride().plant(false); // toward the throne
            KaplanBody.cue(him, KaplanBody.Cue.PLANT);
            BossSound.play(level, him.feetAt(), "entity.kaplan.plant", 5.0F, 0.5F);
            return true;
        }
        if (trespasser && at < KNEEL) {
            broken(level);
            return false;
        }
        at++;
        Vec3 throne = him.arena().throne();
        if (at <= KNEEL && at % (KNEEL / BANDS) == 0) { // a band lights, and the hum rises with it
            int band = at / (KNEEL / BANDS);
            level.sendParticles(ParticleTypes.FLAME, throne.x, throne.y + band * 1.5, throne.z, 30, 2.5, 0.1, 0.2, 0.01);
            BossSound.play(level, throne, "entity.kaplan.breath", 5.0F, 0.5F + band * 0.08F);
        }
        if (at == KNEEL) BossSound.play(level, throne, "entity.kaplan.cage_chain", 6.0F, 0.5F);
        if (at >= KNEEL + ANSWER) {
            him.bays().restoreAll(level, true); // the keep answers: the Span whole, every key re-pegged
            reset();
            return false;
        }
        return true;
    }

    /** A blow landed while he calls: one to his head counts toward breaking it. True when it broke the call. */
    boolean struck(ServerLevel level, DamageSource source, float amount) {
        if (at < 0 || at >= KNEEL) return false;
        Vec3 from = source.getSourcePosition();
        if (from == null || from.y < him.getY() + KaplanEntity.HEIGHT * HEAD_FROM) return false;
        head += amount;
        if (head < him.getMaxHealth() * HEAD) return false;
        broken(level);
        return true;
    }
}
