package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * Knapping's data, under {@code data/<ns>/exile/knapping/}:
 * <ul>
 *   <li>{@code <name>.json}: a head pattern. {@code pattern} is up to 8 rows of {@code #} (kept) and {@code .}
 *       (struck off); {@code result} is the Tinkers part it makes, of the knapped stone's material; {@code order}
 *       sorts the wheel; {@code materials} (optional) limits it to those Tinkers materials (arrowheads: flint).</li>
 *   <li>{@code stones/<family>.json}: one row per stone family. {@code items} and/or {@code tag} say which items;
 *       {@code knappable} false for a soft stone, which crumbles when laid down; a hard one names the Tinkers
 *       {@code material} its heads are made of and the {@code display} block its chips are drawn with;
 *       {@code hammer_uses} (optional, default {@value #DEFAULT_HAMMER_USES}) is how many strikes one lasts as a
 *       hammerstone ({@link HammerWear}).</li>
 * </ul>
 * Rows from every namespace merge; a later pack's file of the same id replaces an earlier one.
 */
public final class KnapTable extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final String STONES = "stones/";

    /** A head pattern. */
    public record Pattern(ResourceLocation id, long mask, Item result, int order, List<String> materials) {
        /** Whether this pattern can be knapped from the material (its own filter, and the part's stat types). */
        public boolean accepts(String material) {
            if (!materials.isEmpty() && materials.stream().noneMatch(m -> sameMaterial(m, material))) {
                return false;
            }
            return TinkersParts.canMake(result, material);
        }
    }

    /** Strikes a hammerstone takes when its row does not say ({@code #c:cobblestones} and other stand-ins). */
    public static final int DEFAULT_HAMMER_USES = 48;

    /** A stone family row; {@code hammerUses} is how many strikes one of it lasts as a hammerstone. */
    public record Stone(ResourceLocation id, List<Item> items, @Nullable TagKey<Item> tag, boolean knappable,
                        String material, Block display, int hammerUses) {
        boolean matches(ItemStack stack) {
            return items.contains(stack.getItem()) || (tag != null && stack.is(tag));
        }
    }

    private static volatile List<Pattern> patterns = List.of();
    private static volatile List<Stone> stones = List.of();

    public KnapTable() {
        super(GSON, "exile/knapping");
    }

    /** Loads the files directly (a remote client's copy, shared through Exile Core's {@code ViewerTables}). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    /** Every head pattern in wheel order, and every stone family (for the recipe viewer). */
    public static List<Pattern> patterns() { return patterns; }
    public static List<Stone> stones() { return stones; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        List<Pattern> patternRows = new ArrayList<>();
        List<Stone> stoneRows = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            ResourceLocation id = file.getKey();
            try {
                JsonObject json = file.getValue().getAsJsonObject();
                if (id.getPath().startsWith(STONES)) {
                    stoneRows.add(stone(id, json));
                } else {
                    patternRows.add(pattern(id, json));
                }
            } catch (RuntimeException e) {
                ExileTinkers.LOGGER.error("Knapping: skipping {}: {}", id, e.getMessage());
            }
        }
        patternRows.sort(Comparator.comparingInt(Pattern::order).thenComparing(p -> p.id().toString()));
        stoneRows.sort(Comparator.comparing(s -> s.id().toString()));
        patterns = List.copyOf(patternRows);
        stones = List.copyOf(stoneRows);
        ExileTinkers.LOGGER.info("Knapping: {} head patterns, {} stone families", patterns.size(), stones.size());
    }

    private static Pattern pattern(ResourceLocation id, JsonObject json) {
        List<String> rows = new ArrayList<>();
        for (JsonElement row : json.getAsJsonArray("pattern")) {
            rows.add(row.getAsString());
        }
        long mask = KnapGrid.parse(rows);
        ResourceLocation resultId = ResourceLocation.parse(json.get("result").getAsString());
        Item result = BuiltInRegistries.ITEM.getOptional(resultId)
                .orElseThrow(() -> new IllegalArgumentException("no item " + resultId));
        int order = json.has("order") ? json.get("order").getAsInt() : 100;
        List<String> materials = new ArrayList<>();
        if (json.has("materials")) {
            for (JsonElement m : json.getAsJsonArray("materials")) {
                materials.add(m.getAsString());
            }
        }
        return new Pattern(id, mask, result, order, List.copyOf(materials));
    }

    private static Stone stone(ResourceLocation id, JsonObject json) {
        List<Item> items = new ArrayList<>();
        if (json.has("items")) {
            JsonArray array = json.getAsJsonArray("items");
            for (JsonElement e : array) {
                // A missing item is skipped, not an error: rows may name items of mods that are not loaded.
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(e.getAsString())).ifPresent(items::add);
            }
        }
        TagKey<Item> tag = json.has("tag")
                ? TagKey.create(Registries.ITEM, ResourceLocation.parse(json.get("tag").getAsString())) : null;
        boolean knappable = !json.has("knappable") || json.get("knappable").getAsBoolean();
        String material = json.has("material") ? json.get("material").getAsString() : "";
        if (knappable && material.isEmpty()) {
            throw new IllegalArgumentException("a knappable stone needs a material");
        }
        Block display = json.has("display")
                ? BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(json.get("display").getAsString()))
                .orElse(Blocks.STONE)
                : Blocks.STONE;
        int hammerUses = json.has("hammer_uses") ? Math.max(1, json.get("hammer_uses").getAsInt()) : DEFAULT_HAMMER_USES;
        return new Stone(id, List.copyOf(items), tag, knappable, material, display, hammerUses);
    }

    /** The stone family a held item belongs to, if any row names it. */
    public static Optional<Stone> stoneFor(ItemStack stack) {
        for (Stone stone : stones) {
            if (stone.matches(stack)) {
                return Optional.of(stone);
            }
        }
        return Optional.empty();
    }

    /** How many strikes this item lasts as a hammerstone: its stone row's, or the default. */
    public static int hammerUses(ItemStack stack) {
        return stoneFor(stack).map(Stone::hammerUses).orElse(DEFAULT_HAMMER_USES);
    }

    /** The head patterns a material can be knapped into, in wheel order. */
    public static List<Pattern> patternsFor(String material) {
        List<Pattern> out = new ArrayList<>();
        for (Pattern p : patterns) {
            if (p.accepts(material)) {
                out.add(p);
            }
        }
        return out;
    }

    @Nullable
    public static Pattern pattern(ResourceLocation id) {
        for (Pattern p : patterns) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return null;
    }

    /** {@code tconstruct:flint} matches {@code tconstruct:flint#basalt}: a filter names the material, not the variant. */
    static boolean sameMaterial(String filter, String material) {
        int hash = material.indexOf('#');
        String base = hash < 0 ? material : material.substring(0, hash);
        return filter.equals(material) || filter.equals(base);
    }
}
