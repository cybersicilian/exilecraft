package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The lapidary wheel's data, under {@code data/<ns>/exile/lapidary/} (#683; written from docs/progression/gems.json by
 * tools/progression/gen_lapidary.py):
 * <ul>
 *   <li>{@code styles.json}: {@code styles}, gem id to how the mineral is cut ({@code facet}, {@code cabochon},
 *       {@code whole}; {@link LapGrid.Style}). A gem with no row is faceted.</li>
 *   <li>{@code parcels.json}: {@code parcels}, each an {@code item} (a mineral's bulk item, specimen or block), the
 *       {@code count} that makes a parcel, the {@code gem} it cuts and the {@code purity} it cuts at (the mineral's
 *       lowest).</li>
 *   <li>{@code upgrades.json}: {@code upgrades}, purity to what raising a cut gem from it costs beside a second gem of
 *       the same kind and purity: {@code dust} (gem dust) and {@code material} with its {@code count} (the rarity
 *       material). These are the Gem Cutting Table's own costs, written out.</li>
 * </ul>
 */
public final class LapTable extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();

    /** A mineral's bulk item, specimen or block: {@code count} of it cut one {@code gem} at {@code purity}. */
    public record Parcel(Item item, int count, String gem, LapGrid.Purity purity) {
    }

    /** What raising a cut gem a purity costs, beside the second gem. */
    public record Upgrade(int dust, Item material, int count) {
    }

    private static volatile Map<String, LapGrid.Style> styles = Map.of();
    private static volatile List<Parcel> parcels = List.of();
    private static volatile Map<LapGrid.Purity, Upgrade> upgrades = Map.of();

    public LapTable() {
        super(GSON, "exile/lapidary");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, LapGrid.Style> styleRows = new HashMap<>();
        List<Parcel> parcelRows = new ArrayList<>();
        Map<LapGrid.Purity, Upgrade> upgradeRows = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                JsonObject json = file.getValue().getAsJsonObject();
                if (json.has("styles")) {
                    json.getAsJsonObject("styles").entrySet().forEach(e -> LapGrid.Style.byId(e.getValue().getAsString())
                            .ifPresent(s -> styleRows.put(e.getKey(), s)));
                }
                if (json.has("parcels")) {
                    for (JsonElement e : json.getAsJsonArray("parcels")) {
                        JsonObject row = e.getAsJsonObject();
                        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(row.get("item").getAsString()));
                        Optional<LapGrid.Purity> purity = LapGrid.Purity.byId(row.get("purity").getAsString());
                        if (item.isPresent() && purity.isPresent()) {   // a mineral whose mod is absent has no parcel
                            parcelRows.add(new Parcel(item.get(), Math.max(1, row.get("count").getAsInt()),
                                    row.get("gem").getAsString(), purity.get()));
                        }
                    }
                }
                if (json.has("upgrades")) {
                    for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("upgrades").entrySet()) {
                        JsonObject row = e.getValue().getAsJsonObject();
                        Optional<LapGrid.Purity> from = LapGrid.Purity.byId(e.getKey());
                        Optional<Item> material = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(row.get("material").getAsString()));
                        if (from.isPresent() && material.isPresent()) {
                            upgradeRows.put(from.get(), new Upgrade(Math.max(0, row.get("dust").getAsInt()), material.get(),
                                    Math.max(0, row.get("count").getAsInt())));
                        }
                    }
                }
            } catch (RuntimeException e) {
                ExileTinkers.LOGGER.error("Lapidary: skipping {}: {}", file.getKey(), e.getMessage());
            }
        }
        styles = Map.copyOf(styleRows);
        parcels = List.copyOf(parcelRows);
        upgrades = Map.copyOf(upgradeRows);
        ExileTinkers.LOGGER.info("Lapidary: {} cut styles, {} parcels, {} upgrade costs", styles.size(), parcels.size(), upgrades.size());
    }

    /** How a gem's mineral is cut; faceted with no row. */
    public static LapGrid.Style style(String gem) {
        return styles.getOrDefault(gem, LapGrid.Style.FACET);
    }

    /** The parcel {@code stack} is the stuff of, if it is a mineral's bulk item, specimen or block. */
    public static Optional<Parcel> parcel(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : parcels.stream().filter(p -> stack.is(p.item())).findFirst();
    }

    /** What raising a cut gem from {@code purity} costs; empty when it can't be raised (perfect, or no row). */
    public static Optional<Upgrade> upgrade(LapGrid.Purity purity) {
        return purity == LapGrid.Purity.PERFECT ? Optional.empty() : Optional.ofNullable(upgrades.get(purity));
    }
}
