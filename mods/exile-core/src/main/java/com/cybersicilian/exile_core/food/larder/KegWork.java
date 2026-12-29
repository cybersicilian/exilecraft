package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.Beverages;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Workables;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Brewin' and Chewin's keg as a station a townsperson works (#2806, docs/station-work.md), training Fermentation: the
 * brewer's trade. The batch is the out crate's order (its fermenting recipe, {@link KegBrews}), else the keg's last
 * batch; with neither it waits for one. A worker lays the batch's inputs in one at a time through the top and fills
 * its base from a bucket (the empty bucket goes to the out crate), as a player does by hand ({@code HandFed}); the keg
 * ferments on its own; then the worker pours the drink, one serving a stroke, by setting the drink's container
 * ({@link Beverages}: a tankard for beer) in the keg's tap, and takes what the keg pours to the out crate; the pour
 * names every cup the tank still fills, so a hauler brings them in one trip (#2813). The pour is
 * the hand work: it trains Fermentation and is paced by it. A ferment that ends as an item is taken as it lands.
 *
 * <p>Everything goes through the keg's own sided capabilities (the top its four inputs; any other face its container
 * slot and its output) and its fluid tank, so Exile Core needs no compile dependency on the mod. The kegs are the
 * block tag {@code exile_core:station_kegs}, empty of anything not loaded.
 */
public final class KegWork implements Workable {
    public static final TagKey<Block> KEGS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "station_kegs"));
    /** The keg's container slot, reached from any face but the top. */
    static final int CONTAINER_SLOT = 4;
    /** Ticks to look again when every input is in and the ferment has not started yet. */
    static final int SETTLING = 20;
    private static final String SKILL = "fermentation";

    private KegWork() {}

    /** Registers the kegs as stations; from {@code ExileFood.init}. */
    public static int remaining(ServerLevel level, BlockPos pos) {
        var be = level.getBlockEntity(pos);
        return be == null ? 0 : Ferment.of(be).map(f -> f.clock(be)).map(Ferment.Clock::left).orElse(0);
    }

    public static boolean topUp(ServerLevel level, BlockPos pos, ItemStack held, net.minecraft.server.level.ServerPlayer p) {
        if (remaining(level,pos)==0 || held.isEmpty()) return false;
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        if (tank == null || tank.getTanks()==0 || tank.getFluidInTank(0).isEmpty()) return false;
        var fluid = FluidUtil.getFluidContained(held.copyWithCount(1)).orElse(null);
        if (fluid == null || !net.neoforged.neoforge.fluids.FluidStack.isSameFluidSameComponents(fluid,tank.getFluidInTank(0))) return false;
        var result = FluidUtil.tryEmptyContainer(held.copyWithCount(1),tank,Integer.MAX_VALUE,null,true);
        if (!result.isSuccess()) return false;
        held.shrink(1);
        if (!result.getResult().isEmpty() && !p.addItem(result.getResult())) p.drop(result.getResult(),false);
        return true;
    }

    public static void register() {
        Workables.register(KEGS, new KegWork());
    }

    /** What the keg wants next, and the item inputs and base it is still short of when that is a load. */
    private record Plan(Step step, List<Ingredient> inputs, Optional<KegBrews.Base> base) {
        static Plan of(Step step) {
            return new Plan(step, List.of(), Optional.empty());
        }

        boolean wantsFluid(ItemStack s) {
            return base.filter(b -> b.fills(s)).isPresent();
        }

        boolean wantsItem(ItemStack s) {
            return inputs.stream().anyMatch(i -> i.test(s));
        }
    }

    @Override
    public Step next(ServerLevel level, BlockPos pos) {
        return plan(level, pos).step();
    }

    private Plan plan(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        Optional<Ferment> keg = be == null ? Optional.empty() : Ferment.of(be);
        if (keg.isEmpty()) return Plan.of(new Step.Blocked(List.of()));
        ItemStack ready = keg.get().ready(level, pos);
        if (!ready.isEmpty()) return Plan.of(new Step.Take(ready));
        Ferment.Clock clock = keg.get().clock(be);
        if (clock != null) return Plan.of(new Step.Wait(clock.left()));

        ItemStack order = WorkCrates.order(level, pos);
        Optional<KegBrews.Brew> brew = order.isEmpty()
                ? KegBrews.byId(level, be instanceof LastFerment k ? k.exile$lastFerment() : null)
                : KegBrews.forOrder(level, order);
        FluidStack tank = tank(level, pos);
        Optional<Beverages.Resolved> drink = drink(tank, brew);
        if (drink.isPresent()) {            // a finished drink in the tank: pour it, a serving a stroke
            if (tank.getAmount() < drink.get().mb()) return Plan.of(new Step.Blocked(List.of(pos)));
            Item cup = drink.get().container();
            int servings = tank.getAmount() / drink.get().mb();   // a cup a serving: the whole pour in one haul (#2813)
            return Plan.of(new Step.Stroke("pour", s -> s.is(cup), List.of(new ItemStack(cup)), servings));
        }
        if (brew.isEmpty()) return Plan.of(new Step.Blocked(List.of(pos)));   // nothing ordered, nothing brewed before

        // What the batch still lacks: each input in its own slot, then the base.
        Optional<Lack> short_ = lack(level, pos, brew.get(), tank);
        if (short_.isEmpty()) return Plan.of(new Step.Blocked(List.of(pos)));
        List<Ingredient> missing = short_.get().inputs();
        Optional<KegBrews.Base> fill = short_.get().base();
        if (missing.isEmpty() && fill.isEmpty()) return Plan.of(new Step.Wait(SETTLING));

        List<ItemStack> ghosts = new ArrayList<>();
        List<Step.Need> batch = new ArrayList<>();   // each input and the base on its own, for the hauler (#2809)
        for (Ingredient i : missing) {
            ItemStack ghost = i.getItems().length > 0 ? i.getItems()[0].copyWithCount(1) : ItemStack.EMPTY;
            if (!ghost.isEmpty()) ghosts.add(ghost);
            batch.add(new Step.Need(i, ghost, 1));
        }
        fill.ifPresent(b -> {
            if (!b.ghost().isEmpty()) ghosts.add(b.ghost().copy());
            batch.add(new Step.Need(b::fills, b.ghost(), 1));
        });
        List<Ingredient> lack = List.copyOf(missing);
        Predicate<ItemStack> takes = s -> lack.stream().anyMatch(i -> i.test(s)) || fill.filter(b -> b.fills(s)).isPresent();
        return new Plan(new Step.Load("brew", takes, ghosts, Optional.empty(), batch), lack, fill);
    }

    /** What a batch still lacks in a keg: the item inputs not yet laid in, and its base when the tank is short of it. */
    record Lack(List<Ingredient> inputs, Optional<KegBrews.Base> base) {}

    /**
     * What {@code brew} still lacks in the keg at {@code pos}, whose tank holds {@code tank}; empty when the batch
     * can't go in as the keg stands (no input face, something else in a slot, another fluid in the tank). Shared by
     * the worker's plan and the cellar's courier ({@link BrewinKeg#refill}, #2739).
     */
    static Optional<Lack> lack(ServerLevel level, BlockPos pos, KegBrews.Brew brew, FluidStack tank) {
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (top == null) return Optional.empty();
        List<Ingredient> missing = new ArrayList<>(brew.inputs());
        for (int slot = 0; slot < top.getSlots(); slot++) {
            ItemStack in = top.getStackInSlot(slot);
            if (in.isEmpty()) continue;
            int i = index(missing, in);
            if (i < 0) return Optional.empty();   // something else lies in it
            missing.remove(i);
        }
        Optional<KegBrews.Base> base = brew.base();
        if (base.isPresent() && !tank.isEmpty() && !base.get().holds(tank)) return Optional.empty();
        return Optional.of(new Lack(List.copyOf(missing), base.filter(b -> tank.getAmount() < b.mb())));
    }

    private static int index(List<Ingredient> list, ItemStack s) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).test(s)) return i;
        return -1;
    }

    /** The tank's contents (empty without a fluid handler). */
    static FluidStack tank(ServerLevel level, BlockPos pos) {
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        return h == null || h.getTanks() == 0 ? FluidStack.EMPTY : h.getFluidInTank(0);
    }

    /** The drink the tank holds, when it holds one that is not the batch's base (water waits for its inputs). */
    private static Optional<Beverages.Resolved> drink(FluidStack tank, Optional<KegBrews.Brew> brew) {
        if (tank.isEmpty() || brew.flatMap(KegBrews.Brew::base).filter(b -> b.holds(tank)).isPresent()) return Optional.empty();
        ResourceLocation fluid = BuiltInRegistries.FLUID.getKey(tank.getFluid());
        return Beverages.INSTANCE.rows().stream().filter(r -> r.fluid().equals(fluid))
                .flatMap(r -> r.resolve().stream()).findFirst();
    }

    @Override
    public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        Plan p = plan(level, pos);
        if (!(p.step() instanceof Step.Load) || held.isEmpty()) return false;
        if (p.wantsFluid(held)) return fill(level, pos, held, who);
        return p.wantsItem(held) && layIn(level, pos, held, who);
    }

    /** Empties one bucket of the base into the tank; the empty bucket goes to the worker. */
    private static boolean fill(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        if (tank == null) return false;
        FluidActionResult r = FluidUtil.tryEmptyContainer(held.copyWithCount(1), tank, Integer.MAX_VALUE, null, true);
        if (!r.isSuccess()) return false;
        if (who.spends()) {
            held.shrink(1);
            who.receive(r.getResult());
        }
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.0F);
        return true;
    }

    /** Lays one item in, in an empty input slot of its own (a recipe that takes an input twice takes two slots). */
    private static boolean layIn(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (top == null) return false;
        for (int slot = 0; slot < top.getSlots(); slot++) {
            if (!top.getStackInSlot(slot).isEmpty() || !top.insertItem(slot, held.copyWithCount(1), false).isEmpty()) continue;
            if (who.spends()) held.shrink(1);
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.4F, 1.4F);
            return true;
        }
        return false;
    }

    /** The pour: one container set in the tap, which the keg fills from its tank into its output. */
    @Override
    public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
        if (!(plan(level, pos).step() instanceof Step.Stroke pour) || tool.isEmpty() || !pour.tool().test(tool)) return false;
        IItemHandler tap = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        if (tap == null || !tap.insertItem(CONTAINER_SLOT, tool.copyWithCount(1), false).isEmpty()) return false;
        if (who.spends()) tool.shrink(1);
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6F, 0.9F);
        return true;
    }

    @Override
    public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
        BlockEntity be = level.getBlockEntity(pos);
        return be == null ? ItemStack.EMPTY : Ferment.of(be).map(f -> f.takeReady(level, pos)).orElse(ItemStack.EMPTY);
    }

    @Override
    public Optional<Skill> skill() {
        return Optional.of(Skill.named(SKILL));
    }
}
