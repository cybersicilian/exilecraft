package com.cybersicilian.exile_core.gametest;

import com.cybersicilian.exile.rules.CleanRoom.Spec;
import com.cybersicilian.exile_core.world.CleanRooms;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Rooms for GameTests that read the room scanner (#450, #2972, #3038): a 5x5x5 box from {@code o} (absolute), 3x3x3
 * inside, with one two-high iron door in its north wall at {@code o + (2, 1, 0)}. The machine under test goes at
 * {@link #MACHINE}. {@link #clear} takes the box down again.
 */
public final class TestRooms {
    /** Where the machine under test stands, from the box's corner: the middle of the floor. */
    public static final BlockPos MACHINE = new BlockPos(2, 1, 2);
    /** Shell blocks for a clean room, tried in order: the first the clean room data calls clean is used. */
    private static final List<Block> CLEAN_SHELLS = List.of(Blocks.IRON_BLOCK, Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE);

    private TestRooms() {}

    /** A stone box: sealed, but not clean (no air filter, stone walls). */
    public static void stoneBox(ServerLevel level, BlockPos o) {
        box(level, o, Blocks.STONE.defaultBlockState());
    }

    /**
     * A box the clean room data ({@link CleanRooms#spec}) calls clean: a clean shell, one air filter built into the
     * roof (one per {@code volume_per_filter} open blocks; the box's 27 are under the shipped 64) and the one door.
     * Built from the data, not hard-coded, so it follows a change to the material lists.
     *
     * @return empty when built; otherwise why this run can't build one (no block for a filter material is loaded,
     *         Create's encased fan in the shipped data, or none of {@link #CLEAN_SHELLS} is clean)
     */
    public static Optional<String> cleanBox(ServerLevel level, BlockPos o) {
        Spec spec = CleanRooms.INSTANCE.spec();
        Optional<Block> shell = CLEAN_SHELLS.stream()
                .filter(b -> spec.isClean(BuiltInRegistries.BLOCK.getKey(b).getPath())).findFirst();
        if (shell.isEmpty()) return Optional.of("none of " + CLEAN_SHELLS + " is a clean material in " + spec.cleanMaterials());
        Optional<Block> filter = BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(e -> spec.isFilter(e.getKey().location().getPath()))
                .sorted((a, b) -> a.getKey().location().compareTo(b.getKey().location()))
                .map(e -> e.getValue()).findFirst();
        if (filter.isEmpty()) return Optional.of("no block for a filter material " + spec.filterMaterials() + " is loaded");
        box(level, o, shell.get().defaultBlockState());
        level.setBlock(o.offset(2, 4, 2), filter.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        return Optional.empty();
    }

    /** Takes the box (and whatever stands in it) down to air. */
    public static void clear(ServerLevel level, BlockPos o) {
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) level.removeBlock(p, false);
    }

    private static void box(ServerLevel level, BlockPos o, BlockState wall) {
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) {
            boolean shell = p.getX() == o.getX() || p.getX() == o.getX() + 4 || p.getY() == o.getY() || p.getY() == o.getY() + 4
                    || p.getZ() == o.getZ() || p.getZ() == o.getZ() + 4;
            level.setBlock(p, shell ? wall : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos door = o.offset(2, 1, 0);
        level.setBlock(door, Blocks.IRON_DOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(door.above(), Blocks.IRON_DOOR.defaultBlockState()
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }
}
