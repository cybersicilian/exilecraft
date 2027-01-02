package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree;
import com.cybersicilian.exile_core.ExileCore;
import static com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.*;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Server-side per-dimension index. Only loaded block entities register. There is no
 * persistent grant of work or capacity, and a disabled branch stops before the next
 * dispatch even if recalculating a large component takes several ticks. */
@EventBusSubscriber(modid=ExileCore.MODID)
public final class RackGrid {
    private RackGrid() {}
    private static final Map<ServerLevel,Grid> LEVELS=new WeakHashMap<>();
    private static final int ROUTE_STEPS=2048, CHECKS=64;
    static Point point(BlockPos p) { return new Point(p.getX(),p.getY(),p.getZ()); }
    static BlockPos pos(Point p) { return new BlockPos(p.x(),p.y(),p.z()); }
    static Direction side(Address a) { return Direction.from3DDataValue(a.side()); }
    static Address address(BlockPos p,Direction side) { return new Address(point(p),side.get3DDataValue()); }
    private static Grid grid(ServerLevel level) { return LEVELS.computeIfAbsent(level,Grid::new); }

    private static final class Grid implements Gate<FrameTool> {
        final WeakReference<ServerLevel> level;
        final RackTree<FrameTool> tree=new RackTree<>(this);
        final RackFootprint extents=new RackFootprint();
        final RackLights lights=new RackLights();
        final DrivePulses pulses=new DrivePulses();
        @Override public void settled(Circuit<FrameTool> result,java.util.Iterator<Point> contacts) {
            lights.mapped(result,contacts);
        }
        final Map<BlockPos,Station> stations=new HashMap<>();
        final Map<BlockPos,BlockPos> owners=new HashMap<>();
        final Map<Long,Set<BlockPos>> mounts=new HashMap<>();
        final Map<Long,Set<BlockPos>> lines=new HashMap<>();
        final LinkedHashSet<BlockPos> changed=new LinkedHashSet<>();
        final Map<Address,Meter> meters=new HashMap<>();
        final LinkedHashSet<Point> motion=new LinkedHashSet<>();
        final LinkedHashSet<BlockPos> deadlines=new LinkedHashSet<>();
        final LinkedHashSet<BlockPos> surveys=new LinkedHashSet<>();
        @Override public int bank(Tool<FrameTool> tool) { return tool.value().bank(tool.priority()); }
        Grid(ServerLevel level) { this.level=new WeakReference<>(level); }

        @Override public Fault check(Point owner,Address face,Tool<FrameTool> tool) {
            var world=level.get();
            if (world==null) return Fault.UNLOADED;
            extents.survey(world,pos(owner),face,tool.value());
            return RackFit.check(world,pos(owner),pos(face.at()),side(face),tool.value());
        }
        @Override public boolean bind(Point owner,Point rack) {
            var world=level.get();
            var at=pos(rack);
            return world!=null && world.hasChunkAt(at) && world.hasChunkAt(pos(owner))
                    && world.getBlockEntity(at) instanceof FormedPartBlockEntity member && member.fitted()
                    && member.rack().bind(world,pos(owner));
        }
        void drop(BlockPos at) {
            var host=owners.remove(at);
            var station=stations.get(host);
            if (station==null) return;
            station.members.remove(at);
            if (station.members.isEmpty()) {
                stations.remove(host);
                pulses.forget(host);
            }
        }
        void remember(BlockPos at) {
            mounts.computeIfAbsent(ChunkPos.asLong(at),k->new LinkedHashSet<>()).add(at);
        }
        void forget(BlockPos at) {
            drop(at);
            changed.remove(at);
            lights.forget(at);
            var chunk=ChunkPos.asLong(at);
            var occupants=mounts.get(chunk);
            if (occupants!=null && occupants.remove(at) && occupants.isEmpty()) mounts.remove(chunk);
            var line=lines.get(chunk);
            if (line!=null && line.remove(at) && line.isEmpty()) lines.remove(chunk);
            tree.forget(point(at));
            for (var side:Direction.Plane.HORIZONTAL) {
                meters.remove(address(at,side));
                extents.remove(address(at,side));
            }
        }
    }
    private static final class Station {
        final Set<BlockPos> members=new TreeSet<>();
        RackSeats seats;
        long lastSupply=Long.MIN_VALUE;
        int cursor;
        int supplyWindow(long now,int size) {
            if (lastSupply!=now) {
                if (lastSupply!=Long.MIN_VALUE) cursor=(cursor+Math.min(size,4))%size;
                lastSupply=now;
            }
            return cursor%size;
        }
    }
    private static Tool<FrameTool> tool(FaceRack rack,Direction side,FrameTool tool) {
        return new Tool<>(side.get3DDataValue(),tool.grade().ordinal(),rack.priority(side),rack.enabled(side),tool);
    }
    static void changed(FormedPartBlockEntity part) {
        if (!(part.getLevel() instanceof ServerLevel level)) return;
        var at=part.getBlockPos();
        if (part.isRemoved() || !part.fitted() || part.rack().faces().stream().noneMatch(
                d->part.rack().module(d) instanceof FrameTool)) {
            forget(part);
            return;
        }
        var g=grid(level);
        var rack=part.rack();
        var bracket=rack.bracket();
        var contacts=new ArrayList<Connector>(4);
        var stock=new ArrayList<Tool<FrameTool>>(3);
        int sides=ALL;
        for (var side:Direction.Plane.HORIZONTAL) {
            var module=rack.module(side);
            if (module==null) continue;
            if (module instanceof FrameTool item && item.connector())
                contacts.add(new Connector(side.get3DDataValue(),item.grade().ordinal()));
            else {
                sides&=~(1<<side.get3DDataValue());
                if (module instanceof FrameTool item && !item.rack()) stock.add(tool(rack,side,item));
            }
        }
        g.remember(at);
        if (rack.annex()) {
            g.drop(at);
            if (bracket==null) g.tree.forget(point(at));
            else g.tree.put(point(at),Cell.rack(rack.binding()==null?null:point(rack.binding()),
                    bracket.grade().ordinal(),sides,contacts,stock));
        } else {
            var owner=part.masterPos().immutable();
            if (!owner.equals(g.owners.get(at))) {
                g.drop(at);
                g.owners.put(at,owner);
                g.stations.computeIfAbsent(owner,k->new Station()).members.add(at);
            }
            g.lights.local(at);
            for (var side:Direction.Plane.HORIZONTAL) {
                var face=address(at,side);
                if (rack.module(side) instanceof FrameTool partTool && (partTool.spec.yard() || partTool.spec.bay()))
                    g.extents.survey(level,owner,face,partTool);
                else g.extents.remove(face);
            }
            if (contacts.isEmpty() || owner.equals(at)) g.tree.forget(point(at));
            else g.tree.put(point(at),Cell.root(point(owner),contacts));
        }
        for (var d:Direction.values()) UpgradeLine.refresh(level,at.relative(d));
    }
    static void forget(FormedPartBlockEntity part) {
        if (part.getLevel() instanceof ServerLevel level) remove(level,part.getBlockPos());
    }
    static void remove(ServerLevel level,BlockPos at) {
        var g=LEVELS.get(level);
        if (g!=null) g.forget(at);
    }

    static void line(ServerLevel level,BlockPos at,UpgradeLine block) {
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof UpgradeLine.LineEntity line)
                || line.isRemoved()) return;
        var g=grid(level);
        g.lines.computeIfAbsent(ChunkPos.asLong(at),k->new LinkedHashSet<>()).add(at);
        int age=block.grade.ordinal();
        var below=at.below();
        boolean supported=age>0 || level.hasChunkAt(below)
                && level.getBlockState(below).isFaceSturdy(level,below,Direction.UP);
        g.tree.put(point(at),block.distributor?Cell.distributor(age):Cell.line(age,supported));
    }

    /** Immediate withdrawal on local edits. Defer reading neighbours until placement
     * is complete. The queue contains positions, never references to chunks. */
    @SubscribeEvent public static void notify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var g=LEVELS.get(level);
        if (g==null) return;
        g.extents.touched(event.getPos(),node->{
            g.tree.refresh(node);
            g.lights.local(pos(node));
        });
        for (var d:event.getNotifiedSides()) {
            var at=event.getPos().relative(d);
            var mounted=g.mounts.get(ChunkPos.asLong(at));
            if (mounted==null || !mounted.contains(at)) continue;
            if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof FormedPartBlockEntity part
                    && part.fitted() && part.rack().module(d.getOpposite()) instanceof FrameTool item
                    && !item.rack() && !item.connector()) {
                g.tree.refresh(point(at));
                g.changed.add(at);
            }
        }
    }
    /** Admission and primitive support can depend on blocks in an adjacent chunk.
     * Withdraw cached circuits synchronously at the boundary, then reread loaded
     * hardware on the tick after the chunk transition has completed. */
    private static void boundary(Grid g,ChunkPos chunk) {
        g.extents.boundary(chunk,node->{
            g.tree.refresh(node);
            g.changed.add(pos(node));
        });
        for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++) {
            long key=ChunkPos.asLong(chunk.x+x,chunk.z+z);
            var local=g.mounts.get(key);
            if (local!=null) for (var at:local) {
                g.tree.refresh(point(at));
                g.changed.add(at);
            }
            var lines=g.lines.get(key);
            if (lines!=null) for (var at:lines) {
                g.tree.forget(point(at));
                g.changed.add(at);
            }
        }
    }
    @SubscribeEvent public static void reload(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        if (event.getPlayer()!=null) return;
        for (var level:event.getPlayerList().getServer().getAllLevels()) {
            var g=LEVELS.get(level);
            if (g!=null) for (var chunk:g.mounts.values()) for (var at:chunk) g.tree.refresh(point(at));
        }
    }

    @SubscribeEvent public static void load(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var g=LEVELS.get(level);
        if (g!=null) boundary(g,event.getChunk().getPos());
    }
    @SubscribeEvent public static void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var g=LEVELS.get(level);
        if (g==null) return;
        var chunk=event.getChunk().getPos();
        boundary(g,chunk);
        long key=ChunkPos.asLong(chunk.x,chunk.z);
        var mounted=g.mounts.get(key);
        if (mounted!=null) for (var at:List.copyOf(mounted)) g.forget(at);
        var lines=g.lines.get(key);
        if (lines!=null) for (var at:List.copyOf(lines)) g.forget(at);
    }
    static void operated(ServerLevel level,BlockPos host) {
        var g=LEVELS.get(level);
        if (g!=null && g.stations.containsKey(host)) g.pulses.signal(host,level.getGameTime());
    }

    static void schedule(FormedMasterBlockEntity master) {
        if (master.level() instanceof ServerLevel level) grid(level).deadlines.add(master.controllerPos().immutable());
    }
    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var g=LEVELS.get(level);
        if (g==null) return;
        for (int i=0;i<CHECKS && !g.changed.isEmpty();i++) {
            var at=g.changed.removeFirst();
            if (!level.hasChunkAt(at)) continue;
            g.tree.refresh(point(at));
            if (level.getBlockEntity(at) instanceof FormedPartBlockEntity part) changed(part);
            else if (level.getBlockState(at).getBlock() instanceof UpgradeLine) UpgradeLine.refresh(level,at);
            else g.forget(at);
        }
        g.tree.advance(ROUTE_STEPS);
        g.lights.advance(level,CHECKS);
        g.pulses.advance(level,CHECKS);
        int windows=Math.min(4,g.surveys.size());
        for (int i=0;i<windows;i++) {
            var root=g.surveys.removeFirst();
            var station=g.stations.get(root);
            if (station==null || station.seats==null || !level.hasChunkAt(root)) continue;
            if (station.seats.advance(level,root,8)) g.surveys.add(root);
        }
        int work=192, loops=Math.min(16,g.deadlines.size());
        for (int i=0;i<loops && work>0;i++) {
            var owner=g.deadlines.removeFirst();
            if (!level.hasChunkAt(owner) || !level.shouldTickBlocksAt(owner)
                    || !(level.getBlockEntity(owner) instanceof FormedMasterBlockEntity master)
                    || master.isRemoved() || master.unforming() || master.knownLayout().isEmpty()) continue;
            int share=Math.max(1,work/(loops-i));
            if (OrderBook.workHeads(master,share)) g.deadlines.add(owner);
            work-=share;
        }
        for (int i=0;i<CHECKS && !g.motion.isEmpty();i++) {
            Point at=g.motion.removeFirst();
            var c=g.tree.get(at);
            var path=c==null?null:c.path(at);
            if (path==null || path.previous()==null) continue;
            var p=pos(at);
            if (!level.hasChunkAt(p)) continue;
            if (level.getBlockState(p).getBlock() instanceof UpgradeLine line)
                level.blockEvent(p,line,UpgradeLine.LineEntity.RUN,0);
            g.motion.add(path.previous());
        }
    }

    /** Direct stock is proportional only to fitted faces of this one machine. Remote
     * directories are referenced, never copied or walked for a normal work tick. */
    static final class View {
        final List<Row<FrameTool>> direct=new ArrayList<>();
        final Set<Circuit<FrameTool>> circuits=new LinkedHashSet<>();
        final List<Problem> faults=new ArrayList<>();
        final List<Address> connectors=new ArrayList<>();
        long capacity() { return circuits.stream().mapToLong(Circuit::slots).sum(); }
        long used() { return circuits.stream().mapToLong(Circuit::used).sum(); }
        int count(int bank) {
            int total=0;
            for (var row:direct) if (row.online() && row.tool().value().bank(row.tool().priority())==bank) total++;
            for (var c:circuits) total+=c.bank(bank).size();
            return total;
        }
        Row<FrameTool> worker(int priority,int index) { return selected(1+priority,index); }
        Row<FrameTool> selected(int bank,int index) {
            if (index<0) return null;
            for (var row:direct) if (row.online() && row.tool().value().bank(row.tool().priority())==bank && index--==0) return row;
            for (var c:circuits) {
                var active=c.bank(bank);
                if (index<active.size()) return active.get(index);
                index-=active.size();
            }
            return null;
        }
        int size() {
            int size=direct.size();
            for (var c:circuits) size+=c.rows().size();
            return size;
        }
        Row<FrameTool> row(int index) {
            if (index<0) return null;
            if (index<direct.size()) return direct.get(index);
            index-=direct.size();
            for (var c:circuits) {
                var rows=c.rows();
                if (index<rows.size()) return rows.get(index);
                index-=rows.size();
            }
            return null;
        }
        Row<FrameTool> find(Address key) {
            for (var r:direct) if (r.face().equals(key)) return r;
            for (var c:circuits) if (c.row(key)!=null) return c.row(key);
            return null;
        }
        Problem problem() {
            if (!faults.isEmpty()) return faults.getFirst();
            for (var c:circuits) if (!c.problems().isEmpty()) return c.problems().getFirst();
            return null;
        }
    }

    /** A remote face is bound through its live circuit. A local one is bound by its physical master. */
    static boolean attached(ServerLevel level,BlockPos root,FormedPartBlockEntity part,Row<FrameTool> row) {
        var face=row.face();
        if (part.getLevel()!=level || part.isRemoved() || !part.fitted() || !row.online()
                || !part.rack().enabled(side(face)) || part.rack().module(side(face))!=row.tool().value()) return false;
        if (!part.rack().annex()) return root.equals(part.masterPos()) && RackFit.attached(level,part,side(face));
        var g=LEVELS.get(level);
        var circuit=g==null?null:g.tree.get(face.at());
        return circuit!=null && point(root).equals(circuit.owner()) && root.equals(part.rack().binding())
                && part.rack().bracket()!=null && row.equals(circuit.row(face));
    }

    /** Select one live instrument by priority. No scan of a remote annex. */
    static Row<FrameTool> firstService(ServerLevel level,BlockPos root,int bank) {
        var v=view(level,root);
        Row<FrameTool> selected=null;
        for (var row:v.direct) {
            if (!row.online() || row.tool().value().bank(row.tool().priority())!=bank) continue;
            selected=prefer(selected,row);
        }
        for (var circuit:v.circuits) {
            var rows=circuit.bank(bank);
            if (!rows.isEmpty()) selected=prefer(selected,rows.getFirst());
        }
        if (selected==null) return null;
        var at=pos(selected.face().at());
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || !attached(level,root,part,selected)
                || RackFit.check(level,root,at,side(selected.face()),selected.tool().value())!=Fault.NONE) return null;
        return selected;
    }
    private static Row<FrameTool> prefer(Row<FrameTool> a,Row<FrameTool> b) {
        if (a==null) return b;
        int priority=Integer.compare(a.tool().priority(),b.tool().priority());
        return priority<0 || priority==0 && a.face().compareTo(b.face())>0 ? b : a;
    }

    /** Distinct, enabled physical tools in the host's authored workshop, including contiguous extensions. */
    public static Set<BlockPos> workCells(FormedMachine machine,String assembly,String key) {
        if (!(machine.level() instanceof ServerLevel level)) return Set.of();
        var family=RackFit.family(machine);
        var owner=machine.controllerPos();
        var v=view(level,owner);
        var direct=new LinkedHashSet<BlockPos>();
        for (var row:v.direct) RackSeats.add(direct,level,owner,family,assembly,key,row);
        var g=LEVELS.get(level);
        var station=g==null?null:g.stations.get(owner);
        if (station==null || v.circuits.isEmpty()) {
            if (station!=null) station.seats=null;
            return Set.copyOf(direct);
        }
        var survey=station.seats;
        if (survey==null || !survey.matches(v,direct,family,assembly,key)) {
            station.seats=survey=new RackSeats(v,direct,family,assembly,key);
            g.surveys.add(owner);
        }
        return survey.current();
    }

    /** Live tank mouths. The face limit belongs to this paid coupling.
     * Recomputed on every pull; no cached grant and no chunk loads. */
    public record LeachInlet(BlockPos tank, Direction side, int limit) {}
    public static List<LeachInlet> leachInlets(FormedMachine machine) {
        if (!(machine.level() instanceof ServerLevel level)) return List.of();
        var family = RackFit.family(machine);
        if (!family.equals(net.minecraft.resources.ResourceLocation.parse("exile_core:dissolving_plant"))) return List.of();
        var mouths = new LinkedHashSet<LeachInlet>();
        var v = view(level, machine.controllerPos());
        int count=v.count(FrameTool.LEACH);
        if (count==0) return List.of();
        var station=grid(level).stations.get(machine.controllerPos());
        if (station==null) return List.of();
        // Sample a rotating window, fixed throughout the quote, debit and callbacks of this tick.
        int start=station.supplyWindow(level.getGameTime(),count);
        for (int i=0;i<Math.min(4,count);i++) {
            var row=v.selected(FrameTool.LEACH,(start+i)%count);
            if (row == null || !row.online()) continue;
            var tool = row.tool().value();
            if (!tool.spec.yard() || !"condenser".equals(tool.spec.rule())) continue;
            var at = pos(row.face().at());
            var side = side(row.face());
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || part.isRemoved() || !part.fitted() || !part.rack().enabled(side)
                    || part.rack().module(side) != tool || !attached(level,machine.controllerPos(),part,row)
                    || RackFit.check(level, machine.controllerPos(), at, side, tool) != Fault.NONE) continue;
            var cells = com.cybersicilian.exile_core.multiblock.service.ServiceYards.completeAtFace(
                    level, machine.controllerPos(), family, at, side, "condenser");
            var link = new com.cybersicilian.exile_core.multiblock.service.ServiceLink(at.relative(side),
                    machine.controllerPos(), side, family);
            for (var pump : cells) if (pump.key().equals("G")) {
                var pumpPos = pump.at(link);
                if (!level.hasChunkAt(pumpPos) || !net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getKey(level.getBlockState(pumpPos).getBlock()).toString().equals("create:mechanical_pump")) continue;
                for (var tank : cells) if (tank.key().equals("E")) {
                    var tankPos = tank.at(link);
                    for (var d : Direction.values()) if (tankPos.relative(d).equals(pumpPos)
                            && level.shouldTickBlocksAt(pumpPos) && level.hasChunkAt(tankPos)
                            && level.getBlockState(pumpPos).getOptionalValue(
                                    net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING).orElse(null)==d
                            && com.cybersicilian.exile_core.compat.KineticSpeed.at(level,pumpPos)>0
                            && level.shouldTickBlocksAt(tankPos) && ServiceTanks.accepts(level.getBlockState(tankPos)))
                        mouths.add(new LeachInlet(tankPos, d, tool.grade().millibuckets));
                }
            }
        }
        return List.copyOf(mouths);
    }

    /** A service marker may be a wall, a carpet or a slab. Only the host's
     * actual paid sockets establish an equipment family for the rack. */
    static String serviceFamily(ServerLevel level,BlockPos root) {
        var g=LEVELS.get(level);
        var station=g==null?null:g.stations.get(root);
        if (station==null || !level.hasChunkAt(root)) return null;
        String result=null;
        for (var at:station.members) {
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || part.isRemoved() || !root.equals(part.masterPos())) continue;
            if (part.nativeDesign().isEmpty()) continue;
            var plan=NativeFrames.get(part.nativeDesign());
            if (plan==null || !plan.service()) continue;
            var key=plan.drawing().block();
            if (result!=null && !result.equals(key)) return "";
            result=key;
        }
        return result;
    }

    static View view(ServerLevel level,BlockPos host) {
        var result=new View();
        var g=LEVELS.get(level);
        var station=g==null?null:g.stations.get(host);
        if (station==null || !level.hasChunkAt(host)) return result;
        for (var at:station.members) {
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(host)) continue;
            var rack=part.rack();
            for (var side:rack.faces()) if (rack.module(side) instanceof FrameTool item) {
                var face=address(at,side);
                boolean fitted=RackFit.attached(level,part,side);
                if (item.connector()) {
                    var c=g.tree.get(face.at());
                    result.connectors.add(face);
                    if (!fitted || c==null || c.contested() || !point(host).equals(c.owner())) {
                        result.faults.add(new Problem(face.at(),!fitted?Fault.NEEDS_HARDWARE:
                                c==null?Fault.RECHECK:Fault.CONTESTED));
                    } else result.circuits.add(c);
                } else if (!item.rack()) {
                    var tool=tool(rack,side,item);
                    var issue=!tool.enabled()?Fault.OFF:!fitted?Fault.NEEDS_HARDWARE:RackFit.check(level,host,at,side,item);
                    result.direct.add(new Row<>(face,tool,0,issue));
                }
            }
        }
        // A detached connector on a loop cannot continue lending range or capacity
        // through a second root. All external host roots must still be authorized.
        result.circuits.removeIf(c->{
            for (var anchor:c.roots()) {
                var at=pos(anchor);
                if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity p)
                        || p.isRemoved() || !p.fitted() || !host.equals(p.masterPos())) {
                    result.faults.add(new Problem(anchor,Fault.UNLOADED));
                    return true;
                }
                for (var d:p.rack().faces()) if (p.rack().module(d) instanceof FrameTool contact
                        && contact.connector() && !RackFit.attached(level,p,d)) {
                    result.faults.add(new Problem(anchor,Fault.NEEDS_HARDWARE));
                    return true;
                }
            }
            return false;
        });
        return result;
    }

    static void inspect(ServerPlayer actor,BlockPos at,Direction side,FaceRack rack) {
        var g=grid(actor.serverLevel());
        var circuit=g.tree.get(point(at));
        var row=circuit==null?null:circuit.row(address(at,side));
        String name=rack.item(side).isEmpty()?"Upgrade Rack":rack.item(side).getHoverName().getString();
        String state=circuit==null?"Checking connections":circuit.contested()?"Multiple owners":
                circuit.owner()==null?"Connect to an Upgrade Connector":row!=null && !row.online()
                ? row.fault().name().replace('_',' '):circuit.used()+" / "+circuit.slots()+" slots";
        actor.displayClientMessage(Component.literal(name+" · "+state),true);
    }

    /** A rolling second of measured work. Mechanical strokes without an energy
     * conversion stay unmetered. Never display a nameplate rating as consumption. */
    static void report(ServerLevel level,Address face,com.cybersicilian.exile_core.multiblock.panel.QueueView.Status status) {
        var meter=grid(level).meters.computeIfAbsent(face,k->new Meter());
        meter.state=status;
        meter.lastReport=level.getGameTime();
    }
    static final class Meter {
        com.cybersicilian.exile_core.multiblock.panel.QueueView.Status state;
        private final long[] when=new long[20];
        private final double[] joules=new double[20];
        private long motion=Long.MIN_VALUE;
        private long lastWork=Long.MIN_VALUE;
        private boolean metered;
        private long lastReport=Long.MIN_VALUE;
        com.cybersicilian.exile_core.multiblock.panel.QueueView.Status status(long now) {
            return state!=null && now>=lastReport && now-lastReport<20 ? state
                : com.cybersicilian.exile_core.multiblock.panel.QueueView.Status.WAITING;
        }
        double watts(long now) {
            if (!metered) return -1;
            double sum=0;
            for (int i=0;i<when.length;i++) if (now>=when[i] && now-when[i]<20) sum+=joules[i];
            return sum;
        }
        boolean working(long now) { return lastWork!=Long.MIN_VALUE && lastWork<=now && now-lastWork<20; }
        boolean paid(long now,double energy) {
            // Sending fewer movement events must not change the measured active interval.
            lastWork=now;
            if (Double.isFinite(energy) && energy>=0) {
                metered=true;
                int index=Math.floorMod(now,when.length);
                if (when[index]!=now) joules[index]=0;
                when[index]=now;
                joules[index]+=energy;
            }
            if (motion!=Long.MIN_VALUE && now>=motion && now-motion<16) return false;
            motion=now;
            return true;
        }
    }
    static void refit(FormedPartBlockEntity part,Direction face) {
        if (part.getLevel() instanceof ServerLevel level) {
            var g=LEVELS.get(level);
            if (g!=null) {
                var key=address(part.getBlockPos(),face);
                g.meters.remove(key);
                g.extents.remove(key);
            }
        }
    }
    static Meter meter(ServerLevel level,Address face) {
        var g=LEVELS.get(level);
        return g==null?null:g.meters.get(face);
    }
    static void paid(ServerLevel level,Row<FrameTool> row,double joules) {
        var g=LEVELS.get(level);
        var face=row.face();
        var at=pos(face.at());
        if (g==null || !row.online() || !level.hasChunkAt(at)
                || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity member) || !member.fitted()
                || member.rack().module(side(face))!=row.tool().value() || !member.rack().enabled(side(face))) return;
        var meter=g.meters.computeIfAbsent(face,k->new Meter());
        if (meter.paid(level.getGameTime(),joules)) {
            level.blockEvent(at,member.getBlockState().getBlock(),FaceRack.MOVE,face.side());
            if (row.distance()>0) g.motion.add(face.at());
        }
    }
}
