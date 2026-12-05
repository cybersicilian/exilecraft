package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlock;
import com.cybersicilian.exile_frontier.wake.SpecimenGlassBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/**
 * What the Wake Hall holds besides its stone: its Caretaker, and its two ancient devices, set either side of the south door as a pair with the wake log and the
 * Resonance panel: the Specimen Glass on the floor across the path from the lectern, and the Reckoning Board in the
 * wall across the door from the panel. A new world gets them with the hall; a world whose hall was built before
 * they existed gets them once on its next start, wherever the spots are still free.
 */
public final class WakeDevices {
    /** Set once the devices are in, so a world is fitted only once (and a player who removes one isn't overruled). */
    static final String FLAG = "wake_hall/devices";
    /** The same for the Caretaker. */
    static final String CARETAKER_FLAG = "wake_hall/caretaker";

    private WakeDevices() {
    }

    /** The glass's spot: the floor block above the hall's floor at y, across the door path from the wake log. */
    static BlockPos glass(int y) {
        return new BlockPos(2, y + 1, FoundryBuilder.WAKE_R - 2);
    }

    /** The board's spot: in the south wall, across the door from the Resonance panel at (-2, y + 2). */
    static BlockPos board(int y) {
        return new BlockPos(2, y + 2, FoundryBuilder.WAKE_R);
    }

    /** Where the Caretaker first stands: the open floor in the hall's south-east corner, off the door path. */
    static BlockPos caretaker(int y) {
        return new BlockPos(FoundryBuilder.WAKE_R - 3, y + 1, FoundryBuilder.WAKE_R - 3);
    }

    /** Places them all, the devices facing into the door path. Called by the builder with the hall's floor height. */
    static void place(ServerLevel level, int y) {
        level.setBlock(glass(y), FrontierRegistries.SPECIMEN_GLASS.get().defaultBlockState()
                .setValue(SpecimenGlassBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
        level.setBlock(board(y), FrontierRegistries.RECKONING_BOARD.get().defaultBlockState()
                .setValue(ReckoningBoardBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
        CaretakerEntity.seat(level, caretaker(y));
    }

    /** Fits an older world's hall once with what it was built before. */
    static void retrofit(MinecraftServer server, FoundryData town) {
        if (!town.foundryBuilt()) {
            return;
        }
        CryoData cryo = CryoData.get(server);
        if (cryo.pods().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        int y = cryo.pods().get(0).at().getY() - 1; // a pod's sleeper stands one above the hall floor
        if (!town.hasFlag(FLAG)) {
            devices(level, y);
            town.setFlag(FLAG);
            ExileFrontier.LOG.info("Fitted the Wake Hall with the Specimen Glass and the Reckoning Board");
        }
        if (!town.hasFlag(CARETAKER_FLAG)) {
            level.getChunk(caretaker(y));
            CaretakerEntity.seat(level, caretaker(y));
            town.setFlag(CARETAKER_FLAG);
            ExileFrontier.LOG.info("The Wake Hall has its Caretaker");
        }
    }

    /** The glass only on open floor, the board only into the wall. */
    private static void devices(ServerLevel level, int y) {
        BlockPos glass = glass(y);
        BlockPos board = board(y);
        level.getChunk(glass); // both sit in the center chunk: load it, as the first build did
        if (level.getBlockState(glass).isAir()) {
            level.setBlock(glass, FrontierRegistries.SPECIMEN_GLASS.get().defaultBlockState()
                    .setValue(SpecimenGlassBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        }
        if (level.getBlockState(board).isSolidRender(level, board)) { // still the hall's wall, not a hole or a door
            level.setBlock(board, FrontierRegistries.RECKONING_BOARD.get().defaultBlockState()
                    .setValue(ReckoningBoardBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        }
    }

    /** Marks a freshly built hall as fitted. */
    static void built(FoundryData town) {
        town.setFlag(FLAG);
        town.setFlag(CARETAKER_FLAG);
    }
}
