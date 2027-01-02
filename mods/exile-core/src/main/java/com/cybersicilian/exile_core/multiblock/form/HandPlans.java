package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.form.HandProcess.Product;
import com.cybersicilian.exile_core.multiblock.form.HandProcess.Treatment;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/** One family shares a bed and either an item catch or a patient position. */
final class HandPlans {
    private HandPlans() {}

    private static Item item(JsonObject row, String key) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(GsonHelper.getAsString(row, key)))
                .filter(i -> i != Items.AIR).orElseThrow(() -> new IllegalArgumentException("Unknown " + key));
    }

    private static int amount(JsonObject row, String key, int max) {
        var value = row.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
                || !value.getAsString().matches("[1-9][0-9]{0,4}") || value.getAsInt() > max)
            throw new IllegalArgumentException("Invalid " + key);
        return value.getAsInt();
    }

    private static int stack(JsonObject row, String key, Item item) {
        return amount(row, key, new ItemStack(item).getMaxStackSize());
    }

    private static JsonArray array(JsonObject row, String key, int max) {
        if (!row.has(key)) return new JsonArray();
        var a = GsonHelper.getAsJsonArray(row, key);
        if (a.size() > max) throw new IllegalArgumentException("Too many " + key);
        return a;
    }

    private static boolean supplied(JsonObject row) {
        if (!row.has("requires_mod")) return true;
        String ns = GsonHelper.getAsString(row, "requires_mod");
        for (String key : List.of("input", "output", "effect", "mesh"))
            if (row.has(key) && ResourceLocation.parse(GsonHelper.getAsString(row, key)).getNamespace().equals(ns))
                return ModList.get().isLoaded(ns);
        throw new IllegalArgumentException("Wrong optional supplier " + ns);
    }

    static HandProcess parse(JsonObject row) {
        var base = operation(row, false);
        var choices = routes(row, "alternatives", base, false);
        if (row.has("screens") && (vessel(base.input()) || choices.stream().anyMatch(c -> vessel(c.input()))))
            throw new IllegalArgumentException("Rinse vessel cannot also be a feed");
        var screens = new ArrayList<StrokeScreen>();
        var seen = new HashSet<Item>();
        for (var element : array(row, "screens", 8)) {
            if (!(base.result() instanceof Product)) throw new IllegalArgumentException("A patient cannot use a screen");
            var part = element.getAsJsonObject();
            if (!supplied(part)) continue;
            Item mesh = item(part, "mesh");
            if (!seen.add(mesh) || vessel(mesh)
                    || base.input() == mesh || choices.stream().anyMatch(c -> c.input() == mesh))
                throw new IllegalArgumentException("Ambiguous screen");
            var dry = routes(part, "dry", base, true);
            var wash = routes(part, "wash", base, true);
            if (dry.isEmpty() && wash.isEmpty()) throw new IllegalArgumentException("No screen cuts");
            screens.add(new StrokeScreen(mesh, stack(part, "count", mesh), amount(part, "time_percent", 100), dry, wash));
        }
        for (var screen : screens) for (var cuts : List.of(screen.dry(), screen.wash()))
            for (var cut : cuts) if (seen.contains(cut.input()) || vessel(cut.input()))
                throw new IllegalArgumentException("Screen part cannot also be a feed");
        return new HandProcess(base.input(), base.cost(), base.result(), base.recovery(), choices, screens, false);
    }

    private static boolean vessel(Item item) { return item == Items.WATER_BUCKET || item == Items.BUCKET; }

    private static List<HandProcess> routes(JsonObject row, String field, HandProcess base, boolean screened) {
        var choices = new ArrayList<HandProcess>();
        var seen = new HashSet<Item>();
        if (!screened) seen.add(base.input());
        for (var element : array(row, field, 64)) {
            var choice = element.getAsJsonObject();
            if (choice.has("alternatives") || choice.has("screens") || choice.has("dry") || choice.has("wash"))
                throw new IllegalArgumentException("Nested hand process");
            if (!supplied(choice)) continue;
            var cut = operation(choice, field.equals("wash"));
            if (!seen.add(cut.input()) || (base.result() instanceof Product) != (cut.result() instanceof Product))
                throw new IllegalArgumentException("Duplicate feed or incompatible output");
            choices.add(cut);
        }
        return List.copyOf(choices);
    }

    private static HandProcess operation(JsonObject row, boolean rinse) {
        if (row.has("output") == row.has("effect")) throw new IllegalArgumentException("Choose one result");
        var input = item(row, "input");
        HandProcess.Result result;
        if (row.has("output")) {
            var product = item(row, "output");
            var seen = new HashSet<Item>();
            seen.add(input);
            if (!seen.add(product)) throw new IllegalArgumentException("Self conversion");
            var extra = new ArrayList<HandProcess.Catch>();
            for (var element : array(row, "coproducts", StrokeCatch.SLOTS - 1)) {
                var side = element.getAsJsonObject();
                if (side.has("input") || side.has("effect") || side.has("coproducts"))
                    throw new IllegalArgumentException("Invalid catch");
                if (!supplied(side)) continue;
                var material = item(side, "output");
                if (!seen.add(material)) throw new IllegalArgumentException("Repeated catch");
                extra.add(new HandProcess.Catch(material, stack(side, "count", material)));
            }
            result = new Product(product, stack(row, "count", product), List.copyOf(extra));
        } else {
            if (row.has("coproducts")) throw new IllegalArgumentException("Treatment cannot issue products");
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(GsonHelper.getAsString(row, "effect")))
                    .orElseThrow(() -> new IllegalArgumentException("Unknown treatment"));
            result = new Treatment(effect, amount(row, "seconds", 3600));
        }
        return new HandProcess(input, stack(row, "cost", input), result, amount(row, "recovery", 72000),
                List.of(), List.of(), rinse);
    }
}
