package com.cybersicilian.exile_primal.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What a data row applies to: a list of {@code items} and/or an item {@code tag} (written {@code "tag": "c:ingots/copper"}
 * or {@code "#c:ingots/copper"}), and for rows about placed blocks, {@code blocks} and/or {@code block_tag}. Ids of
 * mods that are not loaded are skipped, so one row can name every mod's variants.
 */
public record Match(List<Item> items, @Nullable TagKey<Item> tag, List<Block> blocks, @Nullable TagKey<Block> blockTag) {
    public static final Match NONE = new Match(List.of(), null, List.of(), null);

    public boolean test(ItemStack stack) {
        return !stack.isEmpty() && (items.contains(stack.getItem()) || (tag != null && stack.is(tag)));
    }

    public boolean test(BlockState state) {
        return blocks.contains(state.getBlock()) || (blockTag != null && state.is(blockTag));
    }

    public boolean empty() {
        return items.isEmpty() && tag == null && blocks.isEmpty() && blockTag == null;
    }

    /** Stacks to show for this row (a recipe viewer, a ghost): its items, then its tag's members. */
    public List<ItemStack> stacks() {
        List<ItemStack> out = new ArrayList<>();
        items.forEach(i -> out.add(new ItemStack(i)));
        if (tag != null) {
            BuiltInRegistries.ITEM.getTag(tag).ifPresent(set -> {
                for (Holder<Item> h : set) {
                    out.add(new ItemStack(h.value()));
                }
            });
        }
        blocks.forEach(b -> {
            if (b.asItem() != net.minecraft.world.item.Items.AIR) {
                out.add(new ItemStack(b));
            }
        });
        if (blockTag != null) {
            BuiltInRegistries.BLOCK.getTag(blockTag).ifPresent(set -> {
                for (Holder<Block> h : set) {
                    if (h.value().asItem() != net.minecraft.world.item.Items.AIR) {
                        out.add(new ItemStack(h.value()));
                    }
                }
            });
        }
        return out;
    }

    public static Match read(JsonObject o) {
        List<Item> items = new ArrayList<>();
        if (o.has("items")) {
            for (JsonElement e : o.getAsJsonArray("items")) {
                item(e.getAsString()).ifPresent(items::add);
            }
        }
        if (o.has("item")) {
            item(o.get("item").getAsString()).ifPresent(items::add);
        }
        TagKey<Item> tag = o.has("tag") ? TagKey.create(Registries.ITEM, id(o.get("tag").getAsString())) : null;
        List<Block> blocks = new ArrayList<>();
        if (o.has("blocks")) {
            for (JsonElement e : o.getAsJsonArray("blocks")) {
                BuiltInRegistries.BLOCK.getOptional(id(e.getAsString())).ifPresent(blocks::add);
            }
        }
        TagKey<Block> blockTag = o.has("block_tag") ? TagKey.create(Registries.BLOCK, id(o.get("block_tag").getAsString())) : null;
        return new Match(List.copyOf(items), tag, List.copyOf(blocks), blockTag);
    }

    private static Optional<Item> item(String id) {
        return BuiltInRegistries.ITEM.getOptional(id(id));
    }

    /** An id, with or without a leading {@code #}. */
    public static ResourceLocation id(String s) {
        return ResourceLocation.parse(s.startsWith("#") ? s.substring(1) : s);
    }
}
