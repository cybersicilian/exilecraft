package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.larder.TankLoads;
import com.cybersicilian.exile_core.mixin.AbstractFurnaceAccess;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cooking stations keep both loads, the toxin load ({@link GrownWhere}) and the contamination load
 * ({@link LandContamination}) (#2811, #2820): the furnace pools the toxin load over its output slot as it does the
 * contamination load ({@code FurnaceLoadMixin}); a potato roasted on a campfire comes off as tainted and hot as it went
 * on ({@code CampfireLoadMixin}); Twilight Forest's drying rack keeps the raw item's loads ({@code DryingRackKeepsMixin},
 * {@code -PwithTwilight}); Kaleidoscope's stockpot shares its inputs' loads over its servings, botched or not
 * ({@code StockpotBotchMixin}, {@code -PwithKaleidoscope}). The mod cases pass (skip) without their mod. The keg's cases
 * are {@code KegLoadsGameTest}. No station rounds a hot input's load away ({@code Contamination.batchShare}, #2822).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StationLoadsGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final Toxins.Load TAINT = new Toxins.Load(2, 1);
    /** A contamination load that survives the 0.01 floor when halved and pooled. */
    private static final double HOT = 0.6;
    private static final ResourceLocation RACK = ResourceLocation.fromNamespaceAndPath("twilightforest", "oak_drying_rack");
    private static final ResourceLocation DRYING = ResourceLocation.fromNamespaceAndPath("twilightforest", "drying");
    private static final ResourceLocation STOCKPOT = ResourceLocation.fromNamespaceAndPath("kaleidoscopecookery", "stockpot");

    private StationLoadsGameTest() {}

    /** A tainted potato bakes tainted; a clean one baked onto it pools the slot to the shared load, rounded up. */
    @GameTest(template = "empty")
    public static void aTaintedPotatoBakesTainted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<?> recipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(Items.POTATO)), level).orElse(null);
        if (recipe == null) {
            ExileCore.LOGGER.info("StationLoadsGameTest: no potato smelting recipe; the furnace case is skipped");
            helper.succeed();
            return;
        }
        helper.setBlock(AT, Blocks.FURNACE);
        if (!(helper.<BlockEntity>getBlockEntity(AT) instanceof AbstractFurnaceBlockEntity furnace)) {
            helper.fail("no furnace block entity");
            return;
        }
        NonNullList<ItemStack> items = ((AbstractFurnaceAccess) furnace).exile$items();
        ItemStack[] feed = {tainted(new ItemStack(Items.POTATO)), new ItemStack(Items.POTATO)};
        Toxins.Load[] want = {TAINT, Toxins.Load.pooled(TAINT, 1, Toxins.Load.NONE, 1)};
        for (int i = 0; i < feed.length; i++) {
            items.set(0, feed[i].copy());
            helper.assertTrue(AbstractFurnaceAccess.exile$burn(level.registryAccess(), recipe, items, furnace.getMaxStackSize(), furnace),
                    "smelt " + (i + 1) + " ran (a tainted output must not stall the furnace)");
            ItemStack out = items.get(2);
            helper.assertTrue(out.is(Items.BAKED_POTATO) && out.getCount() == i + 1, "smelt " + (i + 1) + " gave " + out);
            helper.assertTrue(GrownWhere.load(out).equals(want[i]), "baked potatoes after smelt " + (i + 1) + " carry "
                    + GrownWhere.load(out) + ", not " + want[i]);
        }
        helper.succeed();
    }

    /** A tainted, hot potato roasted on a lit campfire drops a baked potato carrying both its loads. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCampfireRoastKeepsBothLoads(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.CAMPFIRE);
        if (!(helper.<BlockEntity>getBlockEntity(AT) instanceof CampfireBlockEntity fire)) {
            helper.fail("no campfire block entity");
            return;
        }
        ItemStack raw = tainted(new ItemStack(Items.POTATO));
        helper.assertTrue(fire.placeFood(null, raw.copy(), 2), "the campfire took no potato");
        BlockPos at = helper.absolutePos(AT);
        helper.succeedWhen(() -> {
            ItemStack cooked = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).stream()
                    .map(ItemEntity::getItem).filter(s -> s.is(Items.BAKED_POTATO)).findFirst().orElse(ItemStack.EMPTY);
            helper.assertFalse(cooked.isEmpty(), "nothing roasted yet");
            sameLoads(helper, cooked, raw, "the roasted potato");
        });
    }

    /** What a drying recipe takes, tainted and hot, dries on Twilight Forest's rack keeping both loads. */
    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void theDryingRackKeepsBothLoads(GameTestHelper helper) {
        Block rack = BuiltInRegistries.BLOCK.get(RACK);
        ServerLevel level = helper.getLevel();
        Optional<ItemStack> input = rack == Blocks.AIR ? Optional.empty() : dryable(level);
        if (input.isEmpty()) {
            ExileCore.LOGGER.info("StationLoadsGameTest: no drying rack or drying recipe; run with -PwithTwilight");
            helper.succeed();
            return;
        }
        helper.setBlock(AT, rack);
        BlockEntity be = helper.getBlockEntity(AT);
        HolderLookup.Provider reg = level.registryAccess();
        ItemStack raw = tainted(input.get().copyWithCount(1));
        CompoundTag tag = be.saveWithoutMetadata(reg);
        tag.put("item", raw.save(reg));   // the rack's one slot, as it saves it
        be.loadWithComponents(tag, reg);
        helper.succeedWhen(() -> {
            ItemStack now = ItemStack.parseOptional(reg, be.saveWithoutMetadata(reg).getCompound("item"));
            helper.assertTrue(!now.isEmpty() && !now.is(raw.getItem()), "nothing dried yet: " + now);
            close(helper, LandContamination.load(now), HOT / now.getCount(), "the dried item's contamination load");
            if (FoodStacks.food(now) != null) {
                helper.assertTrue(GrownWhere.load(now).equals(TAINT), "the dried food carries " + GrownWhere.load(now) + ", not " + TAINT);
            }
        });
    }

    /** Kaleidoscope's stockpot settles a pot of tainted, hot vegetables; its servings share both loads. */
    @GameTest(template = "empty")
    @SuppressWarnings("unchecked")
    public static void aStockpotSharesItsInputsLoads(GameTestHelper helper) {
        Block pot = BuiltInRegistries.BLOCK.get(STOCKPOT);
        if (pot == Blocks.AIR) {
            ExileCore.LOGGER.info("StationLoadsGameTest: no stockpot without Kaleidoscope Cookery; run with -PwithKaleidoscope");
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        helper.setBlock(AT, pot);
        BlockEntity be = helper.getBlockEntity(AT);
        List<ItemStack> in = List.of(tainted(new ItemStack(Items.POTATO)), tainted(new ItemStack(Items.CARROT)));
        ItemStack result;
        try {   // read by name: Exile Core has no compile dependency on Kaleidoscope Cookery
            NonNullList<ItemStack> inputs = (NonNullList<ItemStack>) be.getClass().getMethod("getInputs").invoke(be);
            for (int i = 0; i < in.size(); i++) inputs.set(i, in.get(i).copy());
            be.getClass().getMethod("setRecipe", Level.class).invoke(be, level);
            result = (ItemStack) be.getClass().getMethod("getResult").invoke(be);
        } catch (ReflectiveOperationException e) {
            helper.fail("the stockpot has no getInputs, setRecipe or getResult: " + e);
            return;
        }
        helper.assertFalse(result.isEmpty(), "the stockpot settled no result");
        Toxins.Load want = Toxins.Load.dish(List.of(GrownWhere.total(in)), result.getCount());
        helper.assertTrue(GrownWhere.load(result).equals(want), "the pot's servings carry " + GrownWhere.load(result) + ", not " + want);
        close(helper, LandContamination.load(result), LandContamination.total(in) / result.getCount(), "the pot's contamination load");
        helper.succeed();
    }

    /**
     * No station rounds a hot input away (#2822): one item at the floor baked onto 63 clean ones, a pot's meal levelled
     * into a clean output, and a keg batch poured over sixteen servings, then watered down, all keep
     * {@link Contamination#FLOOR} each.
     */
    @GameTest(template = "empty")
    public static void aHotInputNeverRoundsAway(GameTestHelper helper) {
        double floor = Contamination.FLOOR;
        ItemStack baked = new ItemStack(Items.BAKED_POTATO, 64);
        LandContamination.carryBatch(baked, floor, 1);
        close(helper, LandContamination.load(baked), floor, "63 clean potatoes with one hot one baked on");
        ItemStack meal = new ItemStack(Items.BAKED_POTATO, 1), out = new ItemStack(Items.BAKED_POTATO, 63);
        LandContamination.carryBatch(meal, floor, 1);
        LandContamination.level(meal, out);
        close(helper, LandContamination.load(out), floor, "a hot meal levelled into a clean output");
        FluidStack tank = new FluidStack(Fluids.WATER, 4000);
        TankLoads keg = new TankLoads();
        keg.brewed(tank, Toxins.Load.NONE, floor);
        close(helper, LandContamination.load(keg.stamp(new ItemStack(Items.POTION), tank)), floor, "a hot keg batch's serving");
        keg.piped(new FluidStack(Fluids.WATER, 8000), 4000);
        close(helper, LandContamination.load(keg.stamp(new ItemStack(Items.POTION), tank)), floor, "a watered-down keg's serving");
        helper.succeed();
    }

    /** The first input of a Twilight Forest drying recipe (by id), else empty. */
    private static Optional<ItemStack> dryable(ServerLevel level) {
        return level.getRecipeManager().getRecipes().stream()
                .filter(h -> DRYING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(h.value().getType())))
                .sorted(java.util.Comparator.comparing((RecipeHolder<?> h) -> h.id().toString()))
                .flatMap(h -> h.value().getIngredients().stream().filter(i -> !i.isEmpty()).limit(1))
                .map(i -> i.getItems()[0].copy()).findFirst();
    }

    private static ItemStack tainted(ItemStack s) {
        s.set(ExileFood.TOXINS.get(), TAINT);
        LandContamination.carryBatch(s, HOT * s.getCount(), s.getCount());
        return s;
    }

    private static void sameLoads(GameTestHelper helper, ItemStack got, ItemStack want, String what) {
        helper.assertTrue(GrownWhere.load(got).equals(GrownWhere.load(want)), what + " carries " + GrownWhere.load(got) + ", not " + GrownWhere.load(want));
        close(helper, LandContamination.load(got), LandContamination.load(want), what + "'s contamination load");
    }

    private static void close(GameTestHelper helper, double got, double want, String what) {
        helper.assertTrue(Math.abs(got - want) < 0.011, what + ": want " + want + ", got " + got);
    }
}
