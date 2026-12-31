package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.multiblock.form.FrameSignals;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import static com.cybersicilian.exile.rules.wiring.SignalValue.Fault.*;

/**
 * Read-only wire views. One aggregate per connected colour per server tick regardless
 * of fan-out. No controller is asked to evaluate a program from inside the wire walk.
 */
public final class SignalCircuit {
    private SignalCircuit() {}
    private static final int CHANNEL_LIMIT=256;
    private static final Map<WireGrid.Net,Snapshot> CACHE=new WeakHashMap<>();
    /** A meter has a stable store and field. Derived values have a distinct source for each face. */
    public record Source(BlockPos store,String field,String channel,SignalValue value) {}
    public record Reading(SignalValue value,int sources,BlockPos first) {}
    public record Network(WireColour colour,long id,Map<String,Reading> signals,SignalValue.Fault fault) {
        public Reading read(String name) {
            if (fault!=NONE) return new Reading(SignalValue.error(fault),0,null);
            var found=signals.get(name);
            return found==null?new Reading(SignalValue.MISSING,0,null):found;
        }
    }

    private record Key(BlockPos pos,String field,String channel) {}
    private static final class Snapshot {
        final long anchor;
        final List<WireGrid.End> ends;
        long sampled=Long.MIN_VALUE;
        Network view;
        Snapshot(WireGrid.Net net) {
            anchor=java.util.Arrays.stream(net.tiles()).min().orElseThrow();
            ends=net.sources.stream().sorted(Comparator.comparingLong((WireGrid.End e)->e.wire().asLong())
                    .thenComparingInt(e->e.side().get3DDataValue())).toList();
        }
        Network collect(Level level,WireColour colour) {
            if (ends.size()>WireGrid.MAX_TILES) return new Network(colour,anchor,Map.of(),LIMIT);
            var readings=new HashMap<String,Reading>();
            var seen=new HashMap<Key,SignalValue>();
            for (var end:ends) {
                if (!level.isLoaded(end.wire()) || !level.isLoaded(end.block())
                        || !(level.getBlockEntity(end.wire()) instanceof WireBundleBlockEntity tile)
                        || !tile.isSignal() || !tile.has(colour) || !tile.mode(colour,end.side()).extracts()) continue;
                var source=FrameSignals.source(level,end.block(),end.side().getOpposite());
                if (source==null) continue;
                var key=new Key(source.store,source.field,source.channel);
                var previous=seen.putIfAbsent(key,source.value);
                if (previous!=null) {
                    if (!previous.equals(source.value)) {
                        var before=readings.get(source.channel);
                        readings.put(source.channel,new Reading(SignalValue.error(CONFLICT),before.sources,before.first));
                    }
                    continue;
                }
                readings.merge(source.channel,new Reading(source.value,1,end.block()),
                        (a,b)->new Reading(a.value.merge(b.value),a.sources+1,a.first));
                if (readings.size()>CHANNEL_LIMIT) return new Network(colour,anchor,Map.of(),LIMIT);
            }
            return new Network(colour,anchor,Map.copyOf(readings),NONE);
        }
    }

    /** A command can outlast a sample for five ticks, but may never outlast its physical wire. */
    public static final class Sample {
        private final WireGrid.Net topology;
        private final Network view;
        private Sample(Level level,WireGrid.Receive input) {
            topology=input==null?null:input.net();
            view=snapshot(level,input);
        }
        public boolean severed() { return topology!=null && topology.stale(); }
        public SignalValue value(String channel) { return view.read(channel).value(); }
    }
    public static Sample sample(Level level,BlockPos pos,Direction face) {
        return new Sample(level,WireGrid.receive(level,pos,face));
    }
    public static Network read(Level level,BlockPos pos,Direction face) {
        return snapshot(level,WireGrid.receive(level,pos,face));
    }
    private static Network snapshot(Level level,WireGrid.Receive input) {
        if (input==null) return new Network(null,0,Map.of(),DISCONNECTED);
        if (input.net()==null) return new Network(null,0,Map.of(),CONFLICT);
        if (input.net().tiles().length>WireGrid.MAX_TILES) return new Network(input.colour(),0,Map.of(),LIMIT);
        var cache=CACHE.computeIfAbsent(input.net(),Snapshot::new);
        if (cache.sampled!=level.getGameTime()) {
            cache.view=cache.collect(level,input.colour());
            cache.sampled=level.getGameTime();
        }
        return cache.view;
    }
}
