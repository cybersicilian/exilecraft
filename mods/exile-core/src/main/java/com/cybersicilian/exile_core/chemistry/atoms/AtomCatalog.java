package com.cybersicilian.exile_core.chemistry.atoms;

import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Only explicitly approved, unmodified stock can cross the boundary. */
public final class AtomCatalog {
    /** Same eligibility and per-item quantities as the machine, including stack alterations. */
    public static java.util.Optional<String> bill(ItemStack stack) {
        if (!com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) return java.util.Optional.empty();
        return java.util.Optional.ofNullable(recipe(stack)).map(AtomRecipe::bill);
    }

    private static final Map<String, AtomRecipe> RECIPES = load();

    private static Map<String, AtomRecipe> load() {
        var rows = new LinkedHashMap<String, AtomRecipe>();
        try (var stream = AtomCatalog.class.getResourceAsStream("/assets/exile_core/atom_recipes.json");
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonObject row = entry.getValue().getAsJsonObject();
                var atoms = new LinkedHashMap<String, Integer>();
                row.getAsJsonObject("atoms").entrySet().forEach(e -> atoms.put(e.getKey(), e.getValue().getAsInt()));
                String id = entry.getKey();
                rows.put(id, new AtomRecipe(id, row.get("grade").getAsInt(), atoms));
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Reading atom recipes", e);
        }
        return Map.copyOf(rows);
    }

    static AtomRecipe recipe(String id) {
        AtomRecipe row = RECIPES.get(id);
        if (row == null) return null;
        var key = ResourceLocation.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) return null;
        var makeup = MakeupData.of(key);
        if (!Set.copyOf(makeup.elements()).equals(row.atoms().keySet())) return null;
        return row;
    }

    static AtomRecipe recipe(ItemStack stack) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return null;
        return recipe(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    static ItemStack output(AtomRecipe row) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(row.id())));
    }

    static Set<String> ids() { return RECIPES.keySet(); }
}
