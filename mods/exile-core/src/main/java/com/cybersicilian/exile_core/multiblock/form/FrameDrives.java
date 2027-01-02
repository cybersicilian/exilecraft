package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.RotaryDrive;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** The moving end of a receiver is an actual Create shaft in the adjacent cell.
 * Declare all torque before taking work. Re-read the shared network under load.
 * The index keeps positions only. Nothing holds a chunk, world, handler or controller open. */
final class FrameDrives {
    private FrameDrives() {}
    private static final Map<ServerLevel,Map<BlockPos,Map<Direction,Reading>>> ACTIVE=new WeakHashMap<>();
    record Reading(int rpm,int watts,int accepted) {}
    private static final Reading IDLE=new Reading(0,0,0);

    static void forget(FormedPartBlockEntity part) {
        if (!(part.getLevel() instanceof ServerLevel level)) return;
        var sites=ACTIVE.get(level);
        if (sites==null) return;
        clear(level,part.getBlockPos(),sites.remove(part.getBlockPos()));
    }

    static void changed(FormedPartBlockEntity part) {
        if (!(part.getLevel() instanceof ServerLevel level)) return;
        forget(part);
        if (!part.fitted() || part.isRemoved() || !FormedParts.isFormed(part.getBlockState())) return;
        for (var side:part.rack().faces()) if (part.rack().role(side).rotary()) {
            var sites=ACTIVE.computeIfAbsent(level,l->new TreeMap<>());
            var faces=sites.computeIfAbsent(part.getBlockPos().immutable(),p->new java.util.EnumMap<>(Direction.class));
            faces.put(side,IDLE);
        }
    }

    private static void clear(ServerLevel level,BlockPos at,Map<Direction,Reading> faces) {
        if (faces!=null) for (var side:faces.keySet()) FormedStress.set(level,at.relative(side),at,0);
    }

    static Reading read(ServerLevel level,BlockPos pos,Direction side) {
        var sites=ACTIVE.get(level);
        var faces=sites==null?null:sites.get(pos);
        return faces==null?IDLE:faces.getOrDefault(side,IDLE);
    }

    static String describe(FormedMasterBlockEntity m,BlockPos pos,Direction face) {
        if (!(m.level() instanceof ServerLevel level)) return "";
        var value=read(level,pos,face);
        return "  "+value.rpm()+" rpm  "+EnergyUnits.format(value.watts(),"W");
    }

    private record Demand(FramePort port,RotaryDrive drive,int load,BlockPos shaft,HandProcess hand,
                          IEnergyStorage charge,Map<Direction,Reading> readings) {
        void settle(ServerLevel level) {
            var side=port.face();
            var at=port.link().pos();
            if (!port.open() || !MachineSettings.running(port.link().master())) {
                FormedStress.set(level,shaft,at,0);
                return;
            }
            int rpm=drive.rpm(KineticSpeed.shaft(level,shaft,side.getOpposite(),true));
            int accepted=0;
            if (rpm>0) {
                if (drive==RotaryDrive.DIRECT) {
                    var master=port.link().master();
                    var service=FormedService.of(master).orElse(null);
                    accepted=service!=null && service.wantsRotation(master)
                            ? service.wind(master,rpm,load) : hand==null ? 0 : hand.rotate(master,level,rpm);
                }
                else accepted=charge.receiveEnergy(drive.output(rpm),false);
            }
            // Slip and conversion heat are input watts minus useful output. Never bank a refused transfer.
            var value=new Reading(rpm,drive.inputWatts(rpm)*load/drive.load,accepted);
            readings.put(side,value);
            port.part().rack().dial(side,rpm==0?0:Math.max(1,rpm*15/drive.maximum));
        }
    }

    private static Demand demand(ServerLevel level,BlockPos at,Direction side,Map<Direction,Reading> readings) {
        BlockPos shaft=at.relative(side);
        var port=FramePort.resolve(level,at,side,Role.SHAFT,Role.DYNAMO);
        if (port==null || !level.shouldTickBlocksAt(at) || !port.open()) return null;
        var master=port.link().master();
        if (!level.shouldTickBlocksAt(master.controllerPos()) || !MachineSettings.running(master)) return null;
        var drive=port.role()==Role.SHAFT?RotaryDrive.DIRECT:RotaryDrive.ALTERNATOR;
        int rpm=drive.rpm(KineticSpeed.shaft(level,shaft,side.getOpposite(),false));
        if (rpm==0) return null;
        if (drive==RotaryDrive.DIRECT) {
            HandProcess job=port.link().behaviour() instanceof HandProcess process ? process : null;
            var service=FormedService.of(master).filter(s -> s.wantsRotation(master)).orElse(null);
            if (service==null && (job==null || !job.wantsDrive(master))) return null;
            int load=service==null ? drive.load : service.rotationLoad(master,shaft,at,rpm);
            if (load<=0) return null;
            return new Demand(port,drive,load,shaft,job,null,readings);
        }
        var charge=FormedEnergyFaces.at(level,port.target());
        if (charge==null || !charge.canReceive() || charge.receiveEnergy(drive.output(rpm),true)<=0) return null;
        return new Demand(port,drive,drive.load,shaft,null,charge,readings);
    }

    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var sites=ACTIVE.get(level);
        if (sites==null || sites.isEmpty()) return;
        var pending=new ArrayList<Demand>();
        for (var at:java.util.List.copyOf(sites.keySet())) {
            var faces=sites.get(at);
            if (faces==null) continue;
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || part.isRemoved() || !part.fitted() || !FormedParts.isFormed(part.getBlockState())) {
                clear(level,at,sites.remove(at));
                continue;
            }
            for (var side:faces.keySet()) {
                var d=demand(level,at,side,faces);
                FormedStress.set(level,at.relative(side),at,d==null?0:d.load);
                if (d!=null) pending.add(d);
                else {
                    faces.put(side,IDLE);
                    part.rack().dial(side,0);
                }
            }
        }
        for (var d:pending) d.settle(level);
    }
}
