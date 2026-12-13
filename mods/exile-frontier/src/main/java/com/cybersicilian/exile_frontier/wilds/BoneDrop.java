package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Bonebreaker's verb (#2487): <b>drop</b>. It clutches a stone in both feet ({@link #CLUTCH} ticks, the tell),
 * climbs slowly until it is {@link #HEIGHT} blocks over its target, and lets go. The stone falls for {@link #FALL}
 * ticks onto where the target stood when it was let go, and whoever is within {@link #BURST} of where it lands takes
 * a heavy blow ({@link #WEIGHT} times its beak). Its shadow is on the ground the whole way: a dark ring under the
 * bird while it climbs, and on the stone's mark while it falls. Move off the shadow.
 *
 * <p>A blow that lands while it climbs makes it drop the stone short, straight down from where it is. With its wings
 * broken ({@link WildParts#WINGS}) it cannot carry a stone up. The stone is no entity; it is drawn as rock falling
 * down its line.
 */
final class BoneDrop extends Goal {
    static final int CLUTCH = 15, CLIMB_LIMIT = 160, FALL = 25, COOLDOWN = 120;
    static final double MAX = 24.0, HEIGHT = 10.0, OVER = 1.5, BURST = 2.0;
    static final float WEIGHT = 1.5F;

    private final KiteEntity breaker;
    private int clutch, climbed, fall, cooldown;
    private boolean carrying, dropped, over = true;
    private @Nullable Vec3 mark, from;

    BoneDrop(KiteEntity breaker) {
        this.breaker = breaker;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = breaker.getTarget();
        return target != null && target.isAlive() && !breaker.broken(WildParts.WINGS) && breaker.distanceTo(target) <= MAX;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && breaker.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        clutch();
    }

    /** Clutches a stone: the start of a drop. Also the GameTests' way in. */
    void clutch() {
        clutch = CLUTCH;
        climbed = fall = 0;
        carrying = dropped = over = false;
        mark = from = null;
        breaker.getNavigation().stop();
        breaker.tell();
        breaker.playSound(SoundEvents.STONE_PLACE, 1.5F, 0.5F);
    }

    @Override
    public void tick() {
        if (dropped) {
            fall();
            return;
        }
        if (!carrying) {
            breaker.flyTo(breaker.position(), 0.1);
            if (--clutch > 0) return;
            carrying = true;
        }
        LivingEntity target = breaker.getTarget();
        if (target == null || !target.isAlive() || ++climbed > CLIMB_LIMIT || breaker.broken(WildParts.WINGS)) {
            letGo(ground(breaker.position())); // nothing to drop it on, or it can carry it no longer
            return;
        }
        Vec3 above = target.position().add(0.0, HEIGHT, 0.0);
        breaker.flyTo(above, 1.0);
        if (climbed % 5 == 0) shadow(ground(breaker.position()), 0.8);
        boolean overhead = Math.hypot(breaker.getX() - above.x, breaker.getZ() - above.z) <= OVER;
        if (overhead && breaker.getY() >= target.getY() + HEIGHT - 1.5) letGo(target.position());
    }

    /** Lets the stone go to land on {@code at}. Also the GameTests' way in. */
    void letGo(Vec3 at) {
        dropped = true;
        carrying = false;
        fall = 0;
        mark = at;
        from = breaker.position();
        breaker.act();
        breaker.playSound(SoundEvents.PHANTOM_FLAP, 1.5F, 0.5F);
    }

    /** Struck while it climbs: the stone goes short, straight down. */
    void struck() {
        if (!over && carrying && !dropped) letGo(ground(breaker.position()));
    }

    private void fall() {
        fall++;
        shadow(mark, BURST);
        breaker.puff(stone(), from.lerp(mark, (double) fall / FALL), 4, 0.2);
        if (fall < FALL) return;
        over = true;
        breaker.puff(stone(), mark.add(0.0, 0.2, 0.0), 50, BURST * 0.5);
        breaker.level().playSound(null, mark.x, mark.y, mark.z, SoundEvents.STONE_BREAK, breaker.getSoundSource(), 2.0F, 0.5F);
        for (Player p : breaker.playersNear(mark, BURST, 2.0)) breaker.strike(p, WEIGHT);
    }

    /** The shadow: a dark ring on the ground round {@code at}. */
    private void shadow(Vec3 at, double radius) {
        int points = (int) Math.ceil(radius * 6.0);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2.0 * i / points;
            breaker.puff(ParticleTypes.SMOKE, at.add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius), 1, 0.02);
        }
    }

    /** The ground straight under {@code at}, or {@code at} lowered 32 blocks when there is none. */
    private Vec3 ground(Vec3 at) {
        return breaker.level().clip(new ClipContext(at, at.add(0.0, -32.0, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, breaker)).getLocation();
    }

    private static BlockParticleOption stone() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BASALT.defaultBlockState());
    }

    @Override
    public void stop() {
        over = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether it is clutching, carrying the stone up, or the stone is falling; and where it will land. */
    boolean clutching() {
        return !over && !carrying && !dropped;
    }

    boolean carrying() {
        return !over && carrying;
    }

    boolean falling() {
        return !over && dropped;
    }

    boolean over() {
        return over;
    }

    @Nullable Vec3 mark() {
        return mark;
    }
}
