package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The way back up as a see-through doorway (#48, #291). Where the landing's Ascent gate stands, a one-by-two wall
 * portal facing east shows the Descent chamber beside the dais and walks you through without a loading screen. It
 * needs the same bridge as the floor ({@link SeeThroughPortals}) and the same Keeper seal, since it only exists once
 * the Descent is open. Without the bridge the Ascent stays the click gate; a world that opened its Descent before
 * this gets the doorway when it next loads ({@link #serverStarted}).
 */
public final class AscentDoorway {
    static final String TAG = "exile_frontier:ascent";

    private AscentDoorway() {
    }

    /** Beside the dais, clear of the hole: where the doorway lets you out. */
    static BlockPos arrival(FoundryData town) {
        return town.descentPos().offset(-3, 0, 0);
    }

    /** Opens the doorway where the gate is. False (gate left as it was) when it can't be made. */
    static boolean open(ServerLevel below, BlockPos landing, FoundryData town, SeeThroughPortals portals) {
        BlockPos gate = landing.offset(-2, 0, 0);
        BlockPos out = arrival(town);
        try {
            below.setBlock(gate, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            portals.open(new SeeThroughPortals.Link(below, SeeThroughPortals.Face.wall(
                    new Vec3(gate.getX() + 0.5, gate.getY() + 1.0, gate.getZ() + 0.5), Direction.EAST, 1, 2),
                    Level.OVERWORLD, new Vec3(out.getX() + 0.5, out.getY(), out.getZ() + 0.5),
                    SeeThroughPortals.Turn.NONE, true, false, TAG, List.of(), false));
        } catch (RuntimeException error) {
            ExileFrontier.LOG.error("Couldn't open the Ascent doorway; the gate stays a click", error);
            close(below, landing);
            return false;
        }
        town.setAscentOpen(true);
        return true;
    }

    /** Puts the click gate back. */
    static void close(ServerLevel below, BlockPos landing) {
        below.setBlock(landing.offset(-2, 0, 0), FrontierRegistries.ASCENT_GATE.get().defaultBlockState(),
                Block.UPDATE_ALL);
    }

    /**
     * Migration: an open Descent on a world without the doorway gets it; one that has the doorway but lost the bridge
     * (or whose Descent closed) gets its gate back.
     */
    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        FoundryData town = FoundryData.get(event.getServer());
        ServerLevel below = Below.level(event.getServer());
        BlockPos landing = below == null ? null : town.landingIn(below.dimension());
        if (below == null || landing == null) {
            return;
        }
        var portals = SeeThroughPortals.get();
        if (town.ascentOpen() && (portals.isEmpty() || !town.descentOpen())) {
            close(below, landing);
            town.setAscentOpen(false);
        }
        if (!town.ascentOpen() && town.descentOpen() && portals.isPresent()) {
            open(below, landing, town, portals.get());
        }
    }
}
