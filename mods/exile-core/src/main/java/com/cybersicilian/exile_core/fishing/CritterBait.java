package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.NettedCritterItem;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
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
 */
public final class CritterBait extends SimpleJsonResourceReloadListener {
    public static final CritterBait INSTANCE = new CritterBait();

    /** One critter's bait: Tide's speed and luck levels, whether it works in lava, and what a spent one leaves. */
    public record Bait(int speed, int luck, boolean lavaproof, Optional<ResourceLocation> leaves) {
        /** As Tide's catch gate takes it: {speed, luck, 1 when lavaproof}. */
        public int[] forTide() { return new int[] {speed, luck, lavaproof ? 1 : 0}; }
    }

    private volatile Map<ResourceLocation, Bait> baits = Map.of();
    private volatile Map<ResourceLocation, Bait> items = Map.of();
    private static ResourceManager seen;
    private static Map<ResourceLocation, Bait> tide = Map.of();

    private CritterBait() { super(new Gson(), "exile/bait"); }

    /** Called once from {@code Fishing.init}. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
    }

    /** The bait a stack makes: a netted critter by its kind, else the item's own entry. */
    public static Optional<Bait> of(ItemStack stack) {
        NettedCritterItem.Netted netted = stack.get(CritterNet.NETTED.get());
        if (netted == null) return Optional.ofNullable(INSTANCE.items.get(BuiltInRegistries.ITEM.getKey(stack.getItem())));
        ResourceLocation id = ResourceLocation.tryParse(netted.entity().copyTag().getString("id"));
        return id == null ? Optional.empty() : Optional.ofNullable(INSTANCE.baits.get(id));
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
        return of(spent).flatMap(Bait::leaves).flatMap(BuiltInRegistries.ITEM::getOptional)
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Bait> critters = new HashMap<>(), stacks = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                Optional<ResourceLocation> leaves = o.has("leaves")
                        ? Optional.of(ResourceLocation.parse(GsonHelper.getAsString(o, "leaves"))) : Optional.empty();
                Bait bait = new Bait(GsonHelper.getAsInt(o, "speed_bonus", 0), GsonHelper.getAsInt(o, "luck_bonus", 0),
                        GsonHelper.getAsBoolean(o, "lavaproof", false), leaves);
                if (o.has("item")) stacks.put(ResourceLocation.parse(GsonHelper.getAsString(o, "item")), bait);
                else critters.put(ResourceLocation.parse(GsonHelper.getAsString(o, "entity")), bait);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad critter bait file {}: {}", file, ex.getMessage());
            }
        });
        baits = Map.copyOf(critters);
        items = Map.copyOf(stacks);
    }
}
