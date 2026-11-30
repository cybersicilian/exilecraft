package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.pottery.ClayPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;

/**
 * The pottery data tables, each a folder under {@code data/<ns>/exile/}:
 * <ul>
 *   <li>{@code clay_forming}: one form per file (the file name is its id): result item and count, and the layers,
 *       bottom first, each up to 8 rows of 8 ({@code '#'} is clay)</li>
 *   <li>{@code kiln_firing}: {@code entries} of input (id or {@code #tag}), result, count, ticks in a pit kiln and
 *       an optional {@code energy}: the fuel energy the kiln must hold to fire it (default: the fuel table's)</li>
 *   <li>{@code crucible_melting}: {@code entries} of input, fluid (a concrete fluid id), mB, ticks over the fire</li>
 *   <li>{@code mould_casting}: {@code entries} of mould (item id), fluid (id or {@code #tag}, e.g.
 *       {@code #c:molten_copper}), mB, cooling ticks, and a result: {@code item} (or {@code tag}, its first member),
 *       {@code count} and an optional Tinkers {@code material}</li>
 * </ul>
 * Entries whose items or fluids are not in this game (Tinkers absent, no tin yet) are skipped, so the tables can
 * name every mod's metals.
 *
 * <p>A Tinkers part is built without a compile dependency on Tinkers: Neo Tinkers keeps a part's material as the
 * string {@code "Material"} in the stack's {@code minecraft:custom_data} ({@code IMaterialItem.setMaterialForced},
 * read from the 3.12.1 jar), so {@code material: "tconstruct:copper"} on {@code tconstruct:pick_head} is a copper
 * pick head. If Tinkers ever moves that into its own data component, only {@link Result#make} changes.
 */
public final class PotteryTables {
    private PotteryTables() {}

    public record Form(ResourceLocation id, ClayPattern pattern, ResourceLocation result, int count) {}

    /** {@code energy} is what the kiln must hold to fire this piece; 0 means the fuel table's default. */
    public record Firing(String input, ResourceLocation result, int count, int ticks, int energy) {}

    public record Melting(String input, ResourceLocation fluid, int amount, int ticks) {}

    public record Result(ResourceLocation item, ResourceLocation tag, int count, String material) {
        /** The cast item, or empty when the item (or every member of the tag) is missing. */
        public ItemStack make() {
            Item it = null;
            if (item != null && BuiltInRegistries.ITEM.containsKey(item)) it = BuiltInRegistries.ITEM.get(item);
            if (it == null && tag != null) {
                var set = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, tag));
                if (set.isPresent()) {
                    for (Holder<Item> h : set.get()) { it = h.value(); break; }
                }
            }
            if (it == null || it == Items.AIR) return ItemStack.EMPTY;
            ItemStack out = new ItemStack(it, Math.max(1, count));
            if (material != null && !material.isEmpty()) {
                CustomData.update(DataComponents.CUSTOM_DATA, out, t -> t.putString("Material", material));
            }
            return out;
        }
    }

    public record Casting(ResourceLocation mould, String fluid, int amount, int coolTicks, Result result) {}

    private static final Map<ResourceLocation, Form> FORMS = new TreeMap<>();
    private static final List<Firing> FIRING = new ArrayList<>();
    private static final List<Melting> MELTING = new ArrayList<>();
    private static final List<Casting> CASTING = new ArrayList<>();

    public static final Listener FORMS_LISTENER = new Listener("exile/clay_forming", PotteryTables::loadForms);
    public static final Listener FIRING_LISTENER = new Listener("exile/kiln_firing", PotteryTables::loadFiring);
    public static final Listener MELTING_LISTENER = new Listener("exile/crucible_melting", PotteryTables::loadMelting);
    public static final Listener CASTING_LISTENER = new Listener("exile/mould_casting", PotteryTables::loadCasting);

    public static final class Listener extends SimpleJsonResourceReloadListener {
        private final Consumer<Map<ResourceLocation, JsonElement>> loader;

        Listener(String folder, Consumer<Map<ResourceLocation, JsonElement>> loader) {
            super(new Gson(), folder);
            this.loader = loader;
        }

        /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
        public void load(Map<ResourceLocation, JsonElement> files) { loader.accept(files); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            loader.accept(files);
        }
    }

    // --- lookups ---------------------------------------------------------------------------------------------

    /** Every form, in id order (the order the forming block cycles through). */
    public static List<Form> forms() { return new ArrayList<>(FORMS.values()); }

    /** Every row of each table, in load order (for the recipe viewer). */
    public static List<Firing> firings() { return List.copyOf(FIRING); }
    public static List<Melting> meltings() { return List.copyOf(MELTING); }
    public static List<Casting> castings() { return List.copyOf(CASTING); }

    public static Form form(ResourceLocation id) { return id == null ? null : FORMS.get(id); }

    public static Firing firing(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Firing f : FIRING) if (matches(stack, f.input())) return f;
        return null;
    }

    public static Melting melting(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Melting m : MELTING) if (matches(stack, m.input())) return m;
        return null;
    }

    public static Casting casting(Item mould, ResourceLocation fluid) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(mould);
        for (Casting c : CASTING) if (c.mould().equals(id) && fluidMatches(fluid, c.fluid())) return c;
        return null;
    }

    /** Any casting this mould takes (to say how much metal it needs). */
    public static Casting anyCasting(Item mould) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(mould);
        for (Casting c : CASTING) if (c.mould().equals(id)) return c;
        return null;
    }

    public static boolean matches(ItemStack stack, String key) {
        try {
            if (key.startsWith("#")) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1))));
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(key));
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean fluidMatches(ResourceLocation fluid, String key) {
        if (fluid == null || !BuiltInRegistries.FLUID.containsKey(fluid)) return false;
        try {
            if (key.startsWith("#")) {
                Fluid f = BuiltInRegistries.FLUID.get(fluid);
                return f.is(TagKey.create(Registries.FLUID, ResourceLocation.parse(key.substring(1))));
            }
            return fluid.equals(ResourceLocation.parse(key));
        } catch (RuntimeException e) {
            return false;
        }
    }

    // --- loading ---------------------------------------------------------------------------------------------

    private static void loadForms(Map<ResourceLocation, JsonElement> files) {
        FORMS.clear();
        files.forEach((id, el) -> {
            try {
                JsonObject o = el.getAsJsonObject();
                ResourceLocation result = ResourceLocation.parse(GsonHelper.getAsString(o, "result"));
                if (!BuiltInRegistries.ITEM.containsKey(result)) return;
                List<List<String>> layers = new ArrayList<>();
                for (JsonElement layer : GsonHelper.getAsJsonArray(o, "layers")) {
                    List<String> rows = new ArrayList<>();
                    for (JsonElement row : layer.getAsJsonArray()) rows.add(row.getAsString());
                    layers.add(rows);
                }
                FORMS.put(id, new Form(id, ClayPattern.parse(layers), result, GsonHelper.getAsInt(o, "count", 1)));
            } catch (RuntimeException e) {
                ExileCore.LOGGER.warn("Bad clay form {}: {}", id, e.getMessage());
            }
        });
        ExileCore.LOGGER.info("Loaded {} clay forms", FORMS.size());
    }

    private static void entries(Map<ResourceLocation, JsonElement> files, String what, Consumer<JsonObject> each) {
        files.forEach((id, el) -> {
            JsonArray arr = GsonHelper.getAsJsonArray(el.getAsJsonObject(), "entries");
            for (JsonElement e : arr) {
                try {
                    each.accept(e.getAsJsonObject());
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.warn("Bad {} entry in {}: {}", what, id, ex.getMessage());
                }
            }
        });
    }

    private static void loadFiring(Map<ResourceLocation, JsonElement> files) {
        FIRING.clear();
        entries(files, "kiln firing", o -> {
            ResourceLocation result = ResourceLocation.parse(GsonHelper.getAsString(o, "result"));
            if (!BuiltInRegistries.ITEM.containsKey(result)) return;
            FIRING.add(new Firing(GsonHelper.getAsString(o, "input"), result, GsonHelper.getAsInt(o, "count", 1),
                    GsonHelper.getAsInt(o, "ticks", 16000), Math.max(0, GsonHelper.getAsInt(o, "energy", 0))));
        });
    }

    private static void loadMelting(Map<ResourceLocation, JsonElement> files) {
        MELTING.clear();
        entries(files, "crucible melting", o -> {
            ResourceLocation fluid = ResourceLocation.parse(GsonHelper.getAsString(o, "fluid"));
            if (!BuiltInRegistries.FLUID.containsKey(fluid)) return;
            MELTING.add(new Melting(GsonHelper.getAsString(o, "input"), fluid, GsonHelper.getAsInt(o, "amount"),
                    GsonHelper.getAsInt(o, "ticks", 200)));
        });
    }

    private static void loadCasting(Map<ResourceLocation, JsonElement> files) {
        CASTING.clear();
        entries(files, "mould casting", o -> {
            JsonObject r = GsonHelper.getAsJsonObject(o, "result");
            Result result = new Result(
                    r.has("item") ? ResourceLocation.parse(GsonHelper.getAsString(r, "item")) : null,
                    r.has("tag") ? ResourceLocation.parse(GsonHelper.getAsString(r, "tag")) : null,
                    GsonHelper.getAsInt(r, "count", 1),
                    r.has("material") ? GsonHelper.getAsString(r, "material") : null);
            if (result.item() != null && !BuiltInRegistries.ITEM.containsKey(result.item()) && result.tag() == null) return;
            CASTING.add(new Casting(ResourceLocation.parse(GsonHelper.getAsString(o, "mould")),
                    GsonHelper.getAsString(o, "fluid"), GsonHelper.getAsInt(o, "amount"),
                    GsonHelper.getAsInt(o, "cool_ticks", 200), result));
        });
    }
}
