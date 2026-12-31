package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Read one connected colour. More than one receiving colour is a wiring conflict.
 * Cache only endpoints per topology, then sample them once per requested server tick. */
public final class ChargeCircuit {
    private ChargeCircuit() {}
    private static final Map<WireGrid.Net,Channel> CHANNELS=new WeakHashMap<>();
    private static final class Channel {
        final List<WireGrid.End> ends;
        long tick=Long.MIN_VALUE;
        ChargeSignal value=ChargeSignal.NONE;
        Channel(List<WireGrid.End> ends) { this.ends=ends; }
    }

    public static ChargeSignal read(Level level,BlockPos at,Direction outward) {
        var wire=at.relative(outward);
        if (level.isClientSide || !level.isLoaded(wire)
                || !(level.getBlockEntity(wire) instanceof WireBundleBlockEntity be) || !be.isSignal()) return ChargeSignal.NONE;
        WireColour colour=null;
        for (var c:WireColour.values()) if (be.has(c) && be.mode(c,outward.getOpposite()).inserts()) {
            if (colour!=null) return ChargeSignal.NONE;
            colour=c;
        }
        if (colour==null) return ChargeSignal.NONE;
        var net=be.signalNets[colour.ordinal()];
        if (net==null || net.stale()) {
            net=WireGrid.walk(level,wire,colour);
            for (long cell:net.tiles()) {
                var pos=BlockPos.of(cell);
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof WireBundleBlockEntity tile
                        && tile.isSignal() && tile.has(colour)) tile.signalNets[colour.ordinal()]=net;
            }
        }
        if (net.tiles().length>WireGrid.MAX_TILES) return ChargeSignal.NONE;
        Channel ch=CHANNELS.computeIfAbsent(net,n->new Channel(n.sources));
        if (ch.tick==level.getGameTime()) return ch.value;
        var stores=new HashMap<BlockPos,ChargeSignal>();
        for (var end:ch.ends) {
            if (!level.isLoaded(end.wire()) || !(level.getBlockEntity(end.wire()) instanceof WireBundleBlockEntity source)
                    || !source.isSignal() || !source.has(colour) || !source.mode(colour,end.side()).extracts()) continue;
            var sample=FrameTelemetry.sample(level,end.block(),end.side().getOpposite());
            if (sample!=null) stores.putIfAbsent(sample.store(),sample.charge());
            if (stores.size()>WireGrid.MAX_TILES) return ChargeSignal.NONE;
        }
        ch.tick=level.getGameTime();
        ch.value=ChargeSignal.NONE;
        for (var value:stores.values()) ch.value=ch.value.plus(value);
        return ch.value;
    }
}
