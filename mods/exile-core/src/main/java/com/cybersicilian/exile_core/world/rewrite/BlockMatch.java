package com.cybersicilian.exile_core.world.rewrite;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Blocks named in data by id or by tag ({@code "#ns:path"}), one name or a list. A name that isn't registered matches
 * nothing, so a file may name blocks of mods the pack later drops.
 */
public record BlockMatch(Set<Block> blocks, List<TagKey<Block>> tags) implements Predicate<BlockState> {
    public static final BlockMatch NONE = new BlockMatch(Set.of(), List.of());

    public static BlockMatch parse(JsonElement json) {
        Set<Block> blocks = new HashSet<>();
        List<TagKey<Block>> tags = new ArrayList<>();
        List<JsonElement> names = new ArrayList<>();
        if (json.isJsonArray()) json.getAsJsonArray().forEach(names::add);
        else names.add(json);
        for (JsonElement e : names) {
            String name = e.getAsString();
            if (name.startsWith("#")) {
                tags.add(TagKey.create(Registries.BLOCK, ResourceLocation.parse(name.substring(1))));
            } else {
                block(name).ifPresent(blocks::add);
            }
        }
        return new BlockMatch(Set.copyOf(blocks), List.copyOf(tags));
    }

    /** The registered block of that id; air and unknown ids are empty. */
    public static java.util.Optional<Block> block(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return java.util.Optional.empty();
        return BuiltInRegistries.BLOCK.getOptional(rl).filter(b -> b != Blocks.AIR);
    }

    @Override
    public boolean test(BlockState state) {
        if (blocks.contains(state.getBlock())) return true;
        for (TagKey<Block> tag : tags) {
            if (state.is(tag)) return true;
        }
        return false;
    }
}
