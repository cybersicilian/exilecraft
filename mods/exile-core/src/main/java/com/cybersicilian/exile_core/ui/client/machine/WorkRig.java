package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** Decode a machine once per master packet. A rig owns the positions it
 * replaces. No world reference or simulated inventory survives the pass. */
interface WorkRig {
    CarrierPose draw(WorkshopFrame frame);
    default boolean replaces(String model) { return false; }
    default float slide(String model,long tick,float partial) { return Float.NaN; }
    default float level(String model,float prior) { return prior; }

    @Nullable static WorkRig read(FormedMasterBlockEntity master,ActivityState a) {
        String kind=a.sample.getString("kind");
        return switch(a.route.kind()) {
            case FIELD_GANTRY -> "gantry".equals(kind) && master.body().look().dress().stream()
                    .anyMatch(d -> d.slide().equals("row") && d.model().equals(a.route.model()+"_carriage"))
                    && master.body().look().dress().stream()
                    .anyMatch(d -> d.slide().equals("$cycle") && d.model().equals(a.route.model()+"_traveller"))
                    ?new CropBridge(a):null;
            case GREENHOUSE -> "greenhouse".equals(kind)?new BedService(a):null;
            case MILKING_PARLOUR -> "parlour".equals(kind)?new PenPass(a):null;
            case ABATTOIR -> "abattoir".equals(kind)?new PenPass(a):null;
            case BIOGAS_DIGESTER -> "digester".equals(kind)?new DigesterDrive(a):null;
            case GREAT_CAULDRON -> "cauldron".equals(kind)?new Ladle(a):null;
            case DEEP_BORE, RECLAIMER, CLONING_VAT, DAYLIGHT_BREEDER, HEARTBLOOD_CIRCLE, GRAND_ASSEMBLY -> {
                if (master.getLevel()==null) yield null;
                var job=Job.read(a.data,master.getLevel().registryAccess());
                yield switch(a.route.kind()) {
                    case DEEP_BORE -> "bore".equals(kind)?new BoreLift(a,job):null;
                    case RECLAIMER -> "reclaimer".equals(kind)?new SettlingPress(a,job):null;
                    case CLONING_VAT -> "vat".equals(kind)?new Incubator(a,job):null;
                    case DAYLIGHT_BREEDER -> a.sample.contains("clear_rows",Tag.TAG_INT)?new BlanketDrive(a,job):null;
                    case HEARTBLOOD_CIRCLE -> "heartblood".equals(kind)?new HeartCircuit(a,job):null;
                    case GRAND_ASSEMBLY -> "assembly".equals(kind)?new AssemblyBoard(a,job):null;
                    default -> null;
                };
            }
            case EVAPORATION_TOWER -> master.getLevel()==null?null:new BrineColumn(master,a);
            case GAS_WASH_PLANT, CATALYTIC_PLANT, DISSOLVING_PLANT ->
                    master.getLevel()==null?null:new ReagentDrive(master,a);
            default -> null;
        };
    }

    static @Nullable BlockPos address(CompoundTag state,String key) {
        return state.contains(key,Tag.TAG_LONG)?BlockPos.of(state.getLong(key)):null;
    }

    static double phase(CompoundTag state,String key,long now,float partial) {
        if (!state.contains(key,Tag.TAG_LONG) || !Float.isFinite(partial)) return -1;
        long start=state.getLong(key);
        int span=state.getInt(key+"_period");
        return start>=0 && start<=now && span>0 && now-start<span ?
                unit((now-start+unit(partial))/span):-1;
    }

    /** A square field can be visited in world X order after turning. Only
     * the inverse-turned cells packed by the server identify local targets. */
    static boolean inside(PhysicalRoute r,BlockPos cell) {
        if (cell==null) return false;
        Vec3 p=PhysicalRoute.cell(cell),first=r.at("first"),last=r.at("last");
        double top=r.kind()==PhysicalRoute.Kind.GREENHOUSE?r.at("vent").y-16:last.y;
        return p.y>=first.y && p.y<=top && p.x>=first.x && p.x<=last.x && p.z>=first.z && p.z<=last.z;
    }

    static void checkGrid(PhysicalRoute r) {
        int rows=(int)r.limit("rows"), columns=(int)r.limit("columns");
        var start=r.at("first");
        var end=r.at("last");
        boolean crop=r.kind()==PhysicalRoute.Kind.FIELD_GANTRY;
        InstrumentBook.check(r.limit("pitch")==16 && end.equals(start.add(16*(columns-1),0,16*(rows-1)))
                && (crop?columns==5 && (rows==5 || rows==9 || rows==13):
                   rows==columns && (rows==3 || rows==5 || rows==7)), "Invalid plot");
        if (crop) {
            var way=r.run("return_path").path();
            InstrumentBook.check(way.equals(java.util.List.of(r.at("bridge_pickup"),r.at("bridge_end"),r.at("mouth"),r.at("bin")))
                    && r.at("bin").y==r.limit("receiver_top")+3.5
                    && r.at("bridge_pickup").y==r.limit("deck_top")+3.5
                    && r.at("bridge_pickup").z==end.z && r.limit("parcel_half")==3.5,"Invalid gantry handoff");
        }
    }
}
