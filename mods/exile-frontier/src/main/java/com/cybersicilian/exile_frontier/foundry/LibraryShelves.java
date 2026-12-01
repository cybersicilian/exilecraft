package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * The books on the Wake Hall library's shelves ({@link WakeLibrary}), from {@code data/<ns>/exile/library/*.json}:
 * <pre>{ "order": 0, "books": [ { "id": "minecraft:written_book", "count": 1, "components": { ... } } ] }</pre>
 * Files are shelved by {@code order}, then by id, each file's books in its own order. The stacks stay JSON until
 * the library is built and then decode against the live registries, so a guide whose mod is absent is left off.
 * Exile Core's book generators write the files ({@code tools/guides}).
 */
public final class LibraryShelves extends SimpleJsonResourceReloadListener {
    public static final LibraryShelves INSTANCE = new LibraryShelves();

    private record Shelf(int order, ResourceLocation id, List<JsonElement> books) {
    }

    private volatile List<Shelf> shelves = List.of();

    private LibraryShelves() {
        super(new Gson(), "exile/library");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Shelf> loaded = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                List<JsonElement> books = new ArrayList<>();
                o.getAsJsonArray("books").forEach(books::add);
                loaded.add(new Shelf(o.has("order") ? o.get("order").getAsInt() : 100, file, List.copyOf(books)));
            } catch (RuntimeException ex) {
                ExileFrontier.LOG.error("Bad library shelf {}: {}", file, ex.getMessage());
            }
        });
        loaded.sort(Comparator.comparingInt(Shelf::order).thenComparing(Shelf::id));
        shelves = List.copyOf(loaded);
    }

    /** Every shelved book, one of each, in shelf order. Books naming an item this game doesn't have are left out. */
    public List<ItemStack> books(HolderLookup.Provider registries) {
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        List<ItemStack> out = new ArrayList<>();
        int absent = 0;
        for (Shelf shelf : shelves) {
            for (JsonElement json : shelf.books()) {
                ItemStack stack = ItemStack.CODEC.parse(ops, json).result().orElse(ItemStack.EMPTY);
                if (stack.isEmpty()) {
                    absent++;
                } else {
                    out.add(stack.copyWithCount(1));
                }
            }
        }
        if (absent > 0) {
            ExileFrontier.LOG.info("Wake Hall library: {} books shelved, {} left off (their mods are not loaded)",
                    out.size(), absent);
        }
        return out;
    }
}
