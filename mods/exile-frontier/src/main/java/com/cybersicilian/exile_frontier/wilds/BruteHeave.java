package com.cybersicilian.exile_frontier.wilds;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Stump Brute's verb (#2487): <b>uproot</b>. It digs its claws in for {@link #DIG} ticks, the ground bulging and
 * crumbling under them (the tell), then heaves a clod of earth and roots at the <i>farthest</i> player it can see
 * within {@link #MAX} blocks: the one hanging back with a bow, not the one in its face. The clod flies for
 * {@link #FLIGHT} ticks to where that player stood when the Brute dug in, and whoever is within {@link #BURST} of
 * where it lands is struck and slowed by the dirt; moving while it digs is the answer.
 *
 * <p>The clod is no entity: it is drawn as earth falling along its arc, and lands as a burst. With its claws broken
 * ({@link WildParts#CLAWS}) the Brute has nothing to dig with and only swings.
 */
final class BruteHeave extends Goal {
    static final int DIG = 25, FLIGHT = 20, COOLDOWN = 100, MIRED = 40;
    static final double MIN = 5.0, MAX = 16.0, BURST = 2.0, ARC = 4.0;

    private final RootlingEntity brute;
    private int dig, flight, cooldown;
    private boolean thrown, over = true;
    private @Nullable Vec3 mark, from;

    BruteHeave(RootlingEntity brute) {
        this.brute = brute;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** The farthest player it can see between {@link #MIN} and {@link #MAX} blocks, or null. */
    @Nullable Player farthest() {
        Vec3 at = brute.position();
        return brute.level().getEntitiesOfClass(Player.class, new AABB(at, at).inflate(MAX, 8.0, MAX),
                        p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && brute.distanceTo(p) >= MIN
                                && brute.distanceTo(p) <= MAX && brute.getSensing().hasLineOfSight(p)).stream()
                .max(Comparator.comparingDouble(brute::distanceTo)).orElse(null);
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = brute.getTarget();
        return target != null && target.isAlive() && brute.onGround() && !brute.broken(WildParts.CLAWS) && farthest() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && brute.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        Player far = farthest();
        if (far != null) dig(far.position());
        else over = true;
    }

    /** Digs in and fixes the clod's landing on {@code at}: the start of a heave. Also the GameTests' way in. */
    void dig(Vec3 at) {
        mark = at;
        dig = DIG;
        flight = 0;
        thrown = over = false;
        brute.getNavigation().stop();
        brute.tell();
        brute.playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.2F, 0.5F);
    }

    @Override
    public void tick() {
        if (mark == null) {
            over = true;
            return;
        }
        if (!thrown) {
            brute.face(mark);
            if (dig % 4 == 0) brute.puff(earth(), brute.position().add(0.0, 0.1, 0.0), 6, 0.5);
            if (--dig > 0) return;
            if (brute.broken(WildParts.CLAWS)) { // broken while it dug: nothing comes up
                over = true;
                return;
            }
            thrown = true;
            from = brute.position().add(0.0, brute.getBbHeight(), 0.0);
            brute.act();
            brute.playSound(SoundEvents.ROOTED_DIRT_PLACE, 1.5F, 0.5F);
            return;
        }
        flight++;
        double t = (double) flight / FLIGHT;
        Vec3 at = from.lerp(mark, t).add(0.0, Math.sin(Math.PI * t) * ARC, 0.0);
        brute.puff(earth(), at, 5, 0.25);
        if (flight >= FLIGHT) land();
    }

    private void land() {
        over = true;
        brute.puff(earth(), mark.add(0.0, 0.2, 0.0), 40, BURST * 0.5);
        brute.level().playSound(null, mark.x, mark.y, mark.z, SoundEvents.ROOTED_DIRT_BREAK, brute.getSoundSource(), 1.5F, 0.6F);
        for (Player p : brute.playersNear(mark, BURST, 2.0)) {
            if (brute.strike(p, 1.0F)) {
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, MIRED, 1), brute);
            }
        }
    }

    private static BlockParticleOption earth() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
    }

    @Override
    public void stop() {
        mark = null;
        over = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still digging in, and whether the heave is over. */
    boolean digging() {
        return !over && !thrown;
    }

    boolean over() {
        return over;
    }
}
