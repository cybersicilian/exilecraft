package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Offset;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Slot;
import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Exercise the actual pattern contract and the same topology used to render and operate the wall. */
public final class FrameChecks {
    static void check(boolean b) { if (!b) throw new AssertionError(); }
    private static void reject(List<InterfacePlan.ReservedFace> faces) {
        try {
            new InterfacePlan("C",List.of(List.of("FCF"," F ")), "F", List.of(List.of(2,0,0)),
                    java.util.Map.of(),faces);
            throw new AssertionError("Accepted invalid fitting reservation "+faces);
        } catch (IllegalArgumentException expected) {
            // Bad data must not disable controls on a neighbouring cell.
        }
    }

    public static void main(String[] args) throws Exception {
        var face=new InterfacePlan.ReservedFace(List.of(0,0,0),"north");
        reject(List.of(face,face));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(1,0,0),"north")));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(2,0,0),"north")));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(0,0,0),"south")));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(-1,0,0),"west")));
        var configs=JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject();
        var gson=new Gson();
        int count=0, reserved=0, available=0, legal=0, excluded=0;
        for (var entry:configs.entrySet()) {
            var plan=gson.fromJson(entry.getValue(),InterfacePlan.class);
            var legacy=new InterfacePlan(plan.controller(),plan.layers(),plan.frame(),plan.required(),plan.ports());
            check(legacy.reservedFaces().isEmpty());
            var o=plan.origin();
            int width=plan.layers().getFirst().getFirst().length(), depth=plan.layers().getFirst().size();
            for (int turn=0;turn<4;turn++) {
                int panels=0;
                for (int y=0;y<plan.layers().size();y++) for (int z=0;z<depth;z++) for (int x=0;x<width;x++) {
                    var at=new Offset(x-o.x(),y-o.y(),z-o.z()).turn(turn);
                    boolean frame=plan.layers().get(y).get(z).charAt(x)==plan.frame().charAt(0);
                    boolean fixed=plan.required().contains(List.of(x,y,z));
                    check(plan.slot(at,turn)==(!frame ? Slot.FIXED : fixed ? Slot.REQUIRED : Slot.SOCKET));
                    if (fixed) reserved++;
                    if (frame && !fixed) available++;
                    for (var side:List.of(Direction.WEST,Direction.NORTH,Direction.SOUTH,Direction.EAST)) {
                        var out=new Offset(side.getStepX(),0,side.getStepZ()).turn(turn);
                        boolean edge=x+side.getStepX()<0 || x+side.getStepX()>=width ||
                                z+side.getStepZ()<0 || z+side.getStepZ()>=depth;
                        boolean original=edge && frame && !fixed;
                        check(legacy.allows(at,turn,"panel",out.x(),out.z())==original);
                        var pos=List.of(x,y,z);
                        boolean blocked=plan.reservedFaces().stream().anyMatch(f ->
                                f.at().equals(pos) && f.side().equals(side.getSerializedName()));
                        boolean allowed=original && !blocked;
                        if (blocked) { check(original); excluded++; }
                        if (allowed) { panels++; legal++; }
                        check(plan.allows(at,turn,"panel",out.x(),out.z())==allowed);
                        check(plan.allows(at,turn,"relay",out.x(),out.z())==allowed);
                        check(plan.allows(at,turn,"meter",out.x(),out.z())==
                                (allowed && (plan.ports().containsKey("receiver") || plan.ports().containsKey("generator"))));
                        check(!plan.allows(at,turn,"invalid",out.x(),out.z()));
                        for (var role:plan.ports().keySet()) check(plan.allows(at,turn,role,out.x(),out.z())==allowed);
                    }
                    check(!plan.allows(at,turn,"panel",1,1));
                    count++;
                }
                check(panels>0);
                check(!plan.allows(new Offset(width+1,0,0),turn,"panel",1,0));
            }
        }
        check(available>0 && reserved>0);
        System.out.printf("%d legal outward faces and %d fitting reservations across rotations%n",legal,excluded);
        for (int n=0;n<=100;n++) {
            var charge=new ChargeSignal(n,100,1);
            check(charge.demand(false,20,80)==(n<=20));
            check(charge.demand(true,20,80)==(n<80));
            check(charge.analog()>=0 && charge.analog()<=15);
        }
        check(!ChargeSignal.NONE.demand(true,20,80));
        check(new ChargeSignal(0,80,1).plus(new ChargeSignal(20,20,1)).demand(false,20,80));
        var cells=new HashMap<BlockPos,Direction>();
        for (int x=0;x<3;x++) for (int y=0;y<3;y++)
            if (x!=1 || y!=1) cells.put(new BlockPos(x,y,0),Direction.SOUTH);
        check(PanelTopology.groups(cells).size()==1 && PanelTopology.groups(cells).getFirst().size()==8);
        cells.remove(new BlockPos(1,0,0));
        cells.remove(new BlockPos(1,2,0));
        check(PanelTopology.groups(cells).size()==2);
        cells.put(new BlockPos(1,0,0),Direction.NORTH);
        check(PanelTopology.groups(cells).size()==3);
        cells.put(new BlockPos(1,0,0),Direction.SOUTH);
        check(PanelTopology.groups(cells).size()==1);
        System.out.printf("Checked %d rotated cells (%d sockets, %d required) and wall split, merge, hole and opposite faces%n",
                count,available,reserved);
    }
}
