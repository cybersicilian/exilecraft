package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyRecipeCard;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.AlchemySolver;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.item.SmartInventory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A brew repeated by machine (#1082, Act 3 magic ladder): a recipe card lying in a Create basin over a heater brews
 * itself from what the basin holds: a bucket of the card's base in its tank, the card's makings, and an empty vessel
 * for each dose (glass bottles, or flask bodies for a flask). An arm or a funnel can feed it all, and the filled vessels
 * land in the basin's output, so an arm or a funnel can take them away.
 *
 * <p>Faster than by hand, never better: it brews as a novice ({@link AlchemySkill.Brewer#of} 1, none of a brewer's
 * perks), takes {@link #TICKS_PER_STEP} ticks a step, and pays no Alchemy XP and writes no Ledger nodes (Source
 * MACHINE in {@code AlchemyXp}). Steering a new brew stays by hand: the basin only repeats cards. A card whose steps
 * no longer make its effects is re-solved for the novice first, as the cauldron does for a player (#1219).
 *
 * <p>Ticked from the basin's lazy tick ({@code mixin.compat.create.BasinBrewMixin}). A brew in progress is held in
 * memory only: a chunk unloading mid-brew starts it again, and nothing is taken until it finishes.
 */
public final class BasinBrews {
    /** Ticks one card step takes in the basin. */
    public static final int TICKS_PER_STEP = 8;
    /** The shortest brew, in ticks. */
    public static final int MIN_TICKS = 60;
    /** A base fills the basin by the bucket, as the cauldron takes a whole bucket of any base but water. */
    public static final int BASE_MB = 1000;

    private static final AlchemySkill.Brewer NOVICE = AlchemySkill.Brewer.of(1);
    private static final Map<BasinBlockEntity, Running> RUNNING = new WeakHashMap<>();
    private static final Map<String, Optional<FluidStack>> BASE_FLUIDS = new ConcurrentHashMap<>();
    /** Cards solved for the novice; the basin looks every lazy tick, the solve runs once a card (and table load). */
    private static final Map<AlchemyRecipeCard, Solved> SOLVED = new ConcurrentHashMap<>();
    private static final int SOLVED_CAP = 512;

    /** A brew under way: what it will make and when it is done. */
    private record Running(AlchemyRecipeCard card, long doneAt) {}

    /** A card as the novice brews it: re-solved if need be, and the pot it leaves. */
    private record Solved(AlchemyTables.MapEntry entry, AlchemyRecipeCard card, AlchemyCauldron result) {}

    /** What a card in this basin needs, all present; or empty, with nothing to brew. */
    private record Plan(AlchemyRecipeCard card, AlchemyCauldron result, FluidStack base, AlchemyPlayers.Needs needs,
                        List<String> vessel, int doses) {}

    private BasinBrews() {}

    /** The basin's lazy tick, on the server: starts, keeps or finishes a card's brew. */
    public static void lazyTick(BasinBlockEntity basin) {
        Level level = basin.getLevel();
        if (!(level instanceof ServerLevel server)) return;
        Optional<Plan> plan = plan(basin);
        if (plan.isEmpty()) {
            RUNNING.remove(basin);
            return;
        }
        long now = server.getGameTime();
        Running run = RUNNING.get(basin);
        if (run == null || !run.card().equals(plan.get().card())) {
            int ticks = Math.max(MIN_TICKS, plan.get().card().steps().size() * TICKS_PER_STEP);
            RUNNING.put(basin, new Running(plan.get().card(), now + ticks));
            cue(server, basin.getBlockPos(), false);
            return;
        }
        if (now < run.doneAt()) return;
        RUNNING.remove(basin);
        finish(server, basin, plan.get());
    }

    /** The brew this basin can make now: a card, its base, makings, vessels, heat and room for the doses. */
    private static Optional<Plan> plan(BasinBlockEntity basin) {
        Level level = basin.getLevel();
        if (level == null) return Optional.empty();
        if (!BasinBlockEntity.getHeatLevelOf(level.getBlockState(basin.getBlockPos().below())).isAtLeast(HeatLevel.SMOULDERING)) {
            return Optional.empty();
        }
        SmartInventory in = basin.getInputInventory();
        AlchemyRecipeCard card = card(in);
        if (card == null) return Optional.empty();
        AlchemyTables.MapEntry entry = AlchemyTables.map(card.mapId());
        if (entry == null) return Optional.empty();
        Solved solved = SOLVED.get(card);
        if (solved == null || solved.entry() != entry) {   // a reload makes new entries: solve again
            solved = solve(card, entry);
            SOLVED.put(card, solved);
        }
        AlchemyRecipeCard rc = solved.card();
        AlchemyPlayers.Needs needs = AlchemyPlayers.needs(rc);
        if (needs.unknown() != null) return Optional.empty();
        AlchemyCauldron result = solved.result();
        Optional<AlchemyBrew> brew = result.result();
        if (brew.isEmpty() || brew.get().sludge()) return Optional.empty();
        Optional<FluidStack> base = baseFluid(entry);
        if (base.isEmpty()) return Optional.empty();
        IFluidHandler tank = basin.inputTank.getCapability();
        if (tank.drain(base.get().copyWithAmount(BASE_MB), IFluidHandler.FluidAction.SIMULATE).getAmount() < BASE_MB) return Optional.empty();
        List<IItemHandler> held = List.of(in);
        for (Map.Entry<List<String>, Integer> n : needs.items()) {
            if (Apothecary.count(held, n.getKey()) < n.getValue()) return Optional.empty();
        }
        List<String> vessel = List.of(BuiltInRegistries.ITEM.getKey(brew.get().kind() == BrewKind.FLASK
                ? AlchemyRegistry.FLASK_BODY.get() : Items.GLASS_BOTTLE).toString());
        int doses = AlchemyEffects.CFG.vialsPerBrew();
        if (Apothecary.count(held, vessel) < doses) return Optional.empty();
        if (freeSlots(basin.getOutputInventory()) < doses) return Optional.empty();
        return Optional.of(new Plan(rc, result, base.get(), needs, vessel, doses));
    }

    private static Solved solve(AlchemyRecipeCard card, AlchemyTables.MapEntry entry) {
        if (SOLVED.size() >= SOLVED_CAP) SOLVED.clear();
        AlchemyRecipeCard rc = AlchemySolver.resolve(card, entry.map(), AlchemyEffects.CFG, NOVICE, AlchemyTables.ingredientRules());
        return new Solved(entry, rc, rc.repeat(entry.map(), AlchemyEffects.CFG, NOVICE, AlchemyTables::ingredient));
    }

    /** Takes the makings, the vessels and the base, and puts the filled vessels in the output. */
    private static void finish(ServerLevel level, BasinBlockEntity basin, Plan plan) {
        SmartInventory in = basin.getInputInventory();
        for (Map.Entry<List<String>, Integer> n : plan.needs().items()) take(in, n.getKey(), n.getValue());
        take(in, plan.vessel(), plan.doses());
        basin.inputTank.getCapability().drain(plan.base().copyWithAmount(BASE_MB), IFluidHandler.FluidAction.EXECUTE);
        SmartInventory out = basin.getOutputInventory();
        out.allowInsertion();
        for (ItemStack s : outputs(plan, level.getRandom().nextLong())) ItemHandlerHelper.insertItemStacked(out, s, false);
        out.forbidInsertion();
        basin.notifyChangeOfContents();
        basin.setChanged();
        cue(level, basin.getBlockPos(), true);
    }

    /** The filled vessels a plan makes. */
    private static List<ItemStack> outputs(Plan plan, long seed) {
        AlchemyBrew brew = plan.result().result().orElseThrow();
        int charges = brew.kind() == BrewKind.FLASK ? Math.max(1, AlchemistCauldronBlockEntity.baseCharges(brew)) : 0;
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < plan.doses(); i++) {
            out.add(AlchemistCauldronBlockEntity.vessel(brew, plan.card().mapId(), charges, seed + i));
        }
        return out;
    }

    /** Empty output slots: each dose takes its own, since doses carry their own seed and don't stack. */
    private static int freeSlots(SmartInventory out) {
        int free = 0;
        for (int i = 0; i < out.getSlots(); i++) if (out.getStackInSlot(i).isEmpty()) free++;
        return free;
    }

    /** The first recipe card lying in the basin, read; null when none, or none readable. */
    private static AlchemyRecipeCard card(SmartInventory in) {
        for (int i = 0; i < in.getSlots(); i++) {
            AlchemyComponents.Card data = in.getStackInSlot(i).get(AlchemyRegistry.CARD.get());
            if (data == null) continue;
            try {
                return RecipeCardItem.read(data);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }

    /** Takes {@code amount} items matching {@code keys} straight from the slots (call the count first). */
    private static void take(SmartInventory in, List<String> keys, int amount) {
        int left = amount;
        for (int i = 0; i < in.getSlots() && left > 0; i++) {
            ItemStack s = in.getStackInSlot(i);
            if (s.isEmpty() || !AlchemyTables.matchesAny(s, keys)) continue;
            int n = Math.min(left, s.getCount());
            ItemStack rest = s.copy();
            rest.shrink(n);
            in.setStackInSlot(i, rest);
            left -= n;
        }
    }

    /** The fluid a base's fill items hold: the first fill item (or tag member) that is a filled container. */
    static Optional<FluidStack> baseFluid(AlchemyTables.MapEntry entry) {
        return BASE_FLUIDS.computeIfAbsent(entry.map().id(), id -> {   // tags are read once: bases come from data
            for (String key : entry.fill()) {
                for (Item item : items(key)) {
                    Optional<FluidStack> f = FluidUtil.getFluidContained(new ItemStack(item));
                    if (f.isPresent() && !f.get().isEmpty()) return Optional.of(f.get().copyWithAmount(BASE_MB));
                }
            }
            return Optional.empty();
        });
    }

    private static List<Item> items(String key) {
        try {
            if (key.startsWith("#")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1)));
                List<Item> out = new ArrayList<>();
                BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(h -> out.add(h.value()));
                return out;
            }
            return List.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse(key)));
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    /** A bubble when a brew starts, the brewing stand's chime when it is bottled. */
    private static void cue(ServerLevel level, BlockPos pos, boolean done) {
        level.playSound(null, pos, done ? SoundEvents.BREWING_STAND_BREW : SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,
                SoundSource.BLOCKS, done ? 0.8f : 0.4f, 1f);
    }
}
