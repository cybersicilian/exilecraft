package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.power.beam.BeamRecipe;
import com.cybersicilian.exile_core.power.beam.BeamWork;
import com.cybersicilian.exile_core.world.DropFreeBuild;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Regression for independent paid item progress when a split output is refused. */
@PrefixGameTestTemplate(false)
public final class BeamProgressReloadGameTest {
    private static final long PULSE = LaserPower.STOCK_LASER_FE_PER_TICK;
    private static final int TICKS = (int) LaserPower.beamWorkTicks(PULSE);

    private BeamProgressReloadGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "exile_beam_work")
    public static void refusedSplitPreservesOtherPaidProgress(GameTestHelper h) {
        RecipeManager recipes = h.getLevel().getRecipeManager();
        List<RecipeHolder<?>> before = List.copyOf(recipes.getRecipes());
        List<RecipeHolder<?>> with = new ArrayList<>(before);
        with.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gametest/beam_progress_refusal"),
                new BeamRecipe(BeamRecipe.Verb.CUT, Ingredient.of(Items.QUARTZ), new ItemStack(Items.AMETHYST_SHARD))));
        recipes.replaceRecipes(with);
        try {
            BlockPos first = new BlockPos(3, 2, 2), other = new BlockPos(6, 2, 5);
            ItemEntity refused = stack(h, first), independent = stack(h, other);
            h.assertTrue(TICKS == 40, "stock pulse threshold changed");
            fire(h, first, TICKS - 1, PULSE);
            fire(h, other, TICKS - 1, PULSE);
            DropFreeBuild.run(h.getLevel(), () -> fire(h, first, 2, 0));
            h.assertTrue(refused.getItem().is(Items.QUARTZ) && refused.getItem().getCount() == 2
                    && shards(h, first) == 0, "refusal changed the first stack or produced output");
            h.assertTrue(independent.getItem().is(Items.QUARTZ) && independent.getItem().getCount() == 2
                    && shards(h, other) == 0, "refusal changed the other stack");
            fire(h, other, 1, PULSE);
            h.assertTrue(independent.getItem().is(Items.QUARTZ) && independent.getItem().getCount() == 1
                    && shards(h, other) == 1, "refusal erased or advanced the other item's paid progress");
            fire(h, first, 1, PULSE);
            h.assertTrue(refused.getItem().is(Items.QUARTZ) && refused.getItem().getCount() == 1
                    && shards(h, first) == 1, "retry failed to use the refused item's prior payment");
            fire(h, other, TICKS - 1, PULSE);
            h.assertTrue(independent.getItem().is(Items.QUARTZ) && shards(h, other) == 1,
                    "other item's old progress leaked into its next item");
            fire(h, other, 1, PULSE);
            h.assertTrue(independent.getItem().is(Items.AMETHYST_SHARD) && shards(h, other) == 2,
                    "other item's second paid operation did not complete once");
        } finally {
            recipes.replaceRecipes(before);
        }
        h.succeed();
    }

    private static ItemEntity stack(GameTestHelper h, BlockPos at) {
        BlockPos absolute = h.absolutePos(at);
        ItemEntity item = new ItemEntity(h.getLevel(), absolute.getX() + 0.5, absolute.getY() + 0.1,
                absolute.getZ() + 0.5, new ItemStack(Items.QUARTZ, 2), 0, 0, 0);
        h.assertTrue(h.getLevel().addFreshEntity(item), "test stack did not enter the world");
        return item;
    }

    private static void fire(GameTestHelper h, BlockPos at, int ticks, long expected) {
        List<Vec3> path = List.of(Vec3.atCenterOf(h.absolutePos(at.west())), Vec3.atCenterOf(h.absolutePos(at.east())));
        for (int i = 0; i < ticks; i++) {
            long took = BeamWork.work(h.getLevel(), path, PULSE);
            h.assertTrue(took == expected, "unexpected beam debit at " + at + ": " + took);
        }
    }

    private static int shards(GameTestHelper h, BlockPos at) {
        int count = 0;
        for (ItemEntity item : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(1))) {
            if (item.getItem().is(Items.AMETHYST_SHARD)) count += item.getItem().getCount();
        }
        return count;
    }
}
