package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.world.TableSides;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Use the pack’s working stations, including surviving legacy blocks. Leave the top of a grid to its cells. */
final class HandStations {
    private static final TagKey<Block> METAL_ANVILS = TagKey.create(Registries.BLOCK,
            ResourceLocation.parse("exile_tinkers:forging/metal_anvils"));
    private static final TagKey<Block> CARPENTER = TagKey.create(Registries.BLOCK,
            ResourceLocation.parse("exile_core:workshop/carpenter/bench"));

    private HandStations() {}

    static boolean anvil(BlockState state) {
        return state.is(METAL_ANVILS) || state.is(BlockTags.ANVIL);
    }

    static boolean side(BlockState state, Direction face, StationKind kind) {
        return face != null && face.getAxis().isHorizontal() && CraftingStumpBlock.kind(state) == kind;
    }

    static boolean loom(BlockState state, Direction face) {
        return state.is(Blocks.LOOM) || TableSides.LOOM.hosts(state) || side(state, face, StationKind.SEWING_TABLE);
    }

    static boolean carpentry(BlockState state, Direction face) {
        return state.is(CARPENTER) || state.is(Blocks.CRAFTING_TABLE) || side(state, face, StationKind.WORKBENCH)
                || PerkAction.name(state).contains("carpentry");
    }

    static boolean grinder(BlockState state) {
        return GemcuttingPerks.atWheel(state) || state.is(Blocks.GRINDSTONE);
    }
}
