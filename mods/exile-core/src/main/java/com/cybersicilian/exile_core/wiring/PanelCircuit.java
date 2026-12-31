package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks;
import com.cybersicilian.exile_core.multiblock.panel.DisplaySources;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Public data shares the signal cable and its topology, never its lit bit or relay state.
 * WireGrid invalidates the net on disconnect, repaint, direction change or chunk exit. */
public final class PanelCircuit {
    private PanelCircuit() {}
    private record Poll(long tick, DisplayLinks.Input input) {}
    private static final Map<WireGrid.Net, Poll> LAST = new WeakHashMap<>();

    public static DisplayLinks poll(ServerLevel level, Iterable<BlockPos> receivers, Direction front) {
        var bus = new DisplayLinks();
        for (var cell : receivers) for (var side : Direction.values()) {
            if (side == front) continue;
            var at = cell.relative(side);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof WireBundleBlockEntity tile)
                    || tile.isRemoved() || !tile.isSignal()) continue;
            var toward = side.getOpposite();
            for (var c : WireColour.values()) {
                if (!tile.has(c) || !tile.mode(c, toward).inserts() || !tile.look().toBlock(c, toward)) continue;
                var net = WireGrid.signal(level, tile, c);
                var last = LAST.get(net);
                if (last == null || last.tick != level.getGameTime()) {
                    last = new Poll(level.getGameTime(), sample(level, net, c));
                    LAST.put(net, last);
                }
                bus.accept(c, last.input);
            }
        }
        return bus;
    }

    private static DisplayLinks.Input sample(ServerLevel level, WireGrid.Net net, WireColour c) {
        var input = new DisplayLinks.Input();
        if (net.stale() || net.tiles().length > WireGrid.MAX_TILES) {
            input.truncate();
            return input;
        }
        for (var end : net.sources) {
            if (!level.isLoaded(end.wire()) || !(level.getBlockEntity(end.wire()) instanceof WireBundleBlockEntity wire)
                    || wire.isRemoved() || !wire.isSignal() || !wire.has(c) || !wire.mode(c, end.side()).extracts()
                    || !wire.look().toBlock(c, end.side())) continue;
            input.offer(DisplaySources.read(level, end.block(), end.side().getOpposite()));
            if (input.conflict()) break;
        }
        return input;
    }
}
