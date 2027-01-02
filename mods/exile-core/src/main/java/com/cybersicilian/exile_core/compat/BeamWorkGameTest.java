package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.power.beam.BeamRecipe;
import com.cybersicilian.exile_core.power.beam.BeamWork;
import com.cybersicilian.exile_core.smelting.ThermalRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import com.cybersicilian.exile_core.world.DropFreeBuild;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Beam processing (#1345, design-calls-power-tiers call 3). A stand-in beam of one stock Enderic Laser (128 FE a tick,
 * what the fork's {@code BeamWork} hands over from a laser with no addons) runs west to east through the test's cells,
 * as {@code LaserBeams.points} gives its path. A beam across a depot cuts the depot's item into its beam recipe's result
 * at exactly 5,000 FE: not at 39 ticks (4,992 FE), at 40. An item with no beam recipe is blasted by its smelting recipe;
 * an item lying in the beam is cut where it lies; the beam works the first item in its path, one at a time; an item it
 * can't work takes nothing, so the beam's FE goes on to its target. The pack's own beam recipes need Oritech, which dev
 * runs lack, so a stand-in recipe (quartz cut to an amethyst shard) is held in the recipe manager for each test. Needs
 * Create in the dev run ({@code -PwithIntegratedFarming}); registered by {@link CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class BeamWorkGameTest {
    private static final String BATCH = "exile_beam_work";
    private static final BlockPos DEPOT = new BlockPos(3, 2, 2), FAR_DEPOT = DEPOT.east(2);
    private static final long STOCK = LaserPower.STOCK_LASER_FE_PER_TICK;
    private static final int TICKS = (int) LaserPower.beamWorkTicks(STOCK);

    private BeamWorkGameTest() {}

    private static IItemHandler depot(GameTestHelper h, BlockPos at, ItemStack item) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "depot")));
        IItemHandler inv = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(at), null);
        h.assertTrue(inv != null, "the depot takes no items");
        h.assertTrue(ItemHandlerHelper.insertItem(inv, item, false).isEmpty(), "the depot took none of " + item);
        return inv;
    }

    /** A beam's path along the test's row y 2, z 2, through every cell from x 0 to x 8, at cell height. */
    private static List<Vec3> beam(GameTestHelper h) {
        return List.of(Vec3.atCenterOf(h.absolutePos(new BlockPos(0, 2, 2))), Vec3.atCenterOf(h.absolutePos(new BlockPos(8, 2, 2))));
    }

    /** Runs {@code test} with the stand-in beam recipe (quartz cut to an amethyst shard) loaded, then takes it out. */
    private static void withStandIn(GameTestHelper h, Runnable test) {
        RecipeManager recipes = h.getLevel().getRecipeManager();
        List<RecipeHolder<?>> before = List.copyOf(recipes.getRecipes());
        List<RecipeHolder<?>> with = new ArrayList<>(before);
        with.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gametest/beam_stand_in"),
                new BeamRecipe(BeamRecipe.Verb.CUT, Ingredient.of(Items.QUARTZ), new ItemStack(Items.AMETHYST_SHARD))));
        recipes.replaceRecipes(with);
        try {
            test.run();
        } finally {
            recipes.replaceRecipes(before);
        }
        h.succeed();
    }

    /** Fires the stand-in beam {@code ticks} times; each tick it must take all its FE, or none when {@code worked} is false. */
    private static void fire(GameTestHelper h, int ticks, boolean worked) {
        List<Vec3> path = beam(h);
        for (int t = 0; t < ticks; t++) {
            long took = BeamWork.work(h.getLevel(), path, STOCK);
            h.assertTrue(took == (worked ? STOCK : 0), "tick " + t + " the beam's work took " + took + " FE of " + STOCK);
        }
    }

    private static int count(IItemHandler inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getSlots(); i++) if (inv.getStackInSlot(i).is(item)) n += inv.getStackInSlot(i).getCount();
        return n;
    }

    private static int lying(GameTestHelper h, BlockPos at, Item item) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(1))) {
            if (e.getItem().is(item)) n += e.getItem().getCount();
        }
        return n;
    }

    /** The done-when test: one item cut at exactly 5,000 FE, the next still whole. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void aBeamAcrossADepotCutsItsItemAtFiveThousandFe(GameTestHelper h) {
        withStandIn(h, () -> {
            IItemHandler inv = depot(h, DEPOT, new ItemStack(Items.QUARTZ, 2));
            h.assertTrue(TICKS == 40, "one stock laser should take 40 ticks an item, not " + TICKS);
            fire(h, TICKS - 1, true);
            h.assertTrue(count(inv, Items.AMETHYST_SHARD) == 0, "the depot's quartz was cut before 5,000 FE");
            fire(h, 1, true);
            h.assertTrue(count(inv, Items.AMETHYST_SHARD) == 1, "40 ticks of beam cut " + count(inv, Items.AMETHYST_SHARD) + " shards, not 1");
            h.assertTrue(count(inv, Items.QUARTZ) == 1, "the depot holds " + count(inv, Items.QUARTZ) + " quartz after one cut, not 1");
            fire(h, TICKS, true);
            h.assertTrue(count(inv, Items.AMETHYST_SHARD) == 2 && count(inv, Items.QUARTZ) == 0, "the second quartz wasn't cut in 40 more ticks");
        });
    }

    /** The loaded blast recipe takes precedence. Red sand also exercises the ordinary firing fallback. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void withNoBeamRecipeABeamBlastsBySmelting(GameTestHelper h) {
        withStandIn(h, () -> {
            var level = h.getLevel();
            var recipes = level.getRecipeManager();
            var sand = new SingleRecipeInput(new ItemStack(Items.SAND));
            var blast = recipes.getRecipeFor(ThermalRecipe.BLAST.get(), sand, level);
            var expected = blast.map(r -> r.value().assemble(sand, level.registryAccess())).orElseGet(() -> new ItemStack(Items.GLASS));
            h.assertTrue(!expected.isEmpty() && expected.getCount() == 1, "invalid sand recipe");
            IItemHandler inv = depot(h, DEPOT, sand.item().copy());
            fire(h, TICKS - 1, true);
            h.assertTrue(count(inv, Items.SAND) == 1 && count(inv, expected.getItem()) == 0, "early blast");
            fire(h, 1, true);
            h.assertTrue(count(inv, expected.getItem()) == 1 && count(inv, Items.SAND) == 0, "wrong sand product");
            var red = new SingleRecipeInput(new ItemStack(Items.RED_SAND));
            h.assertTrue(recipes.getRecipeFor(ThermalRecipe.BLAST.get(), red, level).isEmpty()
                    && recipes.getRecipeFor(ThermalRecipe.FIRING.get(), red, level).isPresent(), "missing fallback route");
            var fallback = depot(h, DEPOT.south(), red.item().copy());
            var next = beam(h).stream().map(v -> v.add(0, 0, 1)).toList();
            for (int t = 0; t < TICKS; t++) {
                h.assertTrue(BeamWork.work(level, next, STOCK) == STOCK, "missing fallback debit " + t);
                if (t < TICKS - 1) h.assertTrue(count(fallback, Items.RED_SAND) == 1
                        && count(fallback, Items.GLASS) == 0, "early fallback");
            }
            h.assertTrue(count(inv, expected.getItem()) == 1, "second beam disturbed the first depot");
            h.assertTrue(count(fallback, Items.GLASS) == 1 && count(fallback, Items.RED_SAND) == 0, "no glass from red sand");
        });
    }

    /** An item lying in the beam is cut where it lies, the rest of its stack beside it. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void anItemLyingInTheBeamIsCutWhereItLies(GameTestHelper h) {
        withStandIn(h, () -> {
            BlockPos at = new BlockPos(4, 2, 2);
            ItemEntity quartz = new ItemEntity(h.getLevel(), h.absolutePos(at).getX() + 0.5, h.absolutePos(at).getY() + 0.1,
                    h.absolutePos(at).getZ() + 0.5, new ItemStack(Items.QUARTZ, 3), 0, 0, 0);
            h.assertTrue(h.getLevel().addFreshEntity(quartz), "the test stack never entered the beam");
            fire(h, TICKS - 1, true);
            DropFreeBuild.run(h.getLevel(), () -> fire(h, 2, false));
            h.assertTrue(lying(h, at, Items.QUARTZ) == 3 && lying(h, at, Items.AMETHYST_SHARD) == 0,
                    "refused output consumed quartz or left an unpaid result");
            fire(h, 1, true);
            h.assertTrue(lying(h, at, Items.AMETHYST_SHARD) == 1, "the quartz lying in the beam wasn't cut");
            h.assertTrue(lying(h, at, Items.QUARTZ) == 2, "the rest of the quartz's stack is gone");
            fire(h, TICKS - 1, true);
            h.assertTrue(lying(h, at, Items.QUARTZ) == 2 && lying(h, at, Items.AMETHYST_SHARD) == 1,
                    "old progress leaked into the next item");
            fire(h, 1, true);
            h.assertTrue(lying(h, at, Items.QUARTZ) == 1 && lying(h, at, Items.AMETHYST_SHARD) == 2,
                    "the second paid split lost or duplicated an item");
        });
    }

    /** One job per beam: the nearer depot's item is cut first, and the farther one is untouched meanwhile. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void theBeamWorksTheFirstItemInItsPath(GameTestHelper h) {
        withStandIn(h, () -> {
            IItemHandler near = depot(h, DEPOT, new ItemStack(Items.QUARTZ));
            IItemHandler far = depot(h, FAR_DEPOT, new ItemStack(Items.QUARTZ));
            fire(h, TICKS, true);
            h.assertTrue(count(near, Items.AMETHYST_SHARD) == 1, "the nearer depot's quartz wasn't cut first");
            h.assertTrue(count(far, Items.AMETHYST_SHARD) == 0, "the farther depot's quartz was cut in the same 40 ticks");
            // A real pack may fire the newly made shard. It still precedes the farther depot.
            var level = h.getLevel();
            var shard = new SingleRecipeInput(new ItemStack(Items.AMETHYST_SHARD));
            var firing = level.getRecipeManager().getRecipeFor(ThermalRecipe.FIRING.get(), shard, level);
            if (firing.isPresent()) {
                var product = firing.get().value().assemble(shard, level.registryAccess());
                h.assertTrue(!product.isEmpty() && product.getCount() == 1, "invalid firing product");
                fire(h, TICKS - 1, true);
                h.assertTrue(count(near, Items.AMETHYST_SHARD) == 1 && count(far, Items.QUARTZ) == 1, "early second job");
                fire(h, 1, true);
                h.assertTrue(count(near, product.getItem()) == 1 && count(near, Items.AMETHYST_SHARD) == 0
                        && count(far, Items.QUARTZ) == 1, "the nearer firing did not own the next 40 pulses");
            }
            fire(h, TICKS - 1, true);
            h.assertTrue(count(far, Items.QUARTZ) == 1 && count(far, Items.AMETHYST_SHARD) == 0, "early far cut");
            fire(h, 1, true);
            h.assertTrue(count(far, Items.AMETHYST_SHARD) == 1 && count(far, Items.QUARTZ) == 0,
                    "the farther depot's quartz wasn't cut next");
        });
    }

    /** Nothing the beam can work: it takes no FE, so the beam's FE goes on to its target. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void anItemWithNoResultTakesNothing(GameTestHelper h) {
        withStandIn(h, () -> {
            IItemHandler inv = depot(h, DEPOT, new ItemStack(Items.STICK));
            fire(h, TICKS * 2, false);
            h.assertTrue(count(inv, Items.STICK) == 1, "the beam changed a stick");
        });
    }
}
