package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.Beverages;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Vector3f;

/**
 * Brewin' and Chewin's keg keeps both loads (#2811, #2820, {@code KegLoadsMixin}, {@link TankLoads}): a worker brews
 * beer from tainted, hot inputs and every tankard poured carries one serving's share; an item ferment at room
 * temperature carries its inputs' loads onto its output; a keg broken while it holds a drink keeps the loads on its item
 * and pours them again once placed; fluid piped in dilutes the servings and a tank piped dry forgets them. Each passes
 * (skips) without Brewin' and Chewin' ({@code -PwithBrewin} puts it on the GameTest runtime).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KegLoadsGameTest {
    private static final BlockPos KEG = new BlockPos(1, 1, 1), IN = new BlockPos(2, 1, 1), OUT = new BlockPos(1, 1, 2),
            KEG_AGAIN = new BlockPos(4, 1, 4);
    private static final ResourceLocation KEG_ID = ResourceLocation.fromNamespaceAndPath("brewinandchewin", "keg");
    private static final ResourceLocation BEER = ResourceLocation.fromNamespaceAndPath("brewinandchewin", "beer");
    /** What each test input carries: both metals, and a contamination load that survives the 0.01 floor when shared. */
    private static final Toxins.Load TAINT = new Toxins.Load(2, 1);
    private static final double HOT = 0.6;
    private static final int ROOM = 3, BREWER_LEVEL = 10, OUTPUT_SLOT = 5;

    private KegLoadsGameTest() {}

    /** Long enough for the keg's own ferment, which no test hook shortens. */
    @GameTest(template = "empty", timeoutTicks = 30000)
    public static void beerFromTaintedInputsPoursTaintedServings(GameTestHelper helper) {
        if (noKeg(helper)) return;
        brewAndCheck(helper, BuiltInRegistries.ITEM.get(BEER), true);
    }

    @GameTest(template = "empty", timeoutTicks = 30000)
    public static void anItemFermentKeepsItsInputsLoads(GameTestHelper helper) {
        if (noKeg(helper)) return;
        Optional<Item> order = roomItemFerment(helper.getLevel());
        if (order.isEmpty()) {
            ExileCore.LOGGER.info("KegLoadsGameTest: no item ferment at room temperature; the item case is skipped");
            helper.succeed();
            return;
        }
        brewAndCheck(helper, order.get(), false);
    }

    /** #2820, done when: a broken keg keeps its drink's loads, and the placed keg pours them. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenKegKeepsItsDrinksLoads(GameTestHelper helper) {
        Optional<Filled> f = filledKeg(helper, KEG, 2);
        if (f.isEmpty()) return;
        ServerLevel level = helper.getLevel();
        HolderLookup.Provider reg = level.registryAccess();
        ItemStack want = f.get().loads().stamp(new ItemStack(f.get().drink().drink()), f.get().tank());
        helper.assertFalse(GrownWhere.load(want).clean(), "a serving of the test batch carries no toxin load");

        BlockPos at = helper.absolutePos(KEG);
        Item kegItem = level.getBlockState(at).getBlock().asItem();
        level.destroyBlock(at, true);
        ItemStack dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2)).stream()
                .map(ItemEntity::getItem).filter(s -> s.is(kegItem)).findFirst().orElse(ItemStack.EMPTY);
        helper.assertFalse(dropped.isEmpty(), "the broken keg dropped no keg");
        CustomData data = dropped.get(DataComponents.BLOCK_ENTITY_DATA);
        helper.assertTrue(data != null, "the dropped keg carries no drink (copy_drink)");
        TankLoads kept = new TankLoads();
        kept.load(data.copyTag());
        helper.assertFalse(kept.clean(), "the dropped keg's drink lost its loads");

        helper.setBlock(KEG_AGAIN, Block.byItem(kegItem));
        BlockEntity again = helper.getBlockEntity(KEG_AGAIN);
        helper.assertTrue(again != null && data.loadInto(again, reg), "the keg's item did not load into a placed keg");
        BlockPos againAt = helper.absolutePos(KEG_AGAIN);
        helper.assertTrue(TankLoads.tank(level, againAt).getAmount() == f.get().tank().getAmount(), "the placed keg lost its drink");
        IItemHandler tap = level.getCapability(Capabilities.ItemHandler.BLOCK, againAt, Direction.DOWN);
        helper.assertTrue(tap != null && tap.insertItem(KegWork.CONTAINER_SLOT, new ItemStack(f.get().drink().container()), false).isEmpty(),
                "the placed keg's tap took no cup");
        ItemStack[] poured = {ItemStack.EMPTY};
        helper.succeedWhen(() -> {
            if (poured[0].isEmpty()) poured[0] = Ferment.of(again).map(fm -> fm.takeReady(level, againAt)).orElse(ItemStack.EMPTY);
            helper.assertTrue(poured[0].is(f.get().drink().drink()), "the placed keg poured nothing yet");
            sameLoads(helper, poured[0], want, "a drink poured from the placed keg");
        });
    }

    /** #2820: a serving of fluid piped in pools as a clean one, halving the loads; a tank piped dry forgets them. */
    @GameTest(template = "empty")
    public static void pipedFluidDilutesAndADryTankForgets(GameTestHelper helper) {
        Optional<Filled> f = filledKeg(helper, KEG, 1);
        if (f.isEmpty()) return;
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(KEG);
        IFluidHandler pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        helper.assertTrue(pipe != null, "the keg has no fluid handler");
        Item drink = f.get().drink().drink();
        int mb = f.get().drink().mb();
        ItemStack before = f.get().loads().stamp(new ItemStack(drink), f.get().tank());
        int added = pipe.fill(new FluidStack(f.get().drink().fluid(), mb), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(added == mb, "the pipe put in " + added + " of " + mb + " mB");

        FluidStack now = TankLoads.tank(level, at);
        ItemStack diluted = loadsOf(helper.getBlockEntity(KEG), level).stamp(new ItemStack(drink), now);
        Toxins.Load wantTaint = Toxins.Load.pooled(GrownWhere.load(before), 1, Toxins.Load.NONE, 1);
        helper.assertTrue(GrownWhere.load(diluted).equals(wantTaint), "piped-in beer pooled to " + GrownWhere.load(diluted) + ", not " + wantTaint);
        close(helper, LandContamination.load(diluted), LandContamination.load(before) / 2, "piped-in beer halves the contamination");

        pipe.drain(now.getAmount(), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(TankLoads.tank(level, at).isEmpty(), "the pipe left beer in the keg");
        helper.assertTrue(loadsOf(helper.getBlockEntity(KEG), level).clean(), "a keg piped dry kept its loads");
        helper.succeed();
    }

    /**
     * #2825: beer piped out of a loaded keg carries a serving's loads on the fluid, and the clean keg it is piped into
     * pools them, keeps its own tank bare (its pouring recipes still match) and pours drinks as loaded as the first's.
     */
    @GameTest(template = "empty")
    public static void pipedOutBeerKeepsItsLoads(GameTestHelper helper) {
        Optional<Filled> f = filledKeg(helper, KEG, 1);
        if (f.isEmpty()) return;
        ServerLevel level = helper.getLevel();
        IFluidHandler from = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(KEG), Direction.UP);
        Item drink = f.get().drink().drink();
        ItemStack want = f.get().loads().stamp(new ItemStack(drink), f.get().tank());
        FluidStack piped = from.drain(f.get().drink().mb(), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(piped.getAmount() == f.get().drink().mb(), "the pipe drew " + piped.getAmount() + " mB");
        helper.assertTrue(GrownWhere.load(want).equals(piped.getOrDefault(ExileFood.TOXINS.get(), Toxins.Load.NONE)),
                "beer piped out carries " + piped.get(ExileFood.TOXINS.get()) + ", not " + GrownWhere.load(want));

        helper.setBlock(KEG_AGAIN, BuiltInRegistries.BLOCK.get(KEG_ID));
        BlockPos againAt = helper.absolutePos(KEG_AGAIN);
        IFluidHandler into = level.getCapability(Capabilities.FluidHandler.BLOCK, againAt, Direction.UP);
        helper.assertTrue(into != null && into.fill(piped, IFluidHandler.FluidAction.EXECUTE) == piped.getAmount(),
                "the clean keg refused the piped beer");
        FluidStack held = TankLoads.tank(level, againAt);
        helper.assertTrue(TankLoads.unloaded(held) == held, "the second keg's tank keeps the loads on its fluid: " + held);
        ItemStack poured = loadsOf(helper.getBlockEntity(KEG_AGAIN), level).stamp(new ItemStack(drink), held);
        sameLoads(helper, poured, want, "a drink of beer piped into a clean keg");
        helper.succeed();
    }

    /** A keg at {@code rel} filled through its capability with {@code servings} of beer whose loads are set as a batch's. */
    private record Filled(Beverages.Resolved drink, FluidStack tank, TankLoads loads) {}

    private static Optional<Filled> filledKeg(GameTestHelper helper, BlockPos rel, int servings) {
        if (noKeg(helper)) return Optional.empty();
        Optional<Beverages.Resolved> drink = beer();
        helper.assertTrue(drink.isPresent(), "beer has no beverage row (exile/beverages/brewinandchewin.json)");
        ServerLevel level = helper.getLevel();
        helper.setBlock(rel, BuiltInRegistries.BLOCK.get(KEG_ID));
        BlockPos at = helper.absolutePos(rel);
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        helper.assertTrue(h != null, "the keg has no fluid handler");
        int want = drink.get().mb() * servings;
        helper.assertTrue(h.fill(new FluidStack(drink.get().fluid(), want), IFluidHandler.FluidAction.EXECUTE) == want,
                "the keg took less than " + want + " mB of beer");
        FluidStack tank = TankLoads.tank(level, at).copy();
        TankLoads loads = new TankLoads();
        loads.brewed(tank, new Toxins.Load(TAINT.mercury() * servings, TAINT.arsenic() * servings), HOT * servings);
        BlockEntity keg = helper.getBlockEntity(rel);
        CompoundTag tag = keg.saveWithoutMetadata(level.registryAccess());
        loads.save(tag);
        keg.loadWithComponents(tag, level.registryAccess());
        helper.assertFalse(loadsOf(keg, level).clean(), "the keg did not take the batch's loads (KegLoadsMixin)");
        return Optional.of(new Filled(drink.get(), tank, loads));
    }

    /** A worker brews {@code order} from tainted, hot inputs (as {@code KegWorkGameTest}); what it turns out carries them. */
    private static void brewAndCheck(GameTestHelper helper, Item order, boolean drinkResult) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(KEG, BuiltInRegistries.BLOCK.get(KEG_ID));
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        helper.setBlock(OUT, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        BlockPos keg = helper.absolutePos(KEG);
        Optional<KegBrews.Brew> brew = KegBrews.forOrder(level, new ItemStack(order));
        helper.assertTrue(brew.isPresent(), "no fermenting recipe turns out " + order);
        Optional<Beverages.Resolved> drink = drinkResult ? beer() : Optional.empty();
        helper.assertTrue(!drinkResult || drink.isPresent(), "beer has no beverage row");

        List<ItemStack> supply = new ArrayList<>();
        int inputs = 0;
        for (Ingredient i : brew.get().inputs()) {
            supply.add(tainted(i.getItems()[0].copyWithCount(1)));
            inputs++;
        }
        brew.get().base().map(KegBrews.Base::ghost).filter(g -> !g.isEmpty()).ifPresent(g -> supply.add(g.copy()));
        int servings = drink.map(d -> brew.get().base().map(KegBrews.Base::mb).orElse(d.mb()) / d.mb()).orElse(0);
        drink.ifPresent(d -> supply.add(new ItemStack(d.container(), servings)));
        WorkCrateBlockEntity in = (WorkCrateBlockEntity) helper.getBlockEntity(IN);
        helper.assertTrue(supply.size() <= WorkCrateBlockEntity.SLOTS, "the batch does not fit the in crate");
        for (int slot = 0; slot < supply.size(); slot++) in.setItem(slot, supply.get(slot));
        Worktop.place(level, helper.absolutePos(OUT), WorkCrateBlock.SAMPLE, new ItemStack(order), new Vector3f());

        Toxins.Load total = new Toxins.Load(TAINT.mercury() * inputs, TAINT.arsenic() * inputs);
        double totalHot = HOT * inputs;
        Worker brewer = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3)),
                skill -> BREWER_LEVEL, stack -> stack);
        helper.succeedWhen(() -> {
            StationWork.Result r = StationWork.step(level, keg, brewer, WorkCrates.supply(level, keg), WorkCrates.output(level, keg));
            helper.assertTrue(r.outcome() != StationWork.Outcome.BLOCKED && r.outcome() != StationWork.Outcome.FULL,
                    "the keg stopped: " + r.outcome() + " " + r.step());
            List<ItemStack> made = outOf((WorkCrateBlockEntity) helper.getBlockEntity(OUT), order);
            int count = made.stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(count > 0 && (!drinkResult || count == servings), "turned out " + count + " " + order + " so far");
            Set<Toxins.Load> loads = made.stream().map(GrownWhere::load).collect(Collectors.toSet());
            helper.assertTrue(loads.size() == 1, "the batch's " + order + " differ in load: " + loads + " (they must stack)");
            Toxins.Load want = Toxins.Load.dish(List.of(total), count);
            helper.assertTrue(loads.contains(want), order + " carries " + loads + ", not " + want);
            close(helper, LandContamination.load(made.get(0)), totalHot / count, order + "'s contamination load");
        });
    }

    /** A fermenting recipe at room temperature whose result is an item, not a drink with a beverage row. */
    private static Optional<Item> roomItemFerment(ServerLevel level) {
        Set<ResourceLocation> drinks = Beverages.INSTANCE.rows().stream().map(Beverages.Row::drink).collect(Collectors.toSet());
        return level.getRecipeManager().getRecipes().stream()
                .filter(h -> KegBrews.FERMENTING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(h.value().getType())))
                .filter(h -> KegBrews.temperature(level, h.value()) == ROOM)
                .sorted(Comparator.comparing((RecipeHolder<?> h) -> h.id().toString()))
                .map(h -> h.value().getResultItem(level.registryAccess()))
                .filter(s -> !s.isEmpty() && FoodStacks.food(s) != null && !drinks.contains(BuiltInRegistries.ITEM.getKey(s.getItem())))
                .map(ItemStack::getItem).findFirst();
    }

    private static boolean noKeg(GameTestHelper helper) {
        if (BuiltInRegistries.BLOCK.get(KEG_ID) != Blocks.AIR) return false;
        ExileCore.LOGGER.info("KegLoadsGameTest: no keg without Brewin' and Chewin'; run with -PwithBrewin");
        helper.succeed();
        return true;
    }

    private static Optional<Beverages.Resolved> beer() {
        return Beverages.INSTANCE.rows().stream().filter(r -> r.drink().equals(BEER)).flatMap(r -> r.resolve().stream()).findFirst();
    }

    private static ItemStack tainted(ItemStack s) {
        s.set(ExileFood.TOXINS.get(), TAINT);
        LandContamination.carryBatch(s, HOT * s.getCount(), s.getCount());
        return s;
    }

    /** The loads the keg block entity holds, as it saves them. */
    private static TankLoads loadsOf(BlockEntity keg, ServerLevel level) {
        TankLoads t = new TankLoads();
        t.load(keg.saveWithoutMetadata(level.registryAccess()));
        return t;
    }

    private static List<ItemStack> outOf(WorkCrateBlockEntity crate, Item item) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(item)) out.add(crate.getItem(i));
        return out;
    }

    private static void sameLoads(GameTestHelper helper, ItemStack got, ItemStack want, String what) {
        helper.assertTrue(GrownWhere.load(got).equals(GrownWhere.load(want)), what + " carries " + GrownWhere.load(got) + ", not " + GrownWhere.load(want));
        close(helper, LandContamination.load(got), LandContamination.load(want), what + "'s contamination load");
    }

    private static void close(GameTestHelper helper, double got, double want, String what) {
        helper.assertTrue(Math.abs(got - want) < 0.011, what + ": want " + want + ", got " + got);
    }
}
