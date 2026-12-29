package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.bestiary.Kinship;
import com.cybersicilian.exile.rules.bestiary.Specimen;
import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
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
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;

/**
 * The Herbarium's and the Lapidary's pages: every {@code data/<namespace>/exile/cabinet/*.json}, read through
 * {@link Specimen} (docs/bestiary.md, "The Herbarium and the Lapidary"). A page keeps only the items this game has, and
 * one with none left is not in the book.
 */
public final class SpecimenBook extends SimpleJsonResourceReloadListener {
    private static volatile Map<ResourceLocation, Specimen> specimens = Map.of();
    private static volatile Map<Block, ResourceLocation> byBlock = Map.of();
    private static volatile Map<Item, ResourceLocation> byItem = Map.of();
    private static volatile Map<String, ResourceLocation> byGem = Map.of();

    static final SpecimenBook INSTANCE = new SpecimenBook();

    private SpecimenBook() { super(new Gson(), "exile/cabinet"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Specimen> loaded = new HashMap<>();
        Map<Block, ResourceLocation> blocks = new HashMap<>();
        Map<Item, ResourceLocation> items = new HashMap<>();
        Map<String, ResourceLocation> gems = new HashMap<>();
        List<String> absent = new ArrayList<>();   // a page with nothing to study it by stays out of the book
        boolean cut = ModList.get().isLoaded(GemStacks.APOTHEOSIS);
        files.forEach((file, json) -> {
            try {
                for (Specimen s : Specimen.parse(json.toString())) {
                    List<String> here = s.items().stream().filter(i -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(i))).toList();
                    String gem = cut ? s.gem() : "";
                    if (here.isEmpty() && gem.isEmpty()) {
                        absent.add(s.id());
                        continue;
                    }
                    ResourceLocation id = ResourceLocation.parse(s.id());
                    loaded.put(id, new Specimen(s.id(), s.kind(), s.latin(), s.act(), s.lineage(), s.hardness(), here, gem));
                    // A crop stem or vine may have neither a BlockItem nor a useful pick stack.
                    for (String part : s.items()) {
                        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(part)).ifPresent(block -> blocks.put(block, id));
                    }
                    here.forEach(i -> items.put(BuiltInRegistries.ITEM.get(ResourceLocation.parse(i)), id));
                    if (!gem.isEmpty()) gems.put(gem, id);
                }
            } catch (RuntimeException e) {
                ExileCore.LOGGER.error("Specimen file {} does not parse: {}", file, e.getMessage());
            }
        });
        parts(loaded, items);
        specimens = Map.copyOf(loaded);
        byBlock = Map.copyOf(blocks);
        byItem = Map.copyOf(items);
        byGem = Map.copyOf(gems);
        ExileCore.LOGGER.info("Specimens: {} plants, {} minerals", count(Book.HERBARIUM), count(Book.LAPIDARY));
        if (!absent.isEmpty()) ExileCore.LOGGER.info("Specimens: no item in this game for {}", absent);
    }

    /** A plant's leaves, logs and blocks teach it too, without a place on its page ({@link Kinship#parts}). */
    private static void parts(Map<ResourceLocation, Specimen> loaded, Map<Item, ResourceLocation> items) {
        Map<String, ResourceLocation> listed = new HashMap<>();
        items.forEach((item, id) -> {
            if (loaded.get(id).book() == Book.HERBARIUM) listed.put(BuiltInRegistries.ITEM.getKey(item).toString(), id);
        });
        List<String> every = BuiltInRegistries.ITEM.keySet().stream().map(ResourceLocation::toString).toList();
        Kinship.parts(listed, every).forEach((item, id) -> items.putIfAbsent(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)), id));
    }

    /**
     * Every look the decorating benches recut a listed block or a part of one into teaches that page too, again without a
     * place on it ({@link Kinship#looks}). Called once the tags are bound, which is after {@link #apply}.
     */
    static void onTags() {
        Map<String, ResourceLocation> known = new HashMap<>();
        byItem.forEach((item, id) -> known.put(BuiltInRegistries.ITEM.getKey(item).toString(), id));
        List<List<String>> sets = BuiltInRegistries.ITEM.getTags().filter(tag -> isLooks(tag.getFirst().location()))
                .map(tag -> tag.getSecond().stream().map(item -> BuiltInRegistries.ITEM.getKey(item.value()).toString()).toList()).toList();
        Map<String, ResourceLocation> looks = Kinship.looks(known, sets);
        Map<Item, ResourceLocation> items = new HashMap<>(byItem);
        looks.forEach((item, id) -> items.put(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)), id));
        byItem = Map.copyOf(items);
        ExileCore.LOGGER.info("Specimens: {} other looks of {} sets", looks.size(), sets.size());
    }

    /** A tag of one block's looks: Chipped's own and the pack's ({@code chipped:vine}), or a mod's ({@code <mod>:chipped/chalk}). */
    private static boolean isLooks(ResourceLocation tag) { return tag.getNamespace().equals("chipped") || tag.getPath().startsWith("chipped/"); }

    static Optional<Specimen> get(ResourceLocation id) { return Optional.ofNullable(specimens.get(id)); }

    static Optional<Specimen> of(Block block) {
        return Optional.ofNullable(byBlock.get(block)).flatMap(SpecimenBook::get);
    }

    /** What a stack is a specimen of: its item, or the gem it is cut as. */
    static Optional<Specimen> of(ItemStack stack) {
        ResourceLocation id = byItem.get(stack.getItem());
        return Optional.ofNullable(id != null ? id : GemStacks.gem(stack).map(byGem::get).orElse(null)).flatMap(SpecimenBook::get);
    }

    static List<Specimen> all() { return new ArrayList<>(specimens.values()); }

    static int count(Book book) { return (int) specimens.values().stream().filter(s -> s.book() == book).count(); }
}
