package com.cybersicilian.exile_core.gametest;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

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

    /** Place the controller first, then the pattern cells in unrotated order. */
    public static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell cell : pattern.cells(0)) {
            level.setBlockAndUpdate(controller.offset(cell.dx(), cell.dy(), cell.dz()), state(pattern.keys().get(cell.key())));
        }
    }

    private static Optional<Block> block(List<BlockMatcher> matchers) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(matchers.get(0).value()));
    }

    private static BlockState state(List<BlockMatcher> matchers) {
        if (isOpen(matchers)) return Blocks.AIR.defaultBlockState();
        return block(matchers).orElse(Blocks.AIR).defaultBlockState();
    }
}
