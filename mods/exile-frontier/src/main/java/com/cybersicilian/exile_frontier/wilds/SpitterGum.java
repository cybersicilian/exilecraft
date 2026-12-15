package com.cybersicilian.exile_frontier.wilds;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Stonewasp Spitter's verb (#2487): <b>gum</b>. It rears and its abdomen pulses twice over {@link #PULSE} ticks
 * (the tell), then it spits a gob of jelly that flies {@link #FLIGHT} ticks to where its mark stood when it reared
 * and spreads into a patch {@link #PATCH} blocks across. For its first {@link #SETS} ticks the patch only drags at
 * the feet; then it sets, and whoever stands in it is stuck fast for as long as it lasts ({@link #LASTS} ticks).
 *
 * <p>Two answers: step out before it sets, or burn it. A patch with fire in it, or with someone alight standing in
 * it, burns off at once. The gum is the Spitter's own: it goes when the Spitter dies. The gob is no entity; it is
 * drawn as jelly falling along its arc.
 */
final class SpitterGum extends Goal {
    static final int PULSE = 30, FLIGHT = 15, SETS = 20, LASTS = 140, COOLDOWN = 120;
    static final double MIN = 4.0, MAX = 14.0, PATCH = 2.0, ARC = 3.0;

    /** A patch of gum on the floor, and how long it has lain. */
    static final class Patch {
        final Vec3 at;
        int age;

        Patch(Vec3 at) {
            this.at = at;
        }

        boolean set() {
            return age >= SETS;
        }
    }

    private final StonewaspEntity spitter;
    private final List<Patch> patches = new ArrayList<>();
    private int pulse, flight, cooldown;
    private boolean spat, over = true;
    private @Nullable Vec3 mark, from;

    SpitterGum(StonewaspEntity spitter) {
        this.spitter = spitter;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = spitter.getTarget();
        if (target == null || !target.isAlive()) return false;
        double d = spitter.distanceTo(target);
        return d >= MIN && d <= MAX && spitter.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !over && spitter.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = spitter.getTarget();
        if (target != null) rear(target.position());
    }

    /** Rears and fixes the gob's landing on {@code at}: the start of a spit. Also the GameTests' way in. */
    void rear(Vec3 at) {
        mark = at;
        pulse = PULSE;
        flight = 0;
        spat = over = false;
        spitter.getNavigation().stop();
        spitter.tell();
    }

    @Override
    public void tick() {
        if (mark == null) {
            over = true;
            return;
        }
        if (!spat) {
            spitter.face(mark);
            if (pulse == PULSE - 10 || pulse == PULSE - 22) spitter.playSound(SoundEvents.HONEY_BLOCK_SLIDE, 1.5F, 0.6F);
            if (--pulse > 0) return;
            spat = true;
            from = spitter.position().add(0.0, spitter.getBbHeight(), 0.0);
            spitter.act();
            spitter.playSound(SoundEvents.LLAMA_SPIT, 1.5F, 0.6F);
            return;
        }
        flight++;
        double t = (double) flight / FLIGHT;
        spitter.puff(jelly(), from.lerp(mark, t).add(0.0, Math.sin(Math.PI * t) * ARC, 0.0), 4, 0.15);
        if (flight < FLIGHT) return;
        over = true;
        patches.add(new Patch(mark));
        spitter.puff(jelly(), mark.add(0.0, 0.2, 0.0), 30, PATCH * 0.5);
        spitter.level().playSound(null, mark.x, mark.y, mark.z, SoundEvents.HONEY_BLOCK_PLACE, spitter.getSoundSource(), 1.5F, 0.7F);
    }

    /** Every tick the Spitter lives, whether or not it is spitting: its patches drag, set, hold and burn off. */
    void tickGum() {
        for (Iterator<Patch> it = patches.iterator(); it.hasNext();) {
            Patch patch = it.next();
            patch.age++;
            List<Player> held = spitter.playersNear(patch.at, PATCH, 1.0);
            if (patch.age % 5 == 0 && (burning(patch) || held.stream().anyMatch(LivingEntity::isOnFire))) {
                spitter.puff(ParticleTypes.SMOKE, patch.at.add(0.0, 0.2, 0.0), 20, PATCH * 0.5);
                spitter.level().playSound(null, patch.at.x, patch.at.y, patch.at.z, SoundEvents.FIRE_EXTINGUISH,
                        spitter.getSoundSource(), 1.0F, 1.0F);
                for (Player p : held) p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                it.remove();
                continue;
            }
            if (patch.age > LASTS) {
                it.remove();
                continue;
            }
            if (patch.age % 5 != 0) continue;
            spitter.puff(jelly(), patch.at.add(0.0, 0.1, 0.0), 6, PATCH * 0.5);
            for (Player p : held) {
                // Dragging at the feet until it sets; then stuck fast (slowness 7 leaves no walking speed).
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, patch.set() ? 6 : 1, false, false), spitter);
            }
        }
    }

    /** Whether fire stands anywhere on the patch. */
    private boolean burning(Patch patch) {
        BlockPos centre = BlockPos.containing(patch.at);
        int r = (int) Math.ceil(PATCH);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-r, 0, -r), centre.offset(r, 1, r))) {
            if (spitter.level().getBlockState(pos).is(BlockTags.FIRE)) return true;
        }
        return false;
    }

    private static BlockParticleOption jelly() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HONEY_BLOCK.defaultBlockState());
    }

    @Override
    public void stop() {
        mark = null;
        over = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still rearing, whether the spit is over, and the gum lying now. */
    boolean rearing() {
        return !over && !spat;
    }

    boolean over() {
        return over;
    }

    List<Patch> patches() {
        return patches;
    }
}
