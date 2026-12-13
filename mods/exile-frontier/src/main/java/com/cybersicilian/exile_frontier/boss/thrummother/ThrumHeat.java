package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The heat ball (docs/bosses/04-thrummother.md § Resonance modes, #2651): in a Dissonant world's third phase her dances
 * alternate, strike and heat ({@link #wantHeat}). A heat dance tells like any other, its stripes orange and its buzz a
 * low sizzle, and where it lands the swarm balls the player nearest the landing ({@link #ball}). The ball's heat ramps
 * from {@link #FROM} to {@link #TO} of the victim's health a second over {@link #LIFE} ticks, then it falls apart:
 * about 27% at most. The victim moves at 80% speed and can still fight. It breaks on {@link #BREAKS} hits from anyone
 * ({@link ThrumHeatBallEntity}) or when the victim steps into smoke. One ball at a time, and the sequencer never fans
 * while one is up ({@link ThrumAttacks}).
 */
final class ThrumHeat {
    static final int LIFE = 100, BREAKS = 4, PULSE = 20;
    static final float FROM = 0.03F, TO = 0.08F;
    private static final double SLOW = -0.2;
    private static final ResourceLocation SLOWED = ExileFrontier.id("thrum_heat");

    private final ThrummotherEntity queen;
    private @Nullable ThrumHeatBallEntity ball;
    private @Nullable UUID victim;
    private int t = -1;
    private boolean lastHeat;
    /** The share of the victim's health the last ball dealt (before armour): the GameTest reads it. */
    private float dealt;
    /** The ball round the player her finisher holds ({@link ThrumFinisher}); it deals nothing itself. */
    private @Nullable ThrumHeatBallEntity held;

    ThrumHeat(ThrummotherEntity queen) {
        this.queen = queen;
    }

    boolean up() {
        return t >= 0;
    }

    float dealt() {
        return dealt;
    }

    /**
     * Server, every tick of her fight: while her finisher holds someone the swarm is balled round them, and
     * {@link ThrumFinisher#BREAKS} blows on the ball let them go ({@code finisher().free()}). The ball goes when the
     * hold ends, however it ends.
     */
    void finishing(ServerLevel level) {
        net.minecraft.server.level.ServerPlayer p = queen.finisher().held();
        boolean holding = p != null && com.cybersicilian.exile_frontier.boss.BossFinisher.pinned(p);
        if (!holding) {
            if (held != null) {
                if (!held.isRemoved()) {
                    level.sendParticles(ThrumRig.fx(ThrumRig.P_HEAT), held.getX(), held.getY() + ThrumHeatBallEntity.RADIUS,
                            held.getZ(), 30, 1.0, 1.0, 1.0, 0.1);
                    held.discard();
                }
                held = null;
            }
            return;
        }
        if (held == null || held.isRemoved()) {
            held = ThrumRegistry.HEAT_BALL.get().create(level);
            if (held == null) return;
            held.follow(p);
            level.addFreshEntity(held);
            ThrumRig.sound(level, p.position(), "heat_ball", 1.5F, 0.6F);
        }
        held.follow(p);
        if (held.hits() >= ThrumFinisher.BREAKS) queen.finisher().free();
    }

    /** Whether her finisher's ball is up: she is dancing its count, and a blow on her throws it. */
    boolean counting() {
        return held != null && !held.isRemoved();
    }

    /** Whether her next dance is a heat dance: Dissonant's third phase, no ball up, and the last one struck. */
    boolean wantHeat() {
        return queen.phase() >= 3 && queen.dissonant() && !up() && !lastHeat;
    }

    /** A dance began: heat or strike, for the alternation. */
    void danced(boolean heat) {
        lastHeat = heat;
    }

    /** A heat dance landed at {@code land}: the swarm balls the player nearest it, if any stands clear of smoke. */
    void ball(ServerLevel level, Vec3 land) {
        queen.players(ThrummotherEntity.PRESENT).stream().filter(p -> !queen.chamber().smoke(p.position()))
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(land))).ifPresent(p -> start(level, p));
    }

    /** Balls {@code p}: the ball forms round them, and they slow. */
    void start(ServerLevel level, Player p) {
        end(level);
        ThrumHeatBallEntity made = ThrumRegistry.HEAT_BALL.get().create(level);
        if (made == null) return;
        made.follow(p);
        level.addFreshEntity(made);
        ball = made;
        victim = p.getUUID();
        t = 0;
        dealt = 0.0F;
        slow(p, true);
        ThrumRig.sound(level, p.position(), "heat_ball", 1.5F, 0.6F);
    }

    /** Server, every tick of her fight: the heat pulses, and the ball breaks, cools in smoke or falls apart. */
    void tick(ServerLevel level) {
        if (t < 0) return;
        Player p = victim == null ? null : level.getPlayerByUUID(victim);
        if (p == null || !p.isAlive() || ball == null || ball.isRemoved() || ball.hits() >= BREAKS
                || queen.chamber().smoke(p.position())) {
            end(level);
            return;
        }
        ball.follow(p);
        if (++t % PULSE == 0) {
            float share = FROM + (TO - FROM) * (t / PULSE - 1) / (LIFE / PULSE - 1.0F);
            p.hurt(damage(queen), p.getMaxHealth() * share);
            dealt += share;
            ThrumRig.sound(level, p.position(), "heat_ball", 1.0F, 0.6F + 0.4F * t / LIFE);
        }
        if (t >= LIFE) end(level);
    }

    /** The ball comes apart: the victim's speed back, the bees scattering. Her death and reset end it too. */
    void end(ServerLevel level) {
        Player p = victim == null ? null : level.getPlayerByUUID(victim);
        if (p != null) slow(p, false);
        if (ball != null && !ball.isRemoved()) {
            level.sendParticles(ThrumRig.fx(ThrumRig.P_HEAT), ball.getX(), ball.getY() + ThrumHeatBallEntity.RADIUS, ball.getZ(), 30,
                    1.0, 1.0, 1.0, 0.1);
            ball.discard();
        }
        ball = null;
        victim = null;
        t = -1;
    }

    /** Her heat ({@code damage_type/thrum_heat}): never scaled by difficulty, so the ceiling holds on Hard too. */
    private static DamageSource damage(ThrummotherEntity queen) {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id("thrum_heat"));
        return new DamageSource(queen.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key),
                queen);
    }

    private static void slow(Player p, boolean on) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOWED);
        if (on) speed.addTransientModifier(new AttributeModifier(SLOWED, SLOW, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
