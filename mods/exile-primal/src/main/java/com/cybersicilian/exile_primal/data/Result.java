package com.cybersicilian.exile_primal.data;

import com.cybersicilian.exile_primal.ExilePrimal;
import com.cybersicilian.exile_primal.api.PrimalHooks;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What a pattern makes: an item stack written as vanilla writes one ({@code {"id": ..., "count": ..., "components":
 * {...}}}), where the text {@code {material}} anywhere in it is replaced by the worked material's id. So one pattern
 * makes a Tinkers pick head of whatever stone or metal it was worked from:
 * <pre>{"id": "tconstruct:pick_head", "components": {"minecraft:custom_data": {"Material": "{material}"}}}</pre>
 * Decoded when the piece is finished, against the level's registries, and checked by the pack's
 * {@link PrimalHooks.ResultFilter}. A result whose item is missing (its mod is not loaded) makes nothing.
 */
public record Result(String template, ResourceLocation item) {
    public static Result read(JsonElement json) {
        String text = json.toString();
        ResourceLocation item;
        if (json.isJsonPrimitive()) {
            item = ResourceLocation.parse(json.getAsString());
            text = "{\"id\":\"" + item + "\"}";
        } else {
            item = ResourceLocation.parse(json.getAsJsonObject().get("id").getAsString());
        }
        return new Result(text, item);
    }

    /** Whether the result's item exists in this game. */
    public boolean present() {
        return BuiltInRegistries.ITEM.containsKey(item);
    }

    /** The finished stack for this material, or empty when it can't be made. */
    public ItemStack make(HolderLookup.Provider registries, String material) {
        if (!present()) {
            return ItemStack.EMPTY;
        }
        String filled = template.replace("{material}", material == null ? "" : material);
        try {
            JsonElement json = JsonParser.parseString(filled);
            ItemStack stack = ItemStack.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, registries), json)
                    .resultOrPartial(e -> ExilePrimal.LOGGER.warn("Bad result {}: {}", filled, e))
                    .orElse(ItemStack.EMPTY);
            if (stack.isEmpty() || !PrimalHooks.results().allowed(stack, material)) {
                return ItemStack.EMPTY;
            }
            return stack;
        } catch (RuntimeException e) {
            ExilePrimal.LOGGER.warn("Bad result {}: {}", filled, e.getMessage());
            return ItemStack.EMPTY;
        }
    }

    /** A stack to show in a recipe viewer, before any material is known. */
    public ItemStack preview(HolderLookup.Provider registries, String material) {
        ItemStack s = make(registries, material);
        if (!s.isEmpty()) {
            return s;
        }
        return present() ? new ItemStack(BuiltInRegistries.ITEM.get(item)) : ItemStack.EMPTY;
    }
}
