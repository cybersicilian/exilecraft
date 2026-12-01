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
 * The Wake Hall's two ancient devices, set either side of the south door as a pair with the wake log and the
 * Resonance panel: the Specimen Glass on the floor across the path from the lectern, and the Reckoning Board in the
 * wall across the door from the panel. A new world gets them with the hall; a world whose hall was built before
 * they existed gets them once on its next start, wherever the spots are still free.
 */
public final class WakeDevices {
    /** Set once the devices are in, so a world is fitted only once (and a player who removes one isn't overruled). */
    static final String FLAG = "wake_hall/devices";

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

    /** Places both, facing into the hall's door path. Called by the builder with the hall's floor height. */
    static void place(ServerLevel level, int y) {
        level.setBlock(glass(y), FrontierRegistries.SPECIMEN_GLASS.get().defaultBlockState()
                .setValue(SpecimenGlassBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
        level.setBlock(board(y), FrontierRegistries.RECKONING_BOARD.get().defaultBlockState()
                .setValue(ReckoningBoardBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
    }

    /** Fits an older world's hall once: the glass only on open floor, the board only into the wall. */
    static void retrofit(MinecraftServer server, FoundryData town) {
        if (!town.foundryBuilt() || town.hasFlag(FLAG)) {
            return;
        }
        CryoData cryo = CryoData.get(server);
        if (cryo.pods().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        int y = cryo.pods().get(0).at().getY() - 1; // a pod's sleeper stands one above the hall floor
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
        town.setFlag(FLAG);
        ExileFrontier.LOG.info("Fitted the Wake Hall with the Specimen Glass and the Reckoning Board");
    }

    /** Marks a freshly built hall as fitted. */
    static void built(FoundryData town) {
        town.setFlag(FLAG);
    }
}
