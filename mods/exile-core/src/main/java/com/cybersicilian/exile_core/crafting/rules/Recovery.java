package com.cybersicilian.exile_core.crafting.rules;

import static com.cybersicilian.exile_core.crafting.rules.FittedRecipes.*;

import com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.Batch;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Keep the value of a cut piece when another station accepts it for dressing or salvage. */
final class Recovery {
    private static final String CHIPS = "createdieselgenerators:wood_chip";

    private Recovery() {}

    static boolean identityCut(JsonObject source, String out) {
        // A provider can accidentally name the cut slab as both the stock and the result.
        return source.get("ingredient") instanceof JsonObject in && in.size() == 1 && out.equals(text(in.get("item")))
                && source.get("result") instanceof JsonObject stack && !stack.has("components")
                && stack.has("count") && stack.get("count").isJsonPrimitive()
                && stack.getAsJsonPrimitive("count").isNumber() && stack.get("count").getAsInt() > 1;
    }

    private static boolean mixedStone(String material) {
        // Create and its add-ons put full blocks, stairs and walls in the same item tag.
        // Two blocks and two slabs make four stairs. Valuing a stair as a block creates stock.
        return material.startsWith("#") && material.contains(":stone_types/")
                || material.equals("#garnished:amber_remnant_blocks")
                || material.equals("#dndecor:dark_metal_decor");
    }

    private static String profile(JsonElement input) {
        // Some providers put even a single material in an alternatives array.
        return input instanceof JsonArray choices && choices.size() == 1 ? id(choices.get(0)) : id(input);
    }

    private static long pieces(Batch b, String suffix) {
        return b.parts.stream().filter(p -> profile(p).endsWith(suffix)).count();
    }

    private static boolean limit(Batch b, int count) {
        if (b.count <= count) return false;
        b.hand = b.source.deepCopy();
        b.hand.getAsJsonObject("result").addProperty("count", count);
        return true;
    }

    static boolean cut(Batch b) {
        // A powered saw splits each roof block into two salvageable slabs. Two planks
        // and two slabs pay for three whole blocks, regardless of the wood species.
        if (b.shaped && b.out.endsWith("_shingles") && b.shape(2, 4)
                && pieces(b, "_slab") == 2 && pieces(b, "_planks") == 2) return limit(b, 3);
        // One slab, post and peg per length. Some rails are salvageable as fences
        // for six chips each. The full-plank and balcony layouts keep four lengths.
        if (b.shaped && (b.out.endsWith("_railing") || b.out.endsWith("_banister"))
                && b.shape(3, 6) && b.has(PEG)
                && b.stock.stream().anyMatch(part -> ConstructionRecipes.rods(id(part)))
                && pieces(b, "_slab") == 2) return limit(b, 2);
        // A recovered button can return one plank at a cutting board or up to eight chips.
        if (!b.shaped && !b.stone && b.out.endsWith("_button") && b.shape(1, 1)
                && b.material(0).endsWith("_planks")) return limit(b, 1);
        if (b.stone && mixedStone(b.material(0))) {
            // A stone-type tag includes all the profiles. A slab can change finish at 1:1,
            // but a half block must never become a whole block. Keep all full-block finishes.
            if (b.out.endsWith("_slab") && b.count == 1) return false;
            b.hand = b.source.deepCopy();
            b.hand.add("ingredient", whole(b.stock.getFirst().getAsJsonObject()));
            return true;
        }
        if (b.shaped && b.out.startsWith("bloomingnature:chiseled_") && b.shape(1, 4)
                && b.material(0).endsWith("_slab") && b.count == 4) {
            b.batch(2).tool(CHISEL);
            b.machine.getAsJsonObject("result").addProperty("count", 2);
            return true;
        }
        return false;
    }

    static JsonObject process(JsonObject r) {
        if (!(r.get("ingredients") instanceof JsonArray inputs) || inputs.size() != 1
                || !(inputs.get(0) instanceof JsonObject part)) return r;
        if (mixedStone(id(part))) {
            JsonObject copy = r.deepCopy();
            // Create tries the fluid codec first. A difference made entirely of tags
            // matches both codecs. An item alternatives array is unambiguous.
            var choice = new JsonArray();
            choice.add(whole(part));
            copy.getAsJsonArray("ingredients").set(0, choice);
            return copy;
        }
        if (!"create:crushing".equals(text(r.get("type")))) return r;
        // A pressed plank costs eight chips and gives four sticks. Include the possible
        // bonus chip. The hand fence batch and powered saw both have to cover the refund.
        int limit = switch (id(part)) {
            case "minecraft:ladder" -> 3;           // seven sticks for three ladders
            case "#minecraft:wooden_fences" -> 5;   // two boards and four sticks for four runs
            case "#c:chests/wooden" -> 55;          // seven boards plus hardware
            default -> 0;
        };
        if (limit == 0 || !(r.get("results") instanceof JsonArray drops)
                || drops.isEmpty() || !(drops.get(0) instanceof JsonObject first) || !CHIPS.equals(id(first))
                || !first.has("count") || !first.get("count").isJsonPrimitive()
                || !first.getAsJsonPrimitive("count").isNumber() || first.get("count").getAsInt() <= limit) return r;
        JsonObject copy = r.deepCopy();
        copy.getAsJsonArray("results").get(0).getAsJsonObject().addProperty("count", limit);
        return copy;
    }

    private static JsonObject whole(JsonObject stock) {
        var partial = new JsonArray();
        for (String profile : new String[]{"slabs", "stairs", "walls"})
            partial.add(ingredient("#minecraft:" + profile));
        var filter = new JsonObject();
        filter.addProperty("type", "neoforge:difference");
        filter.add("base", stock);
        filter.add("subtracted", partial);
        return filter;
    }
}
