package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.crafting.TableWork;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** Use the kept bench's own world-facing slot calculation, once per sample.
 * The bench and its worktop draw their live stock. Only actual picks travel. */
abstract class TableMotion implements WorkRig {
    record Pick(Vec3 centre,List<Goods> lots) {}
    final ActivityState a;
    final BlockPos cell;
    final Vec3 centre;
    final Job job;
    final long start,moved;
    final int period;
    final String destination;
    final List<Pick> picks;
    final List<Vec3> added,removed;
    final boolean made, waiting, valid;
    final PassCargo.Rack output=new PassCargo.Rack(6);

    TableMotion(ActivityState a,Job job,StationKind kind) {
        this.a=a;
        this.job=job;
        var table=TableWork.table(a.sample);
        boolean assembly=kind==StationKind.GRAND_ASSEMBLY_TABLE;
        cell=assembly?new BlockPos(1,0,0):new BlockPos(0,1,0);
        centre=PhysicalRoute.cell(cell).add(0,kind.top()*16-8,0);
        int width=table.getInt("width");
        var front=Direction.byName(table.getString("front"));
        boolean addressed=cell.equals(WorkRig.address(table,"at")) && !table.getBoolean("omitted")
                && width>0 && width<=kind.cap() && front!=null && front.getAxis().isHorizontal();
        start=table.contains("start",Tag.TAG_LONG)?table.getLong("start"):-1;
        period=table.getInt("period");
        moved=table.contains("moved",Tag.TAG_LONG)?table.getLong("moved"):-1;
        destination=table.getString("destination");
        int sets=table.getInt("sets"),failed=table.getInt("failed");
        waiting=table.getInt("waiting_count")>0 && !table.getString("waiting").isEmpty();
        made=sets>0 && !job.outputs().isEmpty();
        boolean confirmed=switch(destination) {
            case "player","worker" -> made && job.destination().equals("PLAYER");
            case "worktop" -> made && job.destination().equals("CHUTE");
            case "spent" -> sets==0 && failed>0 && job.destination().equals("EFFECT") && job.outputs().isEmpty();
            default -> false;
        };
        var current=new ArrayList<Vec3>();
        var taken=new ArrayList<Vec3>();
        var ordered=new ArrayList<Pick>();
        boolean fits=addressed && confirmed && start>=0 && job.start()==start && job.period()==period && period>0;
        if (addressed) {
            var slots=new Vec3[width*width];
            for (int i=0;i<slots.length;i++) {
                float[] o=CraftingStumpBlock.cellCentre(kind,front,i/width,i%width);
                double x=16*o[0],z=16*o[1];
                for (int turn=0;turn<floorMod(a.turn,4);turn++) {
                    double old=x;
                    x=z;
                    z=-old;
                }
                slots[i]=centre.add(x,0,z);
            }
            if (moved>=0 && moved!=start) {
                for (var part:TableWork.placed(a.sample)) current.add(slots[part.slot()]);
                for (var part:TableWork.taken(a.sample)) taken.add(slots[part.slot()]);
            }
            if (fits) {
                // An ID can name two stacks with distinct components. Spend
                // each component-bearing sample from the receipt at most once.
                int[] left=new int[job.inputs().size()];
                for (int k=0;k<left.length;k++) left[k]=job.inputs().get(k).units();
                var byCell=new HashMap<Integer,Pick>();
                for (var paid:TableWork.paid(a.sample)) {
                    int n=paid.count();
                    for (int k=0;n>0 && k<left.length;k++) {
                        var g=job.inputs().get(k);
                        if (left[k]==0 || !paid.item().equals(BuiltInRegistries.ITEM.getKey(g.sample().getItem()).toString())) continue;
                        int amount=min(left[k],n);
                        var portion=new Goods(g.sample(),amount);
                        var pick=byCell.get(paid.slot());
                        if (pick==null) {
                            pick=new Pick(slots[paid.slot()],new ArrayList<>());
                            byCell.put(paid.slot(),pick);
                            ordered.add(pick);
                        }
                        pick.lots().add(portion);
                        n-=amount;
                        left[k]-=amount;
                    }
                    if (n!=0) fits=false;
                }
                for (int n:left) if (n!=0) fits=false;
            }
        }
        valid=fits && !ordered.isEmpty();
        picks=valid?ordered.stream().map(p->new Pick(p.centre(),List.copyOf(p.lots()))).toList():List.of();
        added=List.copyOf(current);
        removed=List.copyOf(taken);
        // A confirmed worktop set-down is already a native display entity.
        if (valid && made && !"worktop".equals(destination)) for (var g:job.outputs()) output.add(g);
    }

    double phase(long now,float partial) {
        return valid && now>=start && now-start<period && Float.isFinite(partial)?
                unit((now-start+unit(partial))/period):-1;
    }

    /** Only queried by the legacy tween while it has an actual craft to show.
     * Do not load a missing neighbour or suppress an unformed bench's preview. */
    static boolean claimed(CraftingStumpBlockEntity be) {
        var level=be.getLevel();
        if (level==null || be.isRemoved()) return false;
        boolean altar=be.kind()==StationKind.HEARTBLOOD_ALTAR;
        if (!altar && be.kind()!=StationKind.GRAND_ASSEMBLY_TABLE) return false;
        for (Direction dir:Direction.values()) {
            if (altar?dir!=Direction.DOWN:!dir.getAxis().isHorizontal()) continue;
            var p=be.getBlockPos().relative(dir);
            if (!level.hasChunkAt(p) || !(level.getBlockEntity(p) instanceof FormedMasterBlockEntity m) || m.isRemoved()) continue;
            var state=ActivityState.of(m);
            if (state!=null && state.rig instanceof TableMotion table
                    && ActivityState.world(m,table.cell).equals(be.getBlockPos())
                    && table.phase(level.getGameTime(),0)>=0) return true;
        }
        return false;
    }

    void transfers(WorkshopFrame f) {
        long age=f.tick-moved;
        if (moved<0 || age<0 || age>=8 || f.reduced) return;
        double u=unit((age+f.partial)/8.);
        for (var p:added) f.s.ring(f.m.edge,p.add(0,.15,0),X,Z,1.14-.31*u,.115,.13);
        for (var p:removed) f.s.ring(f.m.shaft,p.add(0,.15,0),X,Z,.78+.37*u,.12,.13);
    }

    boolean collecting(WorkshopFrame f) {
        for (var e:f.events) if (("table_collect".equals(e.type()) || "table_take".equals(e.type()))
                && e.count()>0 && cell.equals(e.from())) return true;
        return false;
    }
}
