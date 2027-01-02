package com.cybersicilian.exile_core.multiblock.form;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Track loaded, fitted assemblies only. A factory with six hatches has one
 * observer, never six tickers. Never hold a controller or a chunk open. */
final class NativeWork {
    private NativeWork() {}
    private static final Map<ServerLevel,Map<BlockPos,Station>> ACTIVE=new WeakHashMap<>();

    static void forget(FormedPartBlockEntity part) {
        if (!part.nativeDesign().isEmpty()) forget(part,part.masterPos().subtract(part.getBlockPos()));
    }

    static void forget(FormedPartBlockEntity part,BlockPos offset) {
        if (!(part.getLevel() instanceof ServerLevel level)) return;
        var sites=ACTIVE.get(level);
        if (sites==null) return;
        var root=part.getBlockPos().offset(offset);
        var station=sites.get(root);
        if (station!=null && station.members.remove(part.getBlockPos()) && station.members.isEmpty()) sites.remove(root);
    }

    static void changed(FormedPartBlockEntity part) {
        if (ServicePosts.is(part)) { forget(part); return; }
        if (part.nativeDesign().isEmpty() || !(part.getLevel() instanceof ServerLevel level)) return;
        if (part.isRemoved() || !part.fitted() || !MachineFrame.staged(part.getBlockState())) {
            forget(part);
            return;
        }
        ACTIVE.computeIfAbsent(level,k->new HashMap<>()).computeIfAbsent(part.masterPos(),k->new Station())
                .members.add(part.getBlockPos().immutable());
    }

    /** The complete fitted set, including hatches that have no upgrade on the same block. */
    static java.util.Set<BlockPos> stationMembers(ServerLevel level,BlockPos root) {
        var stations=ACTIVE.get(level);
        var station=stations==null?null:stations.get(root);
        return station==null?java.util.Set.of():java.util.Collections.unmodifiableSet(station.members);
    }

    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var sites=ACTIVE.get(level);
        if (sites!=null) sites.forEach((root,station)->station.sample(level,root));
    }

    private record Layout(String design,BlockPos anchor,NativeWindow.Port from,NativeWindow.Port to,NativeWindow.Port bay) {}

    private static final class Station {
        final TreeSet<BlockPos> members=new TreeSet<>();
        private Layout last;
        private NativeProbe.Reading prior;
        private CompoundTag description;
        private long released=-1;

        private void retire(ServerLevel level) {
            if (last!=null && level.hasChunkAt(last.anchor())
                    && level.getBlockEntity(last.anchor()) instanceof FormedPartBlockEntity part && part.nativeWindow()!=null)
                part.nativeWindow().apply(part,null,0);
            last=null;
            prior=null;
            description=null;
            released=-1;
        }

        void sample(ServerLevel level,BlockPos root) {
            if (!level.hasChunkAt(root) || level.getBlockEntity(root)==null) {
                retire(level);
                return;
            }
            var owner=level.getBlockEntity(root);
            var ports=new EnumMap<Role,NativeWindow.Port>(Role.class);
            NativeFrames.Layout design=null;
            for (var at:members) {
                if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                        || part.isRemoved() || !part.masterPos().equals(root) || !part.fitted()) continue;
                if (design==null) {
                    design=NativeFrames.get(part.nativeDesign());
                    if (design==null || !design.owner(owner) || !design.fits(level,root)) {
                        retire(level);
                        return;
                    }
                }
                var delta=at.subtract(root);
                for (var face:part.rack().faces()) {
                    var role=part.rack().role(face);
                    if (!ports.containsKey(role) && design.allows(delta,face,role))
                        ports.put(role,new NativeWindow.Port(delta,face));
                }
            }
            if (design==null || ports.isEmpty()) {
                retire(level);
                return;
            }
            var spec=design.drawing().work();
            boolean wet=spec.fluids()>=0 && !"oritech".equals(spec.slots());
            var in=ports.getOrDefault(wet?Role.FLUID:Role.INPUT,ports.get(wet?Role.INPUT:Role.FLUID));
            var out=ports.getOrDefault(wet?Role.DRAIN:Role.OUTPUT,ports.get(wet?Role.OUTPUT:Role.DRAIN));
            var pivot=ports.getOrDefault(Role.PANEL,in!=null?in:out!=null?out:ports.values().iterator().next());
            var at=root.offset(pivot.offset());
            if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)) { retire(level);return; }
            var layout=new Layout(design.key(),at,in,out,design.bay(level,root));
            if (!Objects.equals(layout,last)) retire(level);
            var reading=NativeProbe.sample(level,owner,design.drawing(),in!=null?in.side():pivot.side());
            if (reading==null) { retire(level);return; }
            if (prior!=null && Float.isFinite(reading.phase()) && reading.phase()>prior.phase())
                RackGrid.operated(level,root);
            if (prior==null || !reading.inputs().same(prior.inputs()) || !reading.outputs().same(prior.outputs())) {
                if (prior!=null && reading.outputs().gained(prior.outputs())) {
                    released=level.getGameTime();
                    if (prior.phase()>reading.phase() && spec.slots().equals("procesado"))
                        com.cybersicilian.exile_core.progress.OperatorCredit.completed(owner);
                }
                description=NativeWindow.pack(level.registryAccess(),spec.action(),in,out,layout.bay(),
                        reading.inputs().batch(),reading.outputs().batch(),released);
            }
            last=layout;
            prior=reading;
            part.window().apply(part,description,reading.phase());
        }
    }
}
