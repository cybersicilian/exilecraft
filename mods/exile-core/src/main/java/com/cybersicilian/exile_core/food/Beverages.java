package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Beverages are fluids (docs/guns-and-brewing.md): every drink is a fluid first and an item only when served. The
 * table {@code data/<ns>/exile/beverages/*.json} pairs each drink item with its fluid, its serving and its container:
 * <pre>{ "farmersdelight:melon_juice": { "fluid": "exile_core:melon_juice", "mb": 250,
 *   "container": "minecraft:glass_bottle", "drain": true } }</pre>
 * {@code drain: false} marks a serving that cannot go back into fluid (a poured cheese wheel). From the table,
 * {@code tools/beverages/gen_beverages.py} writes the spout (filling), drain (emptying) and keg pouring recipes; a row
 * whose mod is absent simply never resolves. Exile Core registers only the drink fluids no mod has ({@link #FLUIDS}).
 */
public final class Beverages extends SimpleJsonResourceReloadListener {
    public static final Beverages INSTANCE = new Beverages();

    /** One table row, as ids. */
    public record Row(ResourceLocation drink, ResourceLocation fluid, int mb, ResourceLocation container, boolean drain) {
        /** The row's registry entries, or empty while any of them is missing (its mod is not loaded). */
        public Optional<Resolved> resolve() {
            if (!BuiltInRegistries.ITEM.containsKey(drink) || !BuiltInRegistries.ITEM.containsKey(container)
                    || !BuiltInRegistries.FLUID.containsKey(fluid)) return Optional.empty();
            return Optional.of(new Resolved(BuiltInRegistries.ITEM.get(drink), BuiltInRegistries.FLUID.get(fluid),
                    mb, BuiltInRegistries.ITEM.get(container), drain));
        }
    }

    public record Resolved(Item drink, Fluid fluid, int mb, Item container, boolean drain) {}

    private final List<Row> rows = new ArrayList<>();
    private int errors;

    private Beverages() { super(new Gson(), "exile/beverages"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        rows.clear();
        errors = 0;
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    rows.add(new Row(ResourceLocation.parse(e.getKey()),
                            ResourceLocation.parse(GsonHelper.getAsString(o, "fluid")), GsonHelper.getAsInt(o, "mb"),
                            ResourceLocation.parse(GsonHelper.getAsString(o, "container")),
                            GsonHelper.getAsBoolean(o, "drain", true)));
                } catch (RuntimeException ex) {
                    errors++;
                    ExileCore.LOGGER.error("Bad beverage {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} beverages", rows.size());
    }

    public List<Row> rows() { return List.copyOf(rows); }

    /** Rows that failed to parse at the last reload. */
    public int errors() { return errors; }

    // ---- The drink fluids Exile Core adds: melon juice, herb tea (hot cocoa is Confectionery's hot chocolate), Let's Do
    //      Brewery's beers and whiskeys, Cultural Delights' drinks. ----

    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ExileCore.MODID);
    static final DeferredRegister<Fluid> FLUIDS_REG = DeferredRegister.create(BuiltInRegistries.FLUID, ExileCore.MODID);

    /** A drink fluid: its type, source and flowing forms, and the tint its water textures take (ARGB). */
    public record DrinkFluid(String name, int tint, DeferredHolder<FluidType, FluidType> type,
                             DeferredHolder<Fluid, BaseFlowingFluid.Source> source,
                             DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing) {}

    /** Let's Do Brewery's beers and whiskeys ferment in the keg (Ian, 2026-11-29), so each needs a fluid; the keg's
     *  result ids are these names (tools/progression/generators/letsdo). */
    private static final int BEER = 0xE0D9A441, WHISKEY = 0xE0A0521D;

    public static final List<DrinkFluid> FLUIDS = List.of(drinkFluid("melon_juice", 0xE0E5483A), drinkFluid("herb_tea", 0xE09A7B3C),
            drinkFluid("beer_barley", BEER), drinkFluid("beer_haley", 0xE0B07AC0), drinkFluid("beer_hops", BEER),
            drinkFluid("beer_nettle", 0xE07A9A3C), drinkFluid("beer_oat", BEER), drinkFluid("beer_wheat", 0xE0E8C66A),
            drinkFluid("dark_brew", 0xE03B2412), drinkFluid("whiskey_ak", WHISKEY), drinkFluid("whiskey_cristelwalker", WHISKEY),
            drinkFluid("whiskey_carrasconlabel", WHISKEY), drinkFluid("whiskey_highland_hearth", WHISKEY),
            drinkFluid("whiskey_jamesons_malt", WHISKEY), drinkFluid("whiskey_jojannik", WHISKEY),
            drinkFluid("whiskey_lilitusinglemalt", WHISKEY), drinkFluid("whiskey_maggoallan", WHISKEY),
            drinkFluid("whiskey_smokey_reverie", WHISKEY),
            // Cultural Delights' own drinks ferment, chill and distil in the keg (#659); its beer, vodka, mead, rum,
            // wine and cider are merged into other mods' fluids (docs/progression/ledger/food.csv).
            drinkFluid("cola", 0xE03A1F10), drinkFluid("ginger_beer", 0xE0D8B860), drinkFluid("lemonade", 0xE0F2E88A),
            drinkFluid("tequila", 0xE0E8DDB0), drinkFluid("gin", 0xE0DDE8EE), drinkFluid("brandy", 0xE0A0441C),
            drinkFluid("whiskey", WHISKEY), drinkFluid("lemon_liqueur", 0xE0E8E040), drinkFluid("butterbeer", 0xE0C88A3A),
            drinkFluid("mojito", 0xE0B8E0A0), drinkFluid("margarita", 0xE0D8EAA0));

    private static DrinkFluid drinkFluid(String name, int tint) {
        DeferredHolder<FluidType, FluidType> type = TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid_type." + ExileCore.MODID + "." + name).canExtinguish(true).supportsBoating(true)));
        DeferredHolder<Fluid, BaseFlowingFluid.Source> source = DeferredHolder.create(Registries.FLUID, id(name));
        DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing = DeferredHolder.create(Registries.FLUID, id("flowing_" + name));
        BaseFlowingFluid.Properties props = new BaseFlowingFluid.Properties(type, source, flowing);   // read lazily
        FLUIDS_REG.register(name, () -> new BaseFlowingFluid.Source(props));
        FLUIDS_REG.register("flowing_" + name, () -> new BaseFlowingFluid.Flowing(props));
        return new DrinkFluid(name, tint, type, source, flowing);
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    static void init(IEventBus modBus) {
        TYPES.register(modBus);
        FLUIDS_REG.register(modBus);
    }
}
