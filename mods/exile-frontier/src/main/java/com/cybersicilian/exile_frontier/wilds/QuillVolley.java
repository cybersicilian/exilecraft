package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Quillcaster's verb (#2487): the <b>volley</b>. It turns its back on what it means to hit and shakes with a dry
 * rattle for {@link #TURN} ticks (the tell), then throws {@link #LANES} quills in a fan, {@link #GAP} degrees apart,
 * the middle one at where its mark stood when it turned. Each quill flies {@link #SPEED} blocks a tick out to
 * {@link #RANGE}, stops at the first block in its way, and strikes the first player it meets. The fan has gaps: step
 * into one, or stand behind cover.
 *
 * <p>The quills are no entities: each is drawn as a point of sparks running down its lane. With its quills broken
 * ({@link WildParts#QUILLS}) it has nothing to throw.
 */
final class QuillVolley extends Goal {
    static final int TURN = 20, LANES = 5, COOLDOWN = 80;
    static final double MIN = 4.0, MAX = 14.0, RANGE = 16.0, SPEED = 1.5, GAP = 20.0, WIDTH = 0.8;

    private final ThornbackEntity caster;
    private final Vec3[] lanes = new Vec3[LANES];
    private final boolean[] spent = new boolean[LANES];
    private final Set<UUID> hit = new HashSet<>();
    private int turn, cooldown;
    private double flown;
    private boolean thrown, over = true;
    private @Nullable Vec3 mark, from;

    QuillVolley(ThornbackEntity caster) {
        this.caster = caster;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = caster.getTarget();
        if (target == null || !target.isAlive() || caster.broken(WildParts.QUILLS)) return false;
        double d = caster.distanceTo(target);
        return d >= MIN && d <= MAX && caster.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !over && caster.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = caster.getTarget();
        if (target != null) turn(target.position());
    }

    /** Turns its back on {@code at} and fixes the fan on it: the start of a volley. Also the GameTests' way in. */
    void turn(Vec3 at) {
        mark = at;
        turn = TURN;
        flown = 0.0;
        thrown = over = false;
        hit.clear();
        caster.getNavigation().stop();
        caster.tell();
        caster.playSound(SoundEvents.BAMBOO_WOOD_HIT, 1.2F, 1.8F);
    }

    @Override
    public void tick() {
        if (mark == null) {
            over = true;
            return;
        }
        if (!thrown) {
            caster.turnTo(mark, 180.0F);
            if (turn % 5 == 0) caster.playSound(SoundEvents.BAMBOO_WOOD_HIT, 0.8F, 2.0F);
            if (--turn > 0) return;
            if (caster.broken(WildParts.QUILLS)) { // broken while it shook: nothing flies
                over = true;
                return;
            }
            throwFan();
            return;
        }
        fly();
    }

    private void throwFan() {
        thrown = true;
        from = caster.position().add(0.0, caster.getBbHeight() * 0.7, 0.0);
        Vec3 flat = new Vec3(mark.x - from.x, 0.0, mark.z - from.z);
        Vec3 ahead = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        for (int i = 0; i < LANES; i++) {
            lanes[i] = ahead.yRot((float) Math.toRadians((i - LANES / 2) * GAP));
            spent[i] = false;
        }
        caster.act();
        caster.playSound(SoundEvents.ARROW_SHOOT, 1.2F, 0.7F);
    }

    /** Each quill a step on: it stops at a block, and strikes the first player in its lane. */
    private void fly() {
        double before = flown;
        flown += SPEED;
        boolean any = false;
        for (int i = 0; i < LANES; i++) {
            if (spent[i]) continue;
            Vec3 a = from.add(lanes[i].scale(before)), b = from.add(lanes[i].scale(flown));
            HitResult wall = caster.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            if (wall.getType() == HitResult.Type.BLOCK) {
                spent[i] = true;
                caster.puff(ParticleTypes.CRIT, wall.getLocation(), 3, 0.05);
                continue;
            }
            caster.puff(ParticleTypes.CRIT, b, 2, 0.02);
            for (Player p : caster.playersNear(b, WIDTH, 1.5)) {
                if (!hit.add(p.getUUID())) continue;
                caster.strike(p, 1.0F);
                spent[i] = true;
                break;
            }
            any |= !spent[i];
        }
        if (!any || flown >= RANGE) over = true;
    }

    @Override
    public void stop() {
        mark = null;
        over = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether its back is still turned, and whether the volley is over. */
    boolean turning() {
        return !over && !thrown;
    }

    boolean over() {
        return over;
    }
}
