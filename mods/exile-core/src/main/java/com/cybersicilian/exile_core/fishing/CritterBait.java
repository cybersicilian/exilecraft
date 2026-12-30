package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.crafting.rules.FittingEffects;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.cybersicilian.exile_core.critters.SpecimenCase;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Live bait (#2188; docs/progression/terraria/consumables-and-growing.md thin spot 1): a critter caught in a net goes
 * on the hook as it is. Each file under {@code data/<ns>/exile/bait/<critter>.json} is one critter's bait:
 * {@code {"entity" or "item", "speed_bonus", "luck_bonus", "lavaproof"?, "leaves"?}}, the same bite speed and luck
 * levels as Tide's own bait data. An {@code entity} bait is that critter in Exile Core's net (one item for every
 * critter); an {@code item} bait is a critter that is an item of its own (a moth in Bok's net, an earthworm), and
 * {@code leaves} names what a spent one gives back (the empty net). Only a lavaproof critter baits a hook in lava; any
 * other burns there and does nothing. Tide asks through its catch gates ({@code "bait"} and {@code "bait_left"}, Tide
 * FORK.md change 15); a spent netted critter leaves its own net.
 *
 * <p>A bait may also do one thing of its own (the rods-and-bait pass, docs/progression/families/fishing.md § Bait):
 * {@code "draws"} names the fish it brings, {@code {"#exile_core:fishing/sea": 2.0, "tide:pike": 3.0}}, each a factor on
 * that fish's bite weight; {@code "crates"} is the same factor for crates; {@code "keep"} is the chance from 0 to 1
 * that a fish leaves the bait on the hook. Tide asks through {@code "bait_weight"}, {@code "bait_crate_weight"} and
 * {@code "bait_kept"} (FORK.md change 22). An {@code item} file may name one of Tide's own baits to give it a draw; its
 * bite speed and luck stay Tide's.
 *
 * <p>Any insect is bait (Ian, 2026-12-18: "Bait can also be insects"): a file with {@code "taxon"} in place of
 * {@code entity} is the bait of every netted insect of that order or class by the Systema ("Lepidoptera", "Insecta"),
 * in Core's net or Bok's. An insect takes its own {@code entity} file first, then its order's, then the class's.
 */
public final class CritterBait extends SimpleJsonResourceReloadListener {
    public static final CritterBait INSTANCE = new CritterBait();

    /** One critter's bait: Tide's speed and luck levels, whether it works in lava, and what a spent one leaves. */
    public record Bait(int speed, int luck, boolean lavaproof, Optional<ResourceLocation> leaves, double keep,
                       double crates, List<Draw> draws) {
        /** A bait with speed and luck only: nothing drawn, never kept. */
        public Bait(int speed, int luck, boolean lavaproof, Optional<ResourceLocation> leaves) {
            this(speed, luck, lavaproof, leaves, 0, 1, List.of());
        }

        /** As Tide's catch gate takes it: {speed, luck, 1 when lavaproof}. */
        public int[] forTide() { return new int[] {speed, luck, lavaproof ? 1 : 0}; }

        /** The factor this bait puts on {@code fish}'s bite weight: every draw that names it, multiplied. */
        public double draw(Holder<Item> fish) {
            double w = 1;
            for (Draw d : draws) if (d.names(fish)) w *= d.weight();
            return w;
        }
    }

    /** One kind of fish a bait brings: a tag ({@code #ns:path}) or one item, and the factor on its bite weight. */
    public record Draw(Optional<TagKey<Item>> tag, Optional<ResourceLocation> item, double weight) {
        static Draw parse(String key, double weight) {
            return key.startsWith("#")
                    ? new Draw(Optional.of(TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1)))), Optional.empty(), weight)
                    : new Draw(Optional.empty(), Optional.of(ResourceLocation.parse(key)), weight);
        }

        boolean names(Holder<Item> fish) {
            if (tag.isPresent()) return fish.is(tag.get());
            return item.isPresent() && fish.is(item.get());
        }

        /** The key as the file wrote it, for the Ledger: {@code #ns:path} or an item id. */
        public String key() {
            return tag.map(t -> "#" + t.location()).orElseGet(() -> item.map(ResourceLocation::toString).orElse(""));
        }
    }

    private volatile Map<ResourceLocation, Bait> baits = Map.of();
    private volatile Map<ResourceLocation, Bait> items = Map.of();
    private volatile Map<String, Bait> taxa = Map.of();
    private static ResourceManager seen;
    private static Map<ResourceLocation, Bait> tide = Map.of();

    private CritterBait() { super(new Gson(), "exile/bait"); }

    /** Called once from {@code Fishing.init}. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
    }

    /** The bait a stack makes: a netted critter by its kind, else the item's own entry. */
    public static Optional<Bait> of(ItemStack stack) {
        Bait own = INSTANCE.items.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (own != null) return Optional.of(own);
        return SpecimenCase.held(stack).flatMap(held -> ofCritter(held.entity()));
    }

    /** The bait a netted creature makes: its own file's, else its order's, else its class's, when it is an insect. */
    public static Optional<Bait> ofCritter(ResourceLocation entity) {
        Bait own = INSTANCE.baits.get(entity);
        if (own != null || INSTANCE.taxa.isEmpty()) return Optional.ofNullable(own);
        for (String taxon : SpecimenCase.insectTaxa(entity)) {
            Bait bait = INSTANCE.taxa.get(taxon);
            if (bait != null) return Optional.of(bait);
        }
        return Optional.empty();
    }

    /** Every bait by insect order or class, for the Ledger's Fish page. */
    public static Map<String, Bait> byTaxon() { return INSTANCE.taxa; }

    /** The factor {@code bait} puts on {@code fish}'s bite weight (Tide's {@code "bait_weight"} gate); 1 for no bait. */
    public static double draw(ItemStack bait, Item fish) {
        double draw = of(bait).map(b -> b.draw(fish.builtInRegistryHolder())).orElse(1.0);
        return draw > 1 && bait.is(Tackle.CLOUD_FLY.get())
                ? FittingEffects.metal(bait, "foil").attraction(draw) : draw;
    }

    /** The factor {@code bait} puts on crates (Tide's {@code "bait_crate_weight"} gate); 1 for no bait. */
    public static double crates(ItemStack bait) {
        return of(bait).map(Bait::crates).orElse(1.0);
    }

    /** The chance a fish leaves {@code bait} on the hook (Tide's {@code "bait_kept"} gate); 0 for no bait. */
    public static double keep(ItemStack bait) {
        return of(bait).map(Bait::keep).orElse(0.0);
    }

    /** Every critter bait by entity, for the Ledger's Fish page. */
    public static Map<ResourceLocation, Bait> byCritter() { return INSTANCE.baits; }

    /** Every critter bait by item, for the Ledger's Fish page. */
    public static Map<ResourceLocation, Bait> byItem() { return INSTANCE.items; }

    /**
     * Tide's own bait files ({@code data/<ns>/bait/}, read as JSON so Core names no Tide class, as {@link FishBook}
     * reads its fish), by item. Tide's own bait never burns, so each is lavaproof here.
     */
    public static synchronized Map<ResourceLocation, Bait> tide(ResourceManager manager) {
        if (manager == seen) return tide;
        Map<ResourceLocation, Bait> out = new HashMap<>();
        manager.listResources("bait", rl -> rl.getPath().endsWith(".json")).forEach((rl, res) -> {
            try (Reader r = res.openAsReader()) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                ResourceLocation item = ResourceLocation.tryParse(GsonHelper.getAsString(o, "item"));
                if (item != null) out.putIfAbsent(item, new Bait(GsonHelper.getAsInt(o, "speed_bonus", 0),
                        GsonHelper.getAsInt(o, "luck_bonus", 0), true, Optional.empty()));
            } catch (Exception e) {
                // A file Tide itself would reject: left off the page.
            }
        });
        seen = manager;
        tide = Map.copyOf(out);
        return tide;
    }

    /** What a spent bait leaves: a netted critter's empty net, an item bait's {@code leaves}, else nothing. */
    public static ItemStack left(ItemStack spent) {
        NettedCritterItem.Netted netted = spent.get(CritterNet.NETTED.get());
        if (netted != null) return netted.net().copyWithCount(1);
        if (!INSTANCE.items.containsKey(BuiltInRegistries.ITEM.getKey(spent.getItem())) && of(spent).isPresent())
            return SpecimenCase.held(spent).map(h -> h.net().copy()).orElse(ItemStack.EMPTY);   // an insect in Bok's net
        return of(spent).flatMap(Bait::leaves).flatMap(BuiltInRegistries.ITEM::getOptional)
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Bait> critters = new HashMap<>(), stacks = new HashMap<>();
        Map<String, Bait> orders = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Optional<ResourceLocation> leaves = o.has("leaves")
                        ? Optional.of(ResourceLocation.parse(GsonHelper.getAsString(o, "leaves"))) : Optional.empty();
                List<Draw> draws = new ArrayList<>();
                if (o.has("draws")) GsonHelper.getAsJsonObject(o, "draws").entrySet()
                        .forEach(d -> draws.add(Draw.parse(d.getKey(), d.getValue().getAsDouble())));
                Bait bait = new Bait(GsonHelper.getAsInt(o, "speed_bonus", 0), GsonHelper.getAsInt(o, "luck_bonus", 0),
                        GsonHelper.getAsBoolean(o, "lavaproof", false), leaves,
                        Math.max(0, Math.min(1, GsonHelper.getAsDouble(o, "keep", 0))),
                        Math.max(0, GsonHelper.getAsDouble(o, "crates", 1)), List.copyOf(draws));
                if (o.has("taxon")) orders.put(GsonHelper.getAsString(o, "taxon"), bait);
                else if (o.has("item")) stacks.put(ResourceLocation.parse(GsonHelper.getAsString(o, "item")), bait);
                else critters.put(ResourceLocation.parse(GsonHelper.getAsString(o, "entity")), bait);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad critter bait file {}: {}", file, ex.getMessage());
            }
        });
        baits = Map.copyOf(critters);
        items = Map.copyOf(stacks);
        taxa = Map.copyOf(orders);
    }
}
