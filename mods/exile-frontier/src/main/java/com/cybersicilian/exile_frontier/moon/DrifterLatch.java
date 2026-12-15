package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_core.body.SicknessSources;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Airleech's verb (#2654): <b>drain air</b>. It drifts in; within {@link #REACH} it hangs still and hums for
 * {@link #LUNGE} ticks (the tell: it glows and its hum rises), then latches onto its host's back if the host is still
 * within reach. Latched, it drinks once a second: {@link #SIPS} of whatever worn air the suit draws on (a backtank under
 * a diving or space helmet, a Tinkers tank of oxygen: Exile Core's {@code SicknessSources.drain} on
 * {@code #exile_core:air_supplies}), or, with no suit air to drink, {@link #BREATH} of the host's own breath. Any blow
 * on it, the host's or a companion's, knocks it off ({@link #struck}); it waits {@link #COOLDOWN} before trying again.
 */
final class DrifterLatch extends Goal {
    static final int LUNGE = 15, COOLDOWN = 60, SIP_EVERY = 20, SIPS = 5, BREATH = 30;
    static final double REACH = 3.0, HOLD = 4.0;

    private final DrifterEntity leech;
    private int lunge = -1, cooldown, sip;
    private @Nullable LivingEntity host;
    private boolean latched;

    DrifterLatch(DrifterEntity leech) {
        this.leech = leech;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = leech.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = latched ? host : leech.getTarget();
        return target != null && target.isAlive() && leech.isAlive() && cooldown == 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (latched) {
            hold();
            return;
        }
        LivingEntity target = leech.getTarget();
        if (target == null) return;
        if (lunge < 0) {
            if (leech.distanceTo(target) > REACH) {
                leech.getMoveControl().setWantedPosition(target.getX(), target.getEyeY() - 0.4, target.getZ(), leech.drift());
                return;
            }
            hum();
            // The hum starts on this tick and is counted from the next: counted down here too, it latched LUNGE - 1
            // ticks after its tell began (14, under the 15 its tell is meant to give; GameTest, 2026-12-15).
            leech.face(target.getEyePosition());
            leech.setDeltaMovement(Vec3.ZERO);
            return;
        }
        leech.face(target.getEyePosition());
        leech.setDeltaMovement(Vec3.ZERO);
        if (--lunge > 0) return;
        lunge = -1;
        if (leech.distanceTo(target) <= REACH + 0.5) latch(target);
        else cooldown = COOLDOWN / 2;
    }

    /** The tell: it hangs still and hums for {@link #LUNGE} ticks. */
    void hum() {
        lunge = LUNGE;
        leech.tell();
        leech.playSound(SoundEvents.BEACON_AMBIENT, 1.0F, 1.8F);
    }

    /** Latches onto {@code onto}: from now it rides its back and drinks. */
    void latch(LivingEntity onto) {
        host = onto;
        latched = true;
        sip = 0;
        leech.act();
        leech.playSound(SoundEvents.SLIME_ATTACK, 1.0F, 1.6F);
        leech.strike(onto, 1.0F);
    }

    private void hold() {
        if (host == null || !host.isAlive() || leech.distanceTo(host) > HOLD + 4.0) {
            letGo(false);
            return;
        }
        Vec3 back = host.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(-0.45);
        leech.setPos(host.getX() + back.x, host.getY() + host.getBbHeight() * 0.65, host.getZ() + back.z);
        leech.setDeltaMovement(Vec3.ZERO);
        leech.face(host.getEyePosition());
        if (++sip >= SIP_EVERY) {
            sip = 0;
            drink(host);
        }
    }

    /** One sip: suit air if the host wears any, else its own breath. */
    void drink(LivingEntity from) {
        boolean suit = from instanceof ServerPlayer p && SicknessSources.drain(p, SicknessSources.AIR_SUPPLIES, SIPS);
        if (!suit) from.setAirSupply(Math.max(-19, from.getAirSupply() - BREATH));
        if (leech.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, from.getX(), from.getEyeY(), from.getZ(), 6, 0.3, 0.2, 0.3, 0.02);
        }
        leech.playSound(SoundEvents.HONEY_DRINK, 0.8F, 0.5F);
    }

    /** A blow landed on it: it lets go and is thrown off. */
    void struck() {
        if (latched) letGo(true);
    }

    private void letGo(boolean thrown) {
        if (thrown && host != null) {
            Vec3 away = leech.position().subtract(host.position()).multiply(1.0, 0.0, 1.0);
            Vec3 push = away.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.3, 0.0) : away.normalize().scale(0.6).add(0.0, 0.3, 0.0);
            leech.setDeltaMovement(push);
            leech.hasImpulse = true;
        }
        latched = false;
        host = null;
        cooldown = COOLDOWN;
    }

    @Override
    public void stop() {
        if (latched) letGo(false);
        lunge = -1;
    }

    /** GameTests and the leech's own blows: whether it rides a host now. */
    boolean latched() {
        return latched;
    }

    boolean humming() {
        return lunge > 0;
    }
}
