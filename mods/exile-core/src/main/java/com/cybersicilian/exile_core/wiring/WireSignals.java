package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.SignalLevels;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.panel.InfoPanelBlock;
import com.cybersicilian.exile_core.power.PowerCells;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A colour carries its strongest input without attenuation. Each output face gives the strongest
 * colour allowed out there. Ordinary controls keep the game's direction and power rules. Passive
 * dials need an explicit Extract socket so a machine cannot receive its own reading on that socket.
 */
public final class WireSignals {
    private static final TagKey<Block> DIALS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "signal_dials"));
    private static final WireColour[] COLOURS = WireColour.values();
    private static final Direction[] SIDES = Direction.values();

    private WireSignals() {}

    /** Only public instruments opt in. A comparator method alone can open loot or read a private inventory. */
    static boolean dial(BlockState state, Direction face) {
        if (!state.hasAnalogOutputSignal()) return false;
        if (state.getBlock() instanceof InfoPanelBlock) return state.getValue(InfoPanelBlock.FACING) != face;
        return state.is(DIALS);
    }

    /** A switch's FE supply and a passive dial can both change without a neighbour update. */
    static boolean watch(BlockState state, Direction face, WireMode mode) {
        return mode.extracts() && (state.is(PowerCells.NEEDS_POWER) || mode == WireMode.EXTRACT && dial(state, face));
    }

    /** Repair invalidated walks after chunk changes. Only sample quiet endpoints, staggered over four ticks. */
    static void tick(Level level, WireBundleBlockEntity be) {
        if (((level.getGameTime() + be.getBlockPos().hashCode()) & 3) != 0) return;
        for (WireColour c : COLOURS) {
            if (!be.has(c)) continue;
            var net = be.signalNets[c.ordinal()];
            if (net == null || net.stale() || !net.settled || (be.watched & (1 << c.ordinal())) != 0)
                refresh(level, be, c);
        }
    }

    /** Ordinary source changes, including pulses, settle immediately. */
    public static void update(Level level, BlockPos pos) {
        if (level.isClientSide || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be)
                || !be.isSignal() || be.isRemoved()) return;
        for (WireColour c : COLOURS) if (be.has(c)) refresh(level, be, c);
    }

    /** A change of colour or mode may split the walk or change an output face without changing its level. */
    static void around(Level level, BlockPos pos) {
        update(level, pos);
        for (Direction d : SIDES) update(level, pos.relative(d));
        if (level instanceof ServerLevel server) Actuators.around(server, pos);
    }

    /** An unconnected, loaded input reads zero. Ambiguous colours, a missing neighbouring
     * chunk and a network awaiting its first sample cannot authorize an inverted action. */
    public static java.util.OptionalInt measure(Level level, BlockPos panel, Direction outward) {
        var wire=panel.relative(outward);
        if (level.isClientSide || !level.isLoaded(wire) || !level.shouldTickBlocksAt(wire))
            return java.util.OptionalInt.empty();
        var input=WireGrid.receive(level,panel,outward);
        if (input==null) return java.util.OptionalInt.of(0);
        var net=input.net();
        if (net==null || net.stale() || !net.settled || net.tiles().length>WireGrid.MAX_TILES
                || !(level.getBlockEntity(wire) instanceof WireBundleBlockEntity tile) || tile.isRemoved()
                || !tile.look().toBlock(input.colour(),outward.getOpposite())) return java.util.OptionalInt.empty();
        return java.util.OptionalInt.of(tile.strength(input.colour()));
    }

    public static boolean drives(Level level, BlockPos panel, Direction outward) {
        return measure(level,panel,outward).orElse(0)>0;
    }

    private static void refresh(Level level, WireBundleBlockEntity from, WireColour c) {
        var net = WireGrid.signal(level, from, c);
        if (net.settled && from.inputs.get(c) == input(level, from, c)) return;
        int strongest = 0;
        var tiles = new ArrayList<WireBundleBlockEntity>(net.tiles().length);
        for (long packed : net.tiles()) {
            BlockPos pos = BlockPos.of(packed);
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity tile)
                    || tile.isRemoved() || !tile.isSignal() || !tile.has(c)) continue;
            int sample = input(level, tile, c);
            tile.inputs = tile.inputs.with(c, sample);
            strongest = Math.max(strongest, sample);
            tiles.add(tile);
        }
        if (net.stale()) return;
        net.settled = true;
        // Publish the whole colour before the first neighbour callback can read it or cause another change.
        int strength = strongest;
        tiles.removeIf(tile -> !tile.setStrength(c, strength));
        for (var tile : tiles) {
            if (tile.isRemoved()) continue;
            BlockPos pos = tile.getBlockPos();
            tile.setChanged();
            level.updateNeighborsAt(pos, tile.getBlockState().getBlock());
            if (level instanceof ServerLevel server) Actuators.around(server, pos);
        }
    }

    private static int input(Level level, WireBundleBlockEntity tile, WireColour c) {
        int strongest = 0;
        for (Direction side : SIDES) {
            WireMode mode = tile.mode(c, side);
            if (!mode.extracts()) continue;
            BlockPos pos = tile.getBlockPos().relative(side);
            if (!level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof WireBundleBlock) continue;
            if (state.getBlock() instanceof MachineFrame && !FrameTelemetry.contact(level, pos, side.getOpposite())) continue;
            int value;
            if (mode == WireMode.EXTRACT && dial(state, side.getOpposite())) {
                if (PowerCells.unpowered(state, level, pos)) continue;
                if (state.hasBlockEntity()) {
                    var source = level.getBlockEntity(pos);
                    if (source == null || source.isRemoved()) continue;
                }
                value = state.getAnalogOutputSignal(level, pos);
            } else {
                // Include indirectly powered solids. A physical switch must pass its own supply gate.
                value = state.is(PowerCells.NEEDS_POWER) ? state.getSignal(level, pos, side) : level.getSignal(pos, side);
            }
            if (value >= SignalLevels.FULL) return SignalLevels.FULL;
            strongest = Math.max(strongest, value);
        }
        return strongest;
    }
}
