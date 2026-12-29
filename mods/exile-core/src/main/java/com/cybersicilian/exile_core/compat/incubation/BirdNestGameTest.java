package com.cybersicilian.exile_core.compat.incubation;

import com.cybersicilian.exile_core.food.husbandry.EggClock;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.teamabnormals.blueprint.core.api.EggLayer;
import com.teamabnormals.incubation.common.block.BirdNestBlock;
import com.teamabnormals.incubation.common.block.EmptyNestBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every bird nests (#599): each loaded bird lays its own egg into a hay and a twig nest (through {@link NestGoal}, or
 * Incubation's goal for an {@code EggLayer}, whose nests are then Incubation's), a fed bird hatches a chick from its
 * nest, and a non-bird gets no nest goal. Needs Incubation in the dev run ({@code -PwithIncubation}); with vanilla
 * alone the birds are the chicken and the parrot. Registered by {@link BirdNests}.
 */
@PrefixGameTestTemplate(false)
public final class BirdNestGameTest {
    private static final BlockPos NEST = new BlockPos(1, 2, 1);
    private static final BlockPos BIRD = new BlockPos(3, 2, 3);

    private BirdNestGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void everyBirdLaysIntoHayAndTwigNests(GameTestHelper h) {
        if (BirdNests.birds().isEmpty()) { h.fail("no birds loaded from the nest plan"); return; }
        List<String> wrong = new ArrayList<>();
        for (ResourceLocation id : BirdNests.birds().keySet()) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            Optional<Item> egg = BirdNests.eggOf(type);
            if (egg.isEmpty()) { wrong.add(id + " has no egg item"); continue; }
            if (!(h.spawn(type, BIRD) instanceof Animal bird)) { wrong.add(id + " is not an animal"); continue; }
            NestGoal goal = goal(bird);
            if (goal == null) { wrong.add(id + " got no nest goal"); bird.discard(); continue; }
            if (!Livestock.mayNest(bird)) Livestock.ate(bird);
            for (String kind : List.of("hay", "twig")) {
                Block empty = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(BirdNests.MODID, kind + "_nest"));
                h.setBlock(NEST, empty);
                if (bird instanceof EggLayer) {   // Incubation lays for it: its nest must take the egg
                    if (((EmptyNestBlock) empty).getNest(egg.get()) == null) wrong.add(id + " has no " + kind + " nest");
                    continue;
                }
                if (bird instanceof EggClock clock) clock.exile$ticksToEgg(1);
                boolean laid = goal.lay(h.absolutePos(NEST));
                if (bird instanceof EggClock clock) {
                    if (clock.exile$ticksToEgg() < 6000 || goal.lay(h.absolutePos(NEST))) wrong.add(id + " laid twice");
                    clock.exile$ticksToEgg(1);
                }
                laid &= goal.lay(h.absolutePos(NEST));
                BlockState nest = h.getBlockState(NEST);
                if (!laid || !(nest.getBlock() instanceof BirdNestBlock b) || b.getEgg() != egg.get() || nest.getValue(BirdNestBlock.EGGS) != 2) {
                    wrong.add(id + " did not lay two " + egg.get() + " into a " + kind + " nest (got " + nest + ")");
                }
            }
            bird.discard();
        }
        h.setBlock(NEST, net.minecraft.world.level.block.Blocks.AIR);
        if (!wrong.isEmpty()) h.fail(String.join("; ", wrong));
        else h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void aFedBirdHatchesAChick(GameTestHelper h) {
        Animal hen = h.spawn(EntityType.CHICKEN, BIRD);
        NestGoal goal = goal(hen);
        if (goal == null) { h.fail("the chicken got no nest goal"); return; }
        Block empty = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(BirdNests.MODID, "hay_nest"));
        Block filled = ((EmptyNestBlock) empty).getNest(BirdNests.eggOf(EntityType.CHICKEN).orElseThrow());
        h.setBlock(NEST, filled.defaultBlockState());
        if (Livestock.mayNest(hen) || goal.lay(h.absolutePos(NEST)) || goal.hatch(h.absolutePos(NEST))) {
            h.fail("a hungry hen changed a nest"); return;
        }
        hen.setInLove(null);
        if (!Livestock.mayNest(hen)) { h.fail("feeding did not reach the nest"); return; }
        if (!goal.hatch(h.absolutePos(NEST))) { h.fail("the fed hen hatched nothing"); return; }
        if (h.getBlockState(NEST).getBlock() != empty) { h.fail("hatching the last egg left " + h.getBlockState(NEST)); return; }
        if (hen.isInLove()) { h.fail("hatching did not use up the feeding"); return; }
        h.setBlock(NEST, filled.defaultBlockState());
        if (goal.hatch(h.absolutePos(NEST))) { h.fail("one feeding hatched twice"); return; }
        h.assertEntityPresent(EntityType.CHICKEN, NEST);
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void nonBirdsGetNoNestGoal(GameTestHelper h) {
        Animal cow = h.spawn(EntityType.COW, BIRD);
        if (goal(cow) != null) h.fail("a cow got a nest goal");
        else h.succeed();
    }

    private static NestGoal goal(Animal a) {
        for (WrappedGoal g : a.goalSelector.getAvailableGoals()) if (g.getGoal() instanceof NestGoal n) return n;
        return null;
    }
}
