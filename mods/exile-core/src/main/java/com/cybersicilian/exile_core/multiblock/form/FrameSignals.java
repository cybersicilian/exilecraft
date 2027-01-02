package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Target;
import com.cybersicilian.exile_core.wiring.SignalCircuit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** At the end of every fifth server tick, evaluate loaded instruments against the
 * prior sample, then commit all results. No world or chunk is kept alive by a wire. */
public final class FrameSignals {
    private FrameSignals() {}
    private static final Map<ServerLevel,Set<BlockPos>> ACTIVE=new WeakHashMap<>();

    static void changed(FormedPartBlockEntity part) {
        if (!(part.getLevel() instanceof ServerLevel level) || part.isRemoved()) return;
        var pos=part.getBlockPos();
        if (part.fitted() && (FormedParts.isFormed(part.getBlockState()) || ServicePosts.is(part))
                && part.rack().faces().stream().anyMatch(f->part.rack().role(f)==Role.SIGNAL || part.rack().role(f)==Role.METER))
            ACTIVE.computeIfAbsent(level,ignored->new HashSet<>()).add(pos.immutable());
        else forget(part);
        var at=part.masterPos();
        if (level.isLoaded(at) && level.getBlockEntity(at) instanceof FormedMasterBlockEntity m) m.commands=null;
    }

    static void forget(FormedPartBlockEntity part) {
        if (!(part.getLevel() instanceof ServerLevel level)) return;
        var positions=ACTIVE.get(level);
        if (positions!=null) positions.remove(part.getBlockPos());
    }

    private record Update(FormedPartBlockEntity part,Direction face,SignalPlate device,SignalProgram.Step step) {}
    static void sample(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long now=level.getGameTime();
        if (Math.floorMod(now,SignalProgram.PERIOD)!=0) return;
        var active=ACTIVE.get(level);
        if (active==null || active.isEmpty()) return;
        var pending=new ArrayList<Update>();
        var readings=new HashMap<FormedMasterBlockEntity,InstrumentReadings>();
        var levelMeters=new HashMap<FormedMasterBlockEntity,Integer>();
        var posts=new HashMap<ServicePosts.Contact,ServiceReadings>();
        for (var pos:List.copyOf(active)) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                    || part.isRemoved() || !part.fitted()
                    || !FormedParts.isFormed(part.getBlockState()) && !ServicePosts.is(part)) {
                active.remove(pos);
                continue;
            }
            if (!level.shouldTickBlocksAt(pos)) {
                for (var face:part.rack().faces()) if (part.rack().role(face)==Role.SIGNAL)
                    part.rack().demand(face,false);
                continue;
            }
            if (ServicePosts.is(part)) {
                for (var face:part.rack().faces()) {
                    var plate=part.rack().signal(face);
                    if (plate==null) continue;
                    var link=ServiceReadings.source(level,part,face,plate);
                    var read=link==null?null:posts.computeIfAbsent(link,k->
                            new ServiceReadings(level,k,NativeFrames.get(part.nativeDesign())));
                    pending.add(new Update(part,face,plate,plate.step(read==null?null:
                            key->key.equals("@wire")?StationSignal.read(level,pos,face):read.read(key),level,part,face)));
                }
                continue;
            }
            var m=FormedParts.loadedMaster(level,pos).orElse(null);
            for (var face:part.rack().faces()) {
                if (part.rack().role(face)==Role.METER) {
                    int mark=m!=null && level.shouldTickBlocksAt(m.controllerPos()) && FrameSocket.allows(m,pos,Role.METER,face)
                            ? levelMeters.computeIfAbsent(m,host->{
                                var sample=FrameTelemetry.local(host);
                                return sample==null?-1:sample.charge().analog();
                            }):-1;
                    part.rack().dial(face,mark);
                    continue;
                }
                var device=part.rack().signal(face);
                if (device==null) continue;
                var local=m!=null && level.shouldTickBlocksAt(m.controllerPos()) && FrameSocket.allows(m,pos,Role.SIGNAL,face)
                        ? readings.computeIfAbsent(m,InstrumentReadings::new):null;
                pending.add(new Update(part,face,device,device.evaluate(local,level,part,face)));
            }
        }
        // No neighbour notifications until every result is committed.
        for (var u:pending) {
            u.device.commit(now,u.step,u.part);
            var value=u.device.value(now);
            // A signal flag shows low, high or absent. Numerical values use the same
            // nonzero truth convention as the interlock. The full value is in the console.
            u.part.rack().dial(u.face,!value.ok()?-1:value.active()?15:0);
        }
        for (var u:pending) if (!u.part.isRemoved() && u.part.rack().signal(u.face)==u.device) {
            if (ServicePosts.is(u.part)) u.part.rack().demand(u.face,false);
            else if (u.device.program.target()==Target.ALARM)
                u.part.rack().demand(u.face,u.device.value(now).active());
        }
    }

    public static SignalCircuit.Source source(Level level,BlockPos at,Direction face) {
        if (!(level instanceof ServerLevel server) || !server.isLoaded(at) || !server.shouldTickBlocksAt(at)
                || !(server.getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()) return null;
        var device=part.rack().signal(face);
        if (device==null) return null;
        if (ServicePosts.is(part)) return ServiceReadings.tap(server,part,face,device);
        var m=FormedParts.loadedMaster(server,at).orElse(null);
        return m==null || !server.shouldTickBlocksAt(m.controllerPos()) || !FrameSocket.allows(m,at,Role.SIGNAL,face)
                ? null:device.source(m,part,face);
    }

    /** Index only command positions once. Never retain an entity reference over chunk unload.
     * A partially loaded machine cannot establish that all interlocks are satisfied. */
    private record Contact(BlockPos at,Direction face,Target target) {}
    static final class Commands {
        final List<Contact> controls=new ArrayList<>();
        final long indexed;
        boolean complete=true;
        Commands(FormedMasterBlockEntity m) {
            var level=m.level();
            indexed=level.getGameTime();
            for (var off:m.frameOffsets()) {
                var at=m.controllerPos().offset(off);
                if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                        || !part.masterPos().equals(m.controllerPos())) {
                    complete=false;
                    break;
                }
                if (!part.fitted()) continue;
                for (var side:part.rack().faces()) {
                    var device=part.rack().signal(side);
                    if (device==null) continue;
                    if (device.invalid()) { complete=false; return; }
                    var target=device.program.target();
                    if (target!=Target.CHANNEL && target!=Target.ALARM) controls.add(new Contact(at,side,target));
                }
            }
        }
    }

    public static boolean permits(FormedMasterBlockEntity m,Target target) {
        if (m.frameOffsets().isEmpty() || !(m.getLevel() instanceof ServerLevel level)) return true;
        long now=level.getGameTime();
        var index=m.commands;
        if (index==null || !index.complete && index.indexed!=now) m.commands=index=new Commands(m);
        if (!index.complete) return false;
        for (var contact:index.controls) if (contact.target==target) {
            var at=contact.at;
            if (!level.isLoaded(at) || !level.shouldTickBlocksAt(at)
                    || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()
                    || FormedParts.loadedMaster(level,at).orElse(null)!=m
                    || !FrameSocket.allows(m,at,Role.SIGNAL,contact.face)) return false;
            var device=part.rack().signal(contact.face);
            if (device==null || device.program.target()!=target || !device.value(now).active()) return false;
        }
        return true;
    }
}
