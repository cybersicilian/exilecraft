package com.cybersicilian.exile_core.compat.incubation;

import com.cybersicilian.exile_core.food.husbandry.EggClock;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.teamabnormals.blueprint.core.api.EggLayer;
import com.teamabnormals.incubation.common.block.BirdNestBlock;
import com.teamabnormals.incubation.common.block.EmptyNestBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A bird's nest work (#599): every 5 to 10 minutes it walks to an empty nest, or to a nest of its own eggs with room,
 * and lays one (Incubation's {@code LayEggInNestGoal}, without the {@code EggLayer} interface); and when it has been
 * fed (in love) it sits on a nest of its eggs and hatches one into a chick of its species. A bird that is already an
 * {@link EggLayer} (the chicken) keeps Incubation's laying and only hatches here. Like Incubation's, the target is the
 * block under the nest, which the bird stands on.
 */
final class NestGoal extends MoveToBlockGoal {
    private static final int MIN_INTERVAL = 6000;
    private final Animal bird;
    private final Item egg;
    private final boolean lays;
    private long nextEggAt;

    NestGoal(Animal bird, Item egg) {
        super(bird, 1.0, 16, 4);
        this.bird = bird;
        this.egg = egg;
        this.lays = !(bird instanceof EggLayer);
    }

    @Override
    public boolean canUse() {
        return ready() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return ready() && super.canContinueToUse();
    }

    @Override
    public void tick() {
        super.tick();
        if (!isReachedTarget() || !ready()) return;
        BlockPos at = blockPos.above();
        if (bird.isInLove()) hatch(at);
        else lay(at);
    }

    @Override
    protected boolean isValidTarget(LevelReader level, BlockPos pos) {
        BlockState nest = level.getBlockState(pos.above());
        return bird.isInLove() ? eggs(nest) >= 1 : canLayIn(nest);
    }

    /** Lays one egg into the nest at {@code at}; returns whether it did. */
    boolean lay(BlockPos at) {
        if (!Livestock.mayNest(bird) || (bird instanceof EggClock clock && !clock.exile$nestDue())) return false;
        BlockState state = bird.level().getBlockState(at);
        BlockState next = null;
        if (state.getBlock() instanceof EmptyNestBlock empty) {
            Block filled = empty.getNest(egg);
            if (filled != null) next = filled.defaultBlockState();
        } else if (eggs(state) >= 1 && eggs(state) < 6) {
            next = state.setValue(BirdNestBlock.EGGS, eggs(state) + 1);
        }
        if (next == null) return false;
        if (!bird.level().setBlock(at, next, Block.UPDATE_ALL)) return false;
        bird.playSound(SoundEvents.CHICKEN_EGG, 1.0f, (bird.getRandom().nextFloat() - bird.getRandom().nextFloat()) * 0.2f + 1.0f);
        int interval = MIN_INTERVAL + bird.getRandom().nextInt(MIN_INTERVAL);
        if (bird instanceof EggClock clock) clock.exile$ticksToEgg(interval);
        else nextEggAt = bird.level().getGameTime() + interval;
        return true;
    }

    /** Hatches one egg of the nest at {@code at} into a chick of this bird's species; returns whether it did. */
    boolean hatch(BlockPos at) {
        if (!bird.isInLove() || !Livestock.mayNest(bird)) return false;
        BlockState state = bird.level().getBlockState(at);
        if (eggs(state) < 1 || !(bird.level() instanceof ServerLevel level)) return false;
        AgeableMob chick = bird.getBreedOffspring(level, bird);
        if (chick == null && bird.getType().create(level) instanceof AgeableMob young) chick = young;   // parrots don't breed
        if (chick == null) return false;
        BirdNestBlock.removeEgg(bird, state, level, at);
        chick.setBaby(true);
        chick.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, bird.getYRot(), 0.0f);
        level.addFreshEntity(chick);
        bird.resetLove();
        bird.playSound(SoundEvents.TURTLE_EGG_HATCH, 0.7f, 1.0f);
        return true;
    }

    private boolean ready() {
        if (bird.isBaby() || bird.isPassenger() || !Livestock.mayNest(bird)) return false;
        if (bird.isInLove()) return true;
        if (!lays) return false;
        if (bird instanceof EggClock clock) return clock.exile$nestDue();
        long now = bird.level().getGameTime();
        if (nextEggAt == 0) nextEggAt = now + MIN_INTERVAL / 2 + bird.getRandom().nextInt(MIN_INTERVAL);
        return now >= nextEggAt;
    }

    private boolean canLayIn(BlockState nest) {
        if (!lays) return false;
        if (nest.getBlock() instanceof EmptyNestBlock empty) return empty.getNest(egg) != null;
        int n = eggs(nest);
        return n >= 1 && n < 6;
    }

    /** How many of this bird's eggs the nest holds; 0 for anything else. */
    private int eggs(BlockState nest) {
        return nest.getBlock() instanceof BirdNestBlock b && b.getEgg() == egg ? nest.getValue(BirdNestBlock.EGGS) : 0;
    }
}
