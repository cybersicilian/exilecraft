package com.cybersicilian.exile_core.fire;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * The fuel table, {@code data/<ns>/exile/fuel/*.json} (files merge in id order, later values win): how an item's
 * burn time becomes energy, items named outright, and the kiln's and campfire's numbers. The rules and their defaults
 * are {@link FireRules}; this only reads the data and asks the item for its burn time
 * ({@code stack.getBurnTime(RecipeType.SMELTING)}, NeoForge's furnace fuel data map), so any mod's fuel counts.
 * {@code "fluids"} (#2502) gives liquid and gas fuels their megajoules per bucket, by fluid id or {@code #tag} (the first
 * match wins, a later file's first): engines burn them at their power over that energy
 * ({@link com.cybersicilian.exile.rules.units.FluidFuel}; Diesel Generators' engines, {@code
 * mixin/compat/dieselgenerators/EngineBurnRateMixin}).
 */
public final class FuelTable extends SimpleJsonResourceReloadListener {
    public static final FuelTable LISTENER = new FuelTable();

    private record Named(String match, int energy) {}

    private record NamedFluid(String match, double megajoules) {}

    private static volatile double perBurnTick = FireRules.ENERGY_PER_BURN_TICK;
    private static volatile List<Named> overrides = List.of();
    private static volatile List<NamedFluid> fluids = List.of();
    private static volatile int kilnDefault = FireRules.KILN_DEFAULT_ENERGY;
    private static volatile int kilnMinKindling = FireRules.KILN_MIN_KINDLING;
    private static volatile int campfireLight = FireRules.CAMPFIRE_LIGHT_ENERGY;
    private static volatile int campfireTicksPerUnit = FireRules.CAMPFIRE_TICKS_PER_UNIT;
    private static volatile int campfireMax = FireRules.CAMPFIRE_MAX_ENERGY;

    private FuelTable() {
        super(new Gson(), "exile/fuel");
    }

    /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        double per = FireRules.ENERGY_PER_BURN_TICK;
        List<Named> named = new ArrayList<>();
        List<NamedFluid> liquids = new ArrayList<>();
        int kDefault = FireRules.KILN_DEFAULT_ENERGY, kKindling = FireRules.KILN_MIN_KINDLING;
        int cLight = FireRules.CAMPFIRE_LIGHT_ENERGY, cTicks = FireRules.CAMPFIRE_TICKS_PER_UNIT, cMax = FireRules.CAMPFIRE_MAX_ENERGY;
        for (Map.Entry<ResourceLocation, JsonElement> file : new TreeMap<>(files).entrySet()) {
            try {
                JsonObject o = file.getValue().getAsJsonObject();
                per = GsonHelper.getAsDouble(o, "energy_per_burn_tick", per);
                if (o.has("items")) {
                    List<Named> mine = new ArrayList<>();
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "items").entrySet()) {
                        mine.add(new Named(e.getKey(), Math.max(0, e.getValue().getAsInt())));
                    }
                    mine.addAll(named); // a later file's names come first
                    named = mine;
                }
                if (o.has("fluids")) {
                    List<NamedFluid> mine = new ArrayList<>();
                    for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "fluids").entrySet()) {
                        mine.add(new NamedFluid(e.getKey(), Math.max(0, e.getValue().getAsDouble())));
                    }
                    mine.addAll(liquids); // a later file's names come first
                    liquids = mine;
                }
                if (o.has("kiln")) {
                    JsonObject k = GsonHelper.getAsJsonObject(o, "kiln");
                    kDefault = Math.max(1, GsonHelper.getAsInt(k, "default_energy", kDefault));
                    kKindling = Math.max(1, GsonHelper.getAsInt(k, "min_kindling", kKindling));
                }
                if (o.has("campfire")) {
                    JsonObject c = GsonHelper.getAsJsonObject(o, "campfire");
                    cLight = Math.max(1, GsonHelper.getAsInt(c, "light_energy", cLight));
                    cTicks = Math.max(1, GsonHelper.getAsInt(c, "ticks_per_unit", cTicks));
                    cMax = Math.max(1, GsonHelper.getAsInt(c, "max_energy", cMax));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Bad fuel table {}: {}", file.getKey(), ex.getMessage());
            }
        }
        perBurnTick = per;
        overrides = List.copyOf(named);
        fluids = List.copyOf(liquids);
        kilnDefault = kDefault;
        kilnMinKindling = kKindling;
        campfireLight = cLight;
        campfireTicksPerUnit = cTicks;
        campfireMax = cMax;
    }

    /**
     * Furnaces burn what the table names for as long as a fire would (#35: one fuel table): a named item's burn time
     * becomes its energy over the factor. Unnamed items keep their own burn time, which the table reads.
     */
    public static void furnaceBurnTime(FurnaceFuelBurnTimeEvent e) {
        ItemStack stack = e.getItemStack();
        if (stack.isEmpty() || perBurnTick <= 0) return;
        for (Named o : overrides) {
            if (matches(stack, o.match())) {
                e.setBurnTime((int) Math.round(o.energy() / perBurnTick));
                return;
            }
        }
    }

    /** A fire's energy in joules (one unit is one burn tick at the default factor, 2.5 kJ: coal is 4 MJ). */
    public static double joules(ItemStack stack) {
        return energy(stack) / perBurnTick * EnergyUnits.JOULES_PER_BURN_TICK;
    }

    /** The energy one of this item gives a fire: a named value, else its burn time times the factor. */
    public static int energy(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        for (Named o : overrides) if (matches(stack, o.match())) return o.energy();
        return FireRules.energy(stack.getBurnTime(RecipeType.SMELTING), perBurnTick);
    }

    /**
     * Whether a fire takes this item, from what both sides know (burn times are a synced data map, tags are synced):
     * the client uses it to agree with the server that the use goes into the fire.
     */
    public static boolean burnable(ItemStack stack) {
        return !stack.isEmpty() && (stack.getBurnTime(RecipeType.SMELTING) > 0 || stack.is(PotteryRegistry.KINDLING));
    }

    public static boolean kindling(ItemStack stack) { return stack.is(PotteryRegistry.KINDLING); }

    /** The energy of the first of {@code samples} (a step's fuel ghost, #2818); 0 when there is none. */
    public static int energyOfFirst(ItemStack... samples) {
        return samples.length == 0 ? 0 : energy(samples[0]);
    }

    /** Uses up one of the held fuel, handing back what it leaves (a lava bucket's bucket), unless in creative. */
    public static void consume(Player player, ItemStack held) {
        if (player.getAbilities().instabuild) return;
        ItemStack left = held.hasCraftingRemainingItem() ? held.getCraftingRemainingItem().copy() : ItemStack.EMPTY;
        held.shrink(1);
        if (!left.isEmpty() && !player.getInventory().add(left)) player.drop(left, false);
    }

    /** As {@link #consume(Player, ItemStack)}, for anyone working a station; the bucket goes back to the worker. */
    public static void consume(com.cybersicilian.exile_core.work.Worker who, ItemStack held) {
        if (!who.spends()) return;
        ItemStack left = held.hasCraftingRemainingItem() ? held.getCraftingRemainingItem().copy() : ItemStack.EMPTY;
        held.shrink(1);
        who.receive(left);
    }

    /** A liquid or gas fuel's energy, megajoules per bucket; empty when the table names no such fuel. */
    public static OptionalDouble megajoulesPerBucket(FluidStack stack) {
        return stack.isEmpty() ? OptionalDouble.empty() : megajoulesPerBucket(stack.getFluid());
    }

    /** As {@link #megajoulesPerBucket(FluidStack)} for a fluid. */
    @SuppressWarnings("deprecation")   // Fluid.is(TagKey) reads the built-in holder's tags, as FluidStack.is does
    public static OptionalDouble megajoulesPerBucket(Fluid fluid) {
        for (NamedFluid f : fluids) {
            if (f.match().startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(f.match().substring(1));
                if (tag != null && fluid.is(TagKey.create(Registries.FLUID, tag))) return OptionalDouble.of(f.megajoules());
            } else if (BuiltInRegistries.FLUID.getKey(fluid).toString().equals(f.match())) {
                return OptionalDouble.of(f.megajoules());
            }
        }
        return OptionalDouble.empty();
    }

    public static int kilnDefaultEnergy() { return kilnDefault; }
    public static int kilnMinKindling() { return kilnMinKindling; }
    public static int campfireLightEnergy() { return campfireLight; }
    public static int campfireTicksPerUnit() { return campfireTicksPerUnit; }
    public static int campfireMaxEnergy() { return campfireMax; }

    private static boolean matches(ItemStack stack, String match) {
        if (match.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(match.substring(1));
            return tag != null && stack.is(TagKey.create(Registries.ITEM, tag));
        }
        ResourceLocation id = ResourceLocation.tryParse(match);
        Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item != null && stack.is(item);
    }
}
