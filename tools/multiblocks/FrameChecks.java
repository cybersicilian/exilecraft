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

    private static void checkGrades(Gson gson, com.google.gson.JsonObject row) {
        var ladder=InterfacePlan.GRADES;
        int start=ladder.indexOf(row.get("minimum_grade").getAsString());
        check(start>=0);
        var expected=ladder.subList(start,ladder.size());
        check(row.get("grades").equals(gson.toJsonTree(expected)));
        // A missing intermediate grade in a legacy list must never prevent its use.
        var reduced=row.deepCopy();
        reduced.add("grades",gson.toJsonTree(List.of(expected.getFirst())));
        for (int i=0;i<3;i++) {
            var plan=gson.fromJson(reduced,InterfacePlan.class);
            check(plan.grades().equals(expected));
            for (var grade:ladder) {
                var block=com.cybersicilian.exile.rules.multiblock.BlockInfo.of("exile_core:"+grade+"_machine_frame");
                check(plan.material(plan.frame().charAt(0),block)==expected.contains(grade));
            }
            if (i==0) reduced.remove("minimum_grade");
            else { reduced=row.deepCopy(); reduced.remove("grades"); }
        }
    }

    public static void main(String[] args) throws Exception {
        var repeated=new InterfacePlan.ReservedFace(List.of(0,0,0),"north");
        reject(List.of(repeated,repeated));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(1,0,0),"north")));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(2,0,0),"north")));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(0,0,0),"south")));
        reject(List.of(new InterfacePlan.ReservedFace(List.of(-1,0,0),"west")));
        var input=Path.of(args[0]);
        var configs=JsonParser.parseString(Files.readString(input)).getAsJsonObject();
        var nativeSites=JsonParser.parseString(Files.readString(input.resolveSibling("site_frames.json"))).getAsJsonObject();
        check(nativeSites.size()==15);
        nativeSites.entrySet().forEach(e->{ check(!configs.has(e.getKey())); configs.add(e.getKey(),e.getValue()); });
        var gson=new Gson();
        var nativeFrames=JsonParser.parseString(Files.readString(input.resolveSibling("native_frames.json"))).getAsJsonObject();
        check(!nativeFrames.isEmpty());
        for (var member:nativeFrames.entrySet()) checkGrades(gson,member.getValue().getAsJsonObject().getAsJsonObject("plan"));
        int count=0, reserved=0, available=0, legal=0, excluded=0;
        for (var entry:configs.entrySet()) {
            checkGrades(gson,entry.getValue().getAsJsonObject());
            var plan=gson.fromJson(entry.getValue(),InterfacePlan.class);
            var legacy=new InterfacePlan(plan.controller(),plan.layers(),plan.frame(),plan.required(),plan.ports());
            check(legacy.reservedFaces().isEmpty());
            boolean nativeSite=nativeSites.has(entry.getKey());
            boolean store=entry.getKey().equals("exile_core:storehouse");
            check(plan.controls().equals(store ? java.util.Set.of("panel","signal")
                    : nativeSite ? java.util.Set.of("panel") : java.util.Set.of("panel","signal","relay")));
            var o=plan.origin();
            check(plan.arrangements().size()>=2);
            for (var arrangement:plan.arrangements()) for (int turn=0;turn<4;turn++) {
                var remaining=new java.util.HashSet<>(plan.ports().keySet());
                remaining.add("panel");
                var used=new java.util.HashSet<Offset>();
                for (var mount:arrangement) {
                    var p=mount.at(turn);
                    var face=mount.normal(turn);
                    check(plan.allows(p,turn,mount.role(),face.x(),face.z()));
                    boolean control=mount.role().equals("panel") || mount.role().equals("crank");
                    if (control) check(p.y()+o.y()<=2);
                    int bottom=control?-o.y():p.y();
                    int top=control?Math.max(bottom+1,p.y()):p.y();
                    for (int n=1;n<=2;n++) for (int y=bottom;y<=top;y++)
                        check(used.add(new Offset(p.x()+n*face.x(),y,p.z()+n*face.z())));
                    remaining.remove(mount.role());
                }
                boolean compact=entry.getKey().equals("exile_core:gravel_riddle") || entry.getKey().equals("exile_core:rocker_box");
                boolean powered=plan.ports().containsKey("receiver") || plan.ports().containsKey("generator");
                check(remaining.isEmpty() && arrangement.size()>=plan.ports().size()+(compact || powered ? 2 : 3));
                check(arrangement.stream().noneMatch(f->f.role().equals("meter") || f.role().equals("relay")));
                if (compact) {
                    check(plan.reservedFaces().size()==1);
                    check(plan.arrangements().stream().anyMatch(option->option.stream().anyMatch(m->m.role().equals("signal"))));
                    check(plan.arrangements().stream().anyMatch(option->option.stream().filter(m->m.role().equals("input")).count()==2));
                    continue;
                }
                if (nativeSite) check(arrangement.stream().filter(mount->mount.role().equals("panel")).count()>=2);
                else if (powered) check(arrangement.stream().filter(mount->mount.role().equals("panel")).count()==1);
                else check(arrangement.stream().anyMatch(mount->mount.role().equals("signal")));
                check(arrangement.stream().filter(mount->plan.ports().isEmpty()?mount.role().equals("panel"):
                        plan.ports().containsKey(mount.role())).count()>plan.ports().size()+(plan.ports().isEmpty()?1:0));
            }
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
                        boolean unavailable=plan.blocked().contains(List.of(x,y,z,side.getStepX(),side.getStepZ()));
                        check(!blocked || unavailable);
                        boolean allowed=original && !unavailable;
                        if (blocked) { check(original); excluded++; }
                        if (allowed) { panels++; legal++; }
                        check(plan.allows(at,turn,"panel",out.x(),out.z())==allowed);
                        check(plan.allows(at,turn,"relay",out.x(),out.z())==(allowed && !nativeSite));
                        check(plan.allows(at,turn,"signal",out.x(),out.z())==(allowed && (store || !nativeSite)));
                        check(plan.allows(at,turn,"meter",out.x(),out.z())==(allowed &&
                                (plan.ports().containsKey("generator") || plan.ports().containsKey("receiver"))));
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
        var banks=java.util.List.of(new PanelPages.Bank("work",1),new PanelPages.Bank("settings",2),
                new PanelPages.Bank("meters",3),new PanelPages.Bank("checks",1));
        var pages=PanelPages.spread(8,banks,i->null);
        check(pages.getFirst().id().equals("work") && pages.get(1).id().equals("settings"));
        check(pages.get(2).id().equals("meters") && pages.get(3).id().equals("checks"));
        check(pages.subList(0,7).stream().distinct().count()==7 && pages.get(7).equals(pages.getFirst()));
        var keep=new PanelPages.View("meters",2);
        var refit=PanelPages.spread(4,banks,i->i==2?keep:null);
        check(refit.get(2).equals(keep) && refit.stream().distinct().count()==4);
        check(PanelPages.spread(1,banks,i->new PanelPages.View("unavailable",7)).getFirst().equals(pages.getFirst()));
        check(PanelPages.spread(2,banks,i->new PanelPages.View("meters",8)).getFirst().equals(keep));
        cells.remove(new BlockPos(1,0,0));
        cells.remove(new BlockPos(1,2,0));
        check(PanelTopology.groups(cells).size()==2);
        for (var group:PanelTopology.groups(cells)) {
            var layout=PanelPages.spread(group.size(),banks,i->null);
            check(layout.getFirst().equals(pages.getFirst()) && layout.size()==3);
        }
        cells.put(new BlockPos(1,0,0),Direction.NORTH);
        check(PanelTopology.groups(cells).size()==3);
        cells.put(new BlockPos(1,0,0),Direction.SOUTH);
        check(PanelTopology.groups(cells).size()==1);
        System.out.printf("Checked %d rotated cells (%d sockets, %d required) and wall split, merge, hole and opposite faces%n",
                count,available,reserved);
    }
}
