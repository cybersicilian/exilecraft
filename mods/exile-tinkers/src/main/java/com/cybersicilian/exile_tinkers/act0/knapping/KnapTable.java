package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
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
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipeCache;

/**
 * Knapping's data, under {@code data/<ns>/exile/knapping/}:
 * <ul>
 *   <li>{@code <name>.json}: a head pattern. {@code pattern} is up to 8 rows of {@code #} (kept) and {@code .}
 *       (struck off), or, for a part whittled or carved, 16 rows of 16: the part's own item sprite, pixel for pixel
 *       ({@code tools/gen_carving.py}); {@code result} is the Tinkers part it makes, of the knapped stone's material; {@code order}
 *       sorts the wheel; {@code materials} (optional) limits it to those Tinkers materials (arrowheads: flint);
 *       {@code media} (optional, default {@code ["stone"]}) are the {@link Medium}s it can be cut from.</li>
 *   <li>{@code stones/<family>.json}: one row per stone family. {@code items} and/or {@code tag} say which items;
 *       {@code knappable} false for a soft stone, which crumbles when laid down; a hard one names the Tinkers
 *       {@code material} its heads are made of ({@value #FROM_ITEM}: each item's own, read from Tinkers' material
 *       recipes, so one row covers every wood, hide or fibre; #2574) and the {@code display} block its chips are drawn
 *       with;
 *       {@code hammer_uses} (optional, default {@value #DEFAULT_HAMMER_USES}) is how many strikes one lasts as a
 *       hammerstone ({@link HammerWear}); {@code medium} (optional, default {@code stone}) is {@code wood} for stock
 *       that is whittled, {@code bone} for stock that is carved or {@code cut} for soft stock, with a knife
 *       ({@link Medium}). Stock that is a block (planks, logs, wool, packed ice) is laid only with the medium's tool in
 *       the other hand, so sneak-placing it still builds ({@code KnapEvents}).</li>
 * </ul>
 * Rows from every namespace merge; a later pack's file of the same id replaces an earlier one.
 */
public final class KnapTable extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final String STONES = "stones/";

    /** A head pattern. */
    public record Pattern(ResourceLocation id, long mask, PixelMask pixels, Item result, int order,
                          List<String> materials, List<Medium> media, int plainCount) {
        /** Whether this is cut at the pixel with a knife ({@link #pixels}) rather than knapped ({@link #mask}). */
        public boolean carved() {
            return media.stream().anyMatch(Medium::carved);
        }

        /** Whether this pattern can be cut from the row's stock (its medium, its material, the part's stat types). */
        public boolean accepts(Stone stone) {
            return accepts(stone.material(), stone.medium());
        }

        /** Whether this pattern can be cut from stock of this material and medium. */
        public boolean accepts(String material, Medium medium) {
            return media.contains(medium) && accepts(material);
        }

        /** Whether this pattern can be made of the material (its own filter, and the part's stat types). */
        public boolean accepts(String material) {
            if (!materials.isEmpty() && materials.stream().noneMatch(m -> sameMaterial(m, material))) {
                return false;
            }
            return plainCount > 0 || TinkersParts.canMake(result, material);
        }

        /** Plain batches have no tool material or individual grade. The preview and finished cut agree. */
        public ItemStack make(String material) {
            return plainCount > 0 ? new ItemStack(result, plainCount) : TinkersParts.part(result, material);
        }
    }

    /** Strikes a hammerstone takes when its row does not say ({@code #c:cobblestones} and other stand-ins). */
    public static final int DEFAULT_HAMMER_USES = 48;

    /** A row's {@code material} that means "each item's own Tinkers material" ({@link #materialOf}). */
    public static final String FROM_ITEM = "*";

    /** A stone family row; {@code hammerUses} is how many strikes one of it lasts as a hammerstone. */
    public record Stone(ResourceLocation id, List<Item> items, @Nullable TagKey<Item> tag, boolean knappable,
                        String material, Block display, int hammerUses, Medium medium) {
        boolean matches(ItemStack stack) {
            return items.contains(stack.getItem()) || (tag != null && stack.is(tag));
        }

        /** Whether its items each bring their own Tinkers material ({@value KnapTable#FROM_ITEM}). */
        public boolean fromItem() {
            return FROM_ITEM.equals(material);
        }
    }

    /**
     * The Tinkers material a piece of this row's stock is made of: the row's own, or, for a {@value #FROM_ITEM} row,
     * the item's from Tinkers' material recipes ({@code tconstruct:wood#crimson} for crimson planks). Empty when the
     * item has none.
     */
    public static String materialOf(Stone row, ItemStack stack) {
        if (!row.fromItem()) {
            return row.material();
        }
        MaterialVariantId id = MaterialRecipeCache.getMaterial(stack);
        return id == null || IMaterial.UNKNOWN_ID.equals(id.getId()) ? "" : id.toString();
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
        List<Medium> media = new ArrayList<>();
        if (json.has("media")) {
            for (JsonElement m : json.getAsJsonArray("media")) {
                media.add(Medium.byId(m.getAsString())
                        .orElseThrow(() -> new IllegalArgumentException("no medium " + m.getAsString())));
            }
        } else {
            media.add(Medium.STONE);
        }
        boolean carved = media.stream().anyMatch(Medium::carved);
        if (carved && media.stream().anyMatch(m -> !m.carved())) {
            throw new IllegalArgumentException("a pattern is knapped from stone or cut with a knife, not both");
        }
        long mask = carved ? 0L : KnapGrid.parse(rows);
        PixelMask pixels = carved ? PixelMask.parse(rows) : PixelMask.EMPTY;
        if (carved && pixels.isEmpty()) {
            throw new IllegalArgumentException("the pattern keeps no pixels");
        }
        int plainCount = 0;
        if (json.has("plain_count")) {
            plainCount = json.get("plain_count").getAsInt();
            if (!carved || plainCount < 1 || plainCount > result.getDefaultInstance().getMaxStackSize()) {
                throw new IllegalArgumentException("plain_count must fit one stack and requires a carving pattern");
            }
        }
        return new Pattern(id, mask, pixels, result, order, List.copyOf(materials), List.copyOf(media), plainCount);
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
        Medium medium = json.has("medium") ? Medium.byId(json.get("medium").getAsString())
                .orElseThrow(() -> new IllegalArgumentException("no medium " + json.get("medium").getAsString()))
                : Medium.STONE;
        return new Stone(id, List.copyOf(items), tag, knappable, material, display, hammerUses, medium);
    }

    /** The row with this id, if loaded. */
    public static Optional<Stone> stone(ResourceLocation id) {
        for (Stone stone : stones) {
            if (stone.id().equals(id)) {
                return Optional.of(stone);
            }
        }
        return Optional.empty();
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

    /** The patterns a row's stock can be cut into, in wheel order. */
    public static List<Pattern> patternsFor(Stone stone) {
        return patternsFor(stone.material(), stone.medium());
    }

    /** The patterns stock of this material and medium can be cut into, in wheel order. */
    public static List<Pattern> patternsFor(String material, Medium medium) {
        List<Pattern> out = new ArrayList<>();
        for (Pattern p : patterns) {
            if (p.accepts(material, medium)) {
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
