package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Gleaner's verb (docs/plans/mob-rosters.md): <b>glean</b>. It flies to the nearest crop within {@link #SIGHT}
 * blocks that is at least half grown, lands on it and pecks for {@link #PECK} ticks (the tell: the plant shakes and
 * sheds), and then the crop is back to a seedling. The plant is never destroyed, so a gleaned field is set back, not
 * lost.
 *
 * <p>What keeps them off:
 * <ul>
 *   <li>a scarecrow: a block of {@code #exile_frontier:scares_gleaners} or an armour stand within {@link #SCARE}
 *   blocks of the crop, which they will not land near;</li>
 *   <li>a blow on any one of them, or a player within {@link #SHY} blocks: the whole flock within {@link #FLOCK}
 *   blocks goes up and stays off the field for {@link #AWAY} ticks.</li>
 * </ul>
 * Where mob griefing is off they land and peck but eat nothing.
 */
final class GleanerGlean extends Goal {
    static final int SIGHT = 16, PECK = 60, AWAY = 1200, SCARE = 8;
    static final double SHY = 3.0, FLOCK = 16.0;

    private final GleanerEntity gleaner;
    private @Nullable BlockPos crop;
    private int peck;
    /** The game time until which it keeps off the fields. */
    private long shyUntil;

    GleanerGlean(GleanerEntity gleaner) {
        this.gleaner = gleaner;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Whether {@code state} is a crop worth landing on: at least half grown. */
    static boolean ripening(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.getAge(state) * 2 >= crop.getMaxAge();
    }

    /** Whether something stands watch over {@code at}. */
    static boolean guarded(Level level, BlockPos at) {
        if (!level.getEntitiesOfClass(ArmorStand.class, new AABB(at).inflate(SCARE)).isEmpty()) return true;
        return BlockPos.findClosestMatch(at, SCARE, 4, pos -> level.getBlockState(pos).is(LandfallFauna.SCARES_GLEANERS)).isPresent();
    }

    @Nullable BlockPos nearestCrop() {
        Level level = gleaner.level();
        return BlockPos.findClosestMatch(gleaner.blockPosition(), SIGHT, 8,
                pos -> ripening(level.getBlockState(pos)) && !guarded(level, pos)).orElse(null);
    }

    boolean shy() {
        return gleaner.level().getGameTime() < shyUntil;
    }

    /** Puts up every Gleaner within {@link #FLOCK} blocks of {@code one}, itself included. */
    static void scatter(GleanerEntity one) {
        for (GleanerEntity bird : one.level().getEntitiesOfClass(GleanerEntity.class, one.getBoundingBox().inflate(FLOCK),
                LivingEntity::isAlive)) {
            bird.verb().flush();
        }
    }

    /** Goes up and keeps off the fields a while. */
    void flush() {
        shyUntil = gleaner.level().getGameTime() + AWAY;
        crop = null;
        peck = 0;
        gleaner.act();
        gleaner.playSound(SoundEvents.PARROT_FLY, 1.0F, 0.8F);
        Vec3 up = gleaner.position().add((gleaner.getRandom().nextDouble() - 0.5) * 16.0, 8.0,
                (gleaner.getRandom().nextDouble() - 0.5) * 16.0);
        gleaner.flyTo(up, 1.6);
    }

    @Override
    public boolean canUse() {
        if (shy() || gleaner.getRandom().nextInt(10) != 0) return false;
        crop = nearestCrop();
        return crop != null;
    }

    @Override
    public boolean canContinueToUse() {
        return gleaner.isAlive() && crop != null && !shy() && ripening(gleaner.level().getBlockState(crop));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        peck = 0;
    }

    /** Makes for the crop at {@code at} from now on. The GameTests' way in. */
    void seek(BlockPos at) {
        crop = at;
        peck = 0;
    }

    @Override
    public void tick() {
        if (crop == null) return;
        if (gleaner.tickCount % 10 == 0 && !gleaner.playersNear(gleaner.position(), SHY, 3.0).isEmpty()) {
            scatter(gleaner);
            return;
        }
        Vec3 on = Vec3.atBottomCenterOf(crop).add(0.0, 0.4, 0.0);
        gleaner.flyTo(on, 1.0);
        gleaner.getLookControl().setLookAt(on);
        if (gleaner.position().distanceTo(on) > 1.2) {
            peck = 0;
            return;
        }
        Level level = gleaner.level();
        BlockState state = level.getBlockState(crop);
        if (peck % 15 == 0) {
            gleaner.tell();
            gleaner.playSound(SoundEvents.CROP_BREAK, 0.6F, 1.4F);
            gleaner.puff(new BlockParticleOption(ParticleTypes.BLOCK, state), on, 4, 0.2);
        }
        if (++peck < PECK) return;
        if (state.getBlock() instanceof CropBlock block && EventHooks.canEntityGrief(level, gleaner)) {
            level.setBlock(crop, block.getStateForAge(0), 2);
            level.playSound(null, crop, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
        crop = null;
        peck = 0;
    }

    @Override
    public void stop() {
        crop = null;
        peck = 0;
    }

    /** GameTests: whether it is pecking at a crop. */
    boolean pecking() {
        return peck > 0;
    }
}
