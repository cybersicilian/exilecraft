package com.cybersicilian.exile_core.gametest;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The literal fixture layout used by machine GameTests. Actual multiblock matching happens during formation. */
public final class TestMultiblocks {
    private TestMultiblocks() {}

    /** Whether the fixture's first block choice for every solid key is available. */
    public static boolean canBuild(MultiblockPattern pattern) {
        return pattern.keys().values().stream().allMatch(ms -> ms.isEmpty() || isOpen(ms) || block(ms).isPresent());
    }

    /** Air and unconstrained cells are left open in the fixture. */
    public static boolean isOpen(List<BlockMatcher> matchers) {
        for (BlockMatcher matcher : matchers) {
            if (matcher.kind() == BlockMatcher.Kind.AIR || matcher.kind() == BlockMatcher.Kind.ANY) return true;
        }
        return false;
    }

    /**
     * Place the controller first, then the pattern cells in unrotated order. A cell whose first choice is a door is
     * hung last, as a door: the cell over another door cell takes the upper half, and neither half is told of its
     * neighbours, so a two-cell doorway holds one whole door (a lone half placed with updates pops off).
     */
    public static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        Map<BlockPos, BlockState> doors = new LinkedHashMap<>();
        for (MultiblockPattern.Cell cell : pattern.cells(0)) {
            BlockPos at = controller.offset(cell.dx(), cell.dy(), cell.dz());
            BlockState state = state(pattern.keys().get(cell.key()));
            if (state.getBlock() instanceof DoorBlock) doors.put(at, state);
            else level.setBlockAndUpdate(at, state);
        }
        doors.forEach((at, state) -> level.setBlock(at, state.setValue(DoorBlock.HALF,
                doors.containsKey(at.below()) ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS));
    }

    private static Optional<Block> block(List<BlockMatcher> matchers) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(matchers.get(0).value()));
    }

    private static BlockState state(List<BlockMatcher> matchers) {
        if (isOpen(matchers)) return Blocks.AIR.defaultBlockState();
        return block(matchers).orElse(Blocks.AIR).defaultBlockState();
    }
}
