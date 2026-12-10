package com.cybersicilian.exile_core.compat.fossils;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Revived animals eat at the pack's troughs (#2532, docs/plans/fossils-intake.md § 3). Legacy's dinosaurs fill their
 * own hunger only at Legacy's Feeder; the pack's trough ({@code animal_feeding_trough:feeding_trough}) only tempts
 * vanilla-style breeders. Each Legacy animal (one with Legacy's hunger) gets a goal: below four fifths of its hunger it
 * walks to a trough within reach holding a food its diet takes ({@link Animal#isFood}), eats one, and gains that food's
 * worth to its diet. Legacy is read by name ({@code HungerAccessor}, {@code Dinosaur.getDiet}), so Core builds without
 * the jar; if a name moves, the goal is never added and the dinosaurs keep Legacy's Feeder. Loaded only with Legacy.
 */
public final class TroughFeeding {
    static final ResourceLocation TROUGH = ResourceLocation.fromNamespaceAndPath("animal_feeding_trough", "feeding_trough");
    private static final String HUNGER = "willatendo.fossilslegacy.server.entity.util.interfaces.HungerAccessor";
    /** Hunger a food gives when its diet's worth can't be read. */
    static final int FALLBACK_WORTH = 10;

    @Nullable private static Hunger hunger;

    private TroughFeeding() {}

    public static void init() {
        hunger = Hunger.read();
        if (hunger == null) {
            ExileCore.LOGGER.warn("Fossils: Legacy's hunger API moved; revived animals keep Legacy's Feeder only (#2532)");
            return;
        }
        NeoForge.EVENT_BUS.addListener(TroughFeeding::onJoin);
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel) || !(e.getEntity() instanceof Animal animal)) return;
        Hunger h = hunger;
        if (h != null && h.api.isInstance(animal)) animal.goalSelector.addGoal(3, new EatFromTrough(animal, h));
    }

    /** Legacy's hunger and diet, read by name once. */
    record Hunger(Class<?> api, Method get, Method max, Method increase) {
        @Nullable
        static Hunger read() {
            try {
                Class<?> api = Class.forName(HUNGER);
                return new Hunger(api, api.getMethod("getHunger"), api.getMethod("getMaxHunger"),
                        api.getMethod("increaseHunger", int.class));
            } catch (ReflectiveOperationException | LinkageError ex) {
                return null;
            }
        }

        int get(Object mob) { return call(get, mob); }

        int max(Object mob) { return call(max, mob); }

        void feed(Object mob, int worth) {
            try {
                increase.invoke(mob, worth);
            } catch (ReflectiveOperationException ex) {
                ExileCore.LOGGER.debug("Fossils: could not feed {}", mob, ex);
            }
        }

        /** What {@code food} is worth to {@code mob}'s diet ({@code getDiet().getItemStackFoodValue}). */
        static int worth(Object mob, ItemStack food) {
            try {
                Object diet = mob.getClass().getMethod("getDiet").invoke(mob);
                Object v = diet.getClass().getMethod("getItemStackFoodValue", ItemStack.class).invoke(diet, food);
                return v instanceof Integer i && i > 0 ? i : FALLBACK_WORTH;
            } catch (ReflectiveOperationException | RuntimeException ex) {
                return FALLBACK_WORTH;
            }
        }

        private static int call(Method m, Object mob) {
            try {
                return (Integer) m.invoke(mob);
            } catch (ReflectiveOperationException | ClassCastException ex) {
                return 0;
            }
        }
    }

    /** Walk to a trough with food this animal eats, and eat from it until fed. */
    static final class EatFromTrough extends MoveToBlockGoal {
        private final Animal animal;
        private final Hunger hunger;

        EatFromTrough(Animal animal, Hunger hunger) {
            super((PathfinderMob) animal, 1.0, 16);
            this.animal = animal;
            this.hunger = hunger;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        private boolean hungry() {
            return hunger.get(animal) * 5 < hunger.max(animal) * 4;
        }

        @Override
        public boolean canUse() {
            return hungry() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return hungry() && super.canContinueToUse();
        }

        @Override
        public double acceptedDistance() {
            return 2.5;
        }

        @Override
        public void tick() {
            super.tick();
            if (!isReachedTarget() || !(animal.level() instanceof ServerLevel level)) return;
            if (!(level.getBlockEntity(blockPos) instanceof Container trough)) return;
            int slot = foodSlot(trough);
            if (slot < 0) return;
            ItemStack food = trough.getItem(slot);
            int worth = Hunger.worth(animal, food);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.copyWithCount(1)),
                    blockPos.getX() + 0.5, blockPos.getY() + 0.7, blockPos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.05);
            trough.removeItem(slot, 1);
            trough.setChanged();
            hunger.feed(animal, worth);
            animal.playSound(SoundEvents.GENERIC_EAT, 1.0f, 0.8f + animal.getRandom().nextFloat() * 0.4f);
            if (!hungry()) animal.getNavigation().stop();
        }

        /** The first slot holding a food this animal's diet takes, or -1. */
        private int foodSlot(Container trough) {
            for (int i = 0; i < trough.getContainerSize(); i++) {
                ItemStack st = trough.getItem(i);
                if (!st.isEmpty() && animal.isFood(st)) return i;
            }
            return -1;
        }

        @Override
        protected boolean isValidTarget(LevelReader level, BlockPos pos) {
            Block trough = BuiltInRegistries.BLOCK.getOptional(TROUGH).orElse(null);
            return trough != null && level.getBlockState(pos).is(trough)
                    && level.getBlockEntity(pos) instanceof Container c && foodSlot(c) >= 0;
        }
    }
}
