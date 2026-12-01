package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Ghost icons for other mods' slots as data, so a slot needs a line of JSON rather than compat code: client resources
 * {@code assets/<namespace>/exile_ghosts/*.json}, read in id order (a resource pack can add or override them; F3+T
 * reloads them).
 *
 * <pre>{@code
 * {"slots": [
 *   {"menu": "create:schematicannon", "slot": 4, "items": ["minecraft:gunpowder"]},
 *   {"menu": "supplementaries:pulley_block", "slot": 0, "items": ["#supplementaries:ropes", "#supplementaries:chains"]},
 *   {"menu": "tfmg:example", "slot": [0, 1], "fuel": true},
 *   {"menu": "oritech:charger_screen", "slot": 0, "sprite": "exile_core:ghost/chargeable"}
 * ],
 *  "_audit": {"create:toolbox": "takes anything"}}
 * }</pre>
 *
 * {@code menu} is the menu type's id, {@code slot} the slot's index in the menu (one or a list). What it shows is one
 * of: {@code items} (ids and {@code #tags}, shown faintly and cycled like every ghost), {@code fuel} (the pack's one
 * fuel picture, {@link GhostIcons#fuel()}), or {@code sprite} (a GUI sprite drawn like vanilla's empty-slot
 * silhouettes, for a slot whose items have no one picture; drawn by {@code tools/textures/ghost_slot_icons.py}).
 * {@code _audit} is for people: the slots looked at and left alone, and why.
 */
final class GhostTable extends SimpleJsonResourceReloadListener {
    /** One slot's ghost: items (with tags resolved on first use, after the client has its tags) or a sprite. */
    static final class Entry {
        private final List<String> ids;
        private final boolean fuel;
        @Nullable final ResourceLocation sprite;
        @Nullable private List<ItemStack> stacks;

        Entry(List<String> ids, boolean fuel, @Nullable ResourceLocation sprite) {
            this.ids = ids;
            this.fuel = fuel;
            this.sprite = sprite;
        }

        List<ItemStack> stacks() {
            if (fuel) return GhostIcons.fuel();
            List<ItemStack> out = stacks;
            if (out == null) {
                out = resolve(ids);
                if (!out.isEmpty()) stacks = out; // keep trying until the client has its tags
            }
            return out;
        }
    }

    private static volatile Map<ResourceLocation, Map<Integer, Entry>> byMenu = Map.of();

    GhostTable() { super(new Gson(), "exile_ghosts"); }

    /** The table's slots for this menu, by menu slot index, or null for a menu it does not name. */
    @Nullable
    static Map<Integer, Entry> forMenu(AbstractContainerMenu menu) {
        if (byMenu.isEmpty()) return null;
        try {
            return byMenu.get(BuiltInRegistries.MENU.getKey(menu.getType()));
        } catch (UnsupportedOperationException noType) {
            return null; // the player's own inventory and creative tabs have no menu type
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Map<Integer, Entry>> out = new HashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> file : new TreeMap<>(files).entrySet()) {
            try {
                for (JsonElement e : file.getValue().getAsJsonObject().getAsJsonArray("slots")) {
                    JsonObject o = e.getAsJsonObject();
                    Entry entry = entry(o);
                    Map<Integer, Entry> slots = out.computeIfAbsent(ResourceLocation.parse(o.get("menu").getAsString()),
                            k -> new HashMap<>());
                    for (int i : ints(o.get("slot"))) slots.put(i, entry);
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Ghost slots {} skipped: {}", file.getKey(), ex.getMessage());
            }
        }
        byMenu = Map.copyOf(out);
    }

    private static Entry entry(JsonObject o) {
        List<String> ids = new ArrayList<>();
        if (o.has("items")) for (JsonElement i : o.getAsJsonArray("items")) ids.add(i.getAsString());
        boolean fuel = o.has("fuel") && o.get("fuel").getAsBoolean();
        ResourceLocation sprite = o.has("sprite") ? ResourceLocation.parse(o.get("sprite").getAsString()) : null;
        if (ids.isEmpty() && !fuel && sprite == null) throw new IllegalArgumentException("a slot needs items, fuel or a sprite");
        return new Entry(List.copyOf(ids), fuel, sprite);
    }

    private static List<Integer> ints(JsonElement e) {
        if (!e.isJsonArray()) return List.of(e.getAsInt());
        List<Integer> out = new ArrayList<>();
        for (JsonElement i : (JsonArray) e) out.add(i.getAsInt());
        return out;
    }

    /** Ids and {@code #tags} to one stack of each item, in order; unknown ids drop out (their mod is absent). */
    private static List<ItemStack> resolve(List<String> ids) {
        Map<Item, ItemStack> out = new LinkedHashMap<>();
        for (String id : ids) {
            if (id.startsWith("#")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(id.substring(1)));
                BuiltInRegistries.ITEM.getTag(tag).ifPresent(set -> set.stream().map(Holder::value)
                        .forEach(item -> out.putIfAbsent(item, new ItemStack(item))));
            } else {
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id))
                        .ifPresent(item -> out.putIfAbsent(item, new ItemStack(item)));
            }
        }
        return List.copyOf(out.values());
    }
}
