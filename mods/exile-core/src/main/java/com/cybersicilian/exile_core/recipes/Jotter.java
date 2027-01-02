package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What the player has jotted down about recipes: the things marked, the goals on the Plan, the way chosen to make
 * each thing, and whether the Plan's shopping list is pinned to the screen (#2555). Kept on this client in {@code config/exile_core/recipes.json}, whichever world it is. Client side.
 */
public final class Jotter {
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("exile_core/recipes.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int LAST = 18;

    /** A recipe: its kind and its id. */
    public record Way(ResourceLocation kind, ResourceLocation id) {
        public static Way of(Leaf leaf) { return new Way(leaf.kind().id(), leaf.id()); }
    }

    /** So many of a thing to make. */
    public record Goal(Thing thing, long amount) {}

    private static final List<Thing> marks = new ArrayList<>(), looked = new ArrayList<>();
    private static final List<Goal> goals = new ArrayList<>();
    private static final Map<String, Way> ways = new LinkedHashMap<>();
    private static boolean read, pinned;
    /** Counts every change, for what is worked out from this. */
    private static int edition;

    private Jotter() {}

    public static int edition() { return edition; }

    // Save every choice. Only project the current character's discoveries into the Catalogue and Plan.
    private static int projected = -1, discoveries = -1;
    private static List<Thing> visibleMarks = List.of();
    private static List<Goal> visibleGoals = List.of();

    private static void project() {
        read();
        if (projected == edition && discoveries == Catalogue.generation()) return;
        visibleMarks = marks.stream().filter(t -> !RecipeBook.hidden(t)).toList();
        visibleGoals = goals.stream().filter(g -> Known.visible(g.thing())).toList();
        projected = edition;
        discoveries = Catalogue.generation();
    }

    // ---- marks -------------------------------------------------------------------------------------------------

    public static List<Thing> marks() {
        project();
        return visibleMarks;
    }

    public static boolean marked(Thing t) { return has(marks(), t); }

    public static void mark(Thing t) {
        read();
        if (!marks.removeIf(m -> m.key().equals(t.key()))) marks.add(t.times(1));
        changed();
    }

    /** The things last looked up, newest first; forgotten when the game closes. */
    public static List<Thing> looked() { return looked.stream().filter(t -> !RecipeBook.hidden(t)).toList(); }

    public static void look(Thing t) {
        looked.removeIf(m -> m.key().equals(t.key()));
        looked.add(0, t.times(1));
        if (looked.size() > LAST) looked.remove(looked.size() - 1);
    }

    private static boolean has(List<Thing> in, Thing t) { return in.stream().anyMatch(m -> m.key().equals(t.key())); }

    // ---- the Plan ----------------------------------------------------------------------------------------------

    public static List<Goal> goals() {
        project();
        return visibleGoals;
    }

    /** Sets how many of a thing the Plan is for, adding it as a goal; none takes it off. */
    public static void goal(Thing t, long amount) {
        read();
        int at = -1;
        for (int i = 0; i < goals.size(); i++) if (goals.get(i).thing.key().equals(t.key())) at = i;
        if (amount <= 0) {
            if (at >= 0) goals.remove(at);
        } else if (at >= 0) {
            goals.set(at, new Goal(goals.get(at).thing, amount));
        } else {
            goals.add(new Goal(t.times(1), amount));
        }
        changed();
    }

    public static long goalFor(Thing t) { return goals().stream().filter(g -> g.thing.key().equals(t.key())).mapToLong(Goal::amount).findFirst().orElse(0); }

    /** Whether what the Plan still lacks is pinned to the screen as a shopping list. */
    public static boolean pinned() {
        read();
        return pinned;
    }

    public static void pin(boolean on) {
        read();
        if (pinned == on) return;
        pinned = on;
        changed();
    }

    /** The way chosen to make a thing, or null. */
    @Nullable
    public static Way way(String thing) {
        read();
        return ways.get(thing);
    }

    public static boolean chosen(Leaf leaf) {
        return leaf.id() != null && leaf.outputs().stream().map(Things::discovered).anyMatch(o -> !o.isEmpty() && Way.of(leaf).equals(way(o.first().key())));
    }

    /** Makes everything the recipe makes this way, or no longer. */
    public static void choose(Leaf leaf) {
        boolean off = chosen(leaf);
        Way way = Way.of(leaf);
        leaf.outputs().stream().map(Things::discovered).filter(o -> !o.isEmpty()).forEach(o -> {
            if (off) ways.remove(o.first().key(), way);
            else ways.put(o.first().key(), way);
        });
        changed();
    }

    // ---- keeping it --------------------------------------------------------------------------------------------

    private static void changed() {
        edition++;
        JsonObject json = new JsonObject();
        JsonArray m = new JsonArray(), g = new JsonArray();
        marks.forEach(t -> m.add(write(t)));
        goals.forEach(goal -> {
            JsonObject o = write(goal.thing);
            o.addProperty("amount", goal.amount);
            g.add(o);
        });
        JsonObject w = new JsonObject();
        ways.forEach((thing, way) -> w.addProperty(thing, way.kind + " " + way.id));
        json.add("marks", m);
        json.add("goals", g);
        json.add("ways", w);
        json.addProperty("pinned", pinned);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(json));
        } catch (IOException e) {
            ExileCore.LOGGER.warn("The Ledger could not keep its recipe marks in {}", FILE, e);
        }
    }

    private static void read() {
        if (read || Minecraft.getInstance().level == null) return;
        read = true;
        if (!Files.exists(FILE)) return;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            json.getAsJsonArray("marks").forEach(e -> add(marks, e.getAsJsonObject()));
            for (JsonElement e : json.getAsJsonArray("goals")) {
                Thing t = thing(e.getAsJsonObject());
                if (t != null) goals.add(new Goal(t, Math.max(1, e.getAsJsonObject().get("amount").getAsLong())));
            }
            pinned = json.has("pinned") && json.get("pinned").getAsBoolean();
            json.getAsJsonObject("ways").entrySet().forEach(e -> {
                String[] at = e.getValue().getAsString().split(" ");
                ways.put(e.getKey(), new Way(ResourceLocation.parse(at[0]), ResourceLocation.parse(at[1])));
            });
        } catch (IOException | RuntimeException e) {
            ExileCore.LOGGER.warn("The Ledger could not read its recipe marks from {}", FILE, e);
        }
    }

    private static void add(List<Thing> to, JsonObject json) {
        Thing t = thing(json);
        if (t != null) to.add(t);
    }

    private static RegistryOps<JsonElement> ops() { return Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE); }

    private static JsonObject write(Thing t) {
        JsonObject o = new JsonObject();
        if (t instanceof ItemThing) ItemStack.CODEC.encodeStart(ops(), t.times(1).stack()).ifSuccess(j -> o.add("item", j));
        else if (t instanceof FluidThing) FluidStack.CODEC.encodeStart(ops(), t.times(1).fluid()).ifSuccess(j -> o.add("fluid", j));
        else o.addProperty("key", t.key());
        return o;
    }

    @Nullable
    private static Thing thing(JsonObject o) {
        if (o.has("item")) return ItemStack.CODEC.parse(ops(), o.get("item")).result().map(s -> (Thing) ItemThing.of(s)).orElse(null);
        if (o.has("fluid")) return FluidStack.CODEC.parse(ops(), o.get("fluid")).result().map(s -> (Thing) FluidThing.of(s)).orElse(null);
        if (!o.has("key")) return null;
        RecipeBook.Library l = RecipeBook.library();
        Thing effect = EffectThing.byKey(o.get("key").getAsString());
        return effect != null || l == null ? effect : l.byKey(o.get("key").getAsString());
    }
}
