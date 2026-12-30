package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class SureFooting {
    private SureFooting() {}

    public static boolean roof(Player p, BlockState state) {
        if (!Characters.has(p, "roof_runner")) return false;
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return id.endsWith("tile") || id.contains("tile_") || id.contains("tiles") || id.contains("thatch") || id.contains("roof") || id.contains("shingle");
    }

    public static boolean steady(Player p, BlockState state) {
        return roof(p, state) || Characters.has(p, "roof_runner") && (state.is(BlockTags.STAIRS) || state.is(BlockTags.SLABS))
                || Characters.has(p, "beam_walker") && beam(state);
    }

    public static boolean beam(BlockState state) {
        if (state.is(Blocks.SCAFFOLDING)) return true;
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        if (state.is(BlockTags.LOGS) && state.hasProperty(axis))
            return state.getValue(axis).isHorizontal();
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("beam");
    }
}
