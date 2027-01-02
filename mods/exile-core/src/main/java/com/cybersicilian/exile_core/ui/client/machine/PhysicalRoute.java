package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Immutable optical and mechanical paths. The asset locates hardware. Only a
 * replicated operation can put something on a path. All geometry uses pixels
 * relative to a controller before the enclosing renderer turns the drawing. */
record PhysicalRoute(String model,Kind kind,Map<String,Vec3> points,Map<String,Run> runs,
                     Map<String,Double> limits) {
    enum Kind {
        WINDMILL("shaft hub brake_wheel brake_shoe wallower upright spur","drive tower brake",
                "radius frame_step frames tower_sections tower_step wheel_radius wallower_radius spur_radius"),
        TRIP_HAMMER_FORGE("pivot cam tappet bellows forge hearth die anvil work_face quench","drive helve air",
                "lift_deg die_width die_depth shoe_gap"),
        OBSERVATORY("pivot objective focus ocular orrery orrery_upper exposure plate","optical stylus",
                "tilt_deg swing_deg lower_orbit upper_orbit"),
        RBMK("column_origin lid_origin column_last bridge_home grab_home console","west_rail east_rail bridge carriage lift",
                "size pitch lid_y rail_y travel_y grab_radius service_margin service_reach"),
        FUSION_REACTOR("lens power_port fuel_port coil plasma capacitor","ignition tritium export",
                "rings ring_step plasma_radius plasma_half_height"),
        TELEPORTER_PAD("socket key ring landing deck_min deck_max extension_min","coil_0 coil_1 coil_2 coil_3 field",
                "decks deck_step headroom ring_raise"),
        RIFT_STABILIZER("astrolabe window window_min window_max anchor_0 anchor_1 anchor_2 anchor_3",
                "conductor_0 conductor_1 conductor_2 conductor_3","width height pitch"),
        ABATTOIR("bin crate first gate inlet last pivot release work",
                "discharge side trolley","parcel_half travel_x"),
        BALLAST_BREAKER("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        BIOGAS_DIGESTER("bin dome gas hatch inlet pivot release sludge vessel work lip drop",
                "discharge feed side","parcel_half hatch_top deck_top"),
        BLOOMERY("bin inlet left pivot release right tap throat work",
                "air discharge feed","levels parcel_half pitch travel_y"),
        CATALYTIC_PLANT("bin carrier companion inlet meter outlet pivot power release sample work",
                "carrier discharge feed","parcel_half shoe_height feed_top deck_top"),
        CHARGE_RETORT("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        CINDER_BATH("applicator inlet pivot release work",
                "feed treatment","contact_height deck_top parcel_half"),
        CLONING_VAT("door feed inlet pivot port reader release work",
                "beam exit feed","parcel_half travel_y feed_lift_max"),
        CURING_CHAMBER("bin chain_0 chain_1 chain_2 chain_3 chain_4 chain_5 chain_6 chain_7 chain_8 door inlet pivot release work",
                "discharge feed hang_0 hang_1 hang_2 hang_3 hang_4 hang_5 hang_6 hang_7 hang_8","hooks loft_step lofts parcel_half"),
        DAYLIGHT_BREEDER("bin blanket east inlet pivot release west work",
                "discharge east feed west","arc_deg parcel_half"),
        DEEP_BORE("bin crate inlet lens pivot port release well work tap",
                "beam discharge feed side","parcel_half head_radius"),
        DESCENT_RIG("applicator inlet pivot release work",
                "feed treatment","contact_height deck_top parcel_half travel_y"),
        DISSOLVING_PLANT("acid bin inlet lower pivot power release upper work",
                "acid column discharge feed","parcel_half shoe_height feed_top deck_top"),
        EMBER_CHIMNEY("applicator inlet pivot release work",
                "feed treatment","deck_top parcel_half"),
        ESCAPEMENT_MILL("bin inlet pivot release spindle work",
                "discharge drive feed","contact_height deck_top parcel_half"),
        EVAPORATION_TOWER("bin hearth inlet pivot port release stage_first stage_last work surface head salt recovery side_bin",
                "discharge feed film side vapour","parcel_half pitch stages deck_top slot_width slot_height"),
        FIELD_GANTRY("bin crate drive first inlet last pivot work bridge_pickup bridge_end mouth",
                "bridge drive rail_0 rail_1 return_path","columns parcel_half pitch rows deck_top receiver_top"),
        FISH_WEIR("basket bin inlet mouth pivot release work",
                "feed lift","parcel_half travel_y deck_top rim_top"),
        GAS_WASH_PLANT("bin inlet lower manifold outlet pivot power release upper work",
                "discharge drive feed wash","parcel_half shoe_height feed_top deck_top"),
        GLAZING_LEHR("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        GRAIN_SILO("bin gate hatch inlet pivot release stock_max stock_min work heel meter lip sight_base sight_top bucket_low bucket_high",
                "discharge feed sight bucket","height parcel_half pitch travel_y gate_lift throat_width opening_height bucket_half sight_width deck_top"),
        GRAND_ASSEMBLY("arm bin grid_first grid_last inlet pivot press release work",
                "arm discharge feed seat","columns parcel_half pitch rows travel_y piece_width deck_top press_top contact_stroke claw_limit"),
        GRAVEL_RIDDLE("bin inlet mouth pivot release turn work",
                "discharge feed outlet","parcel_half travel_x"),
        GREAT_CAULDRON("bin hearth inlet pivot release vat work lip",
                "discharge feed stir","arc_deg parcel_half park_deg"),
        GREENHOUSE("first inlet last pivot stove vent work",
                "bridge feed rail_0 rail_1","arc_deg columns parcel_half pitch rows"),
        HEARTBLOOD_CIRCLE("altar chalice_0 chalice_1 chalice_2 chalice_3 heart inlet release work",
                "channel_0 channel_1 channel_2 channel_3 focus","cups parcel_half"),
        HORIZON_SCOPE("applicator grind inlet optics pivot release work",
                "feed treatment","deck_top parcel_half"),
        KILN("bin firebox hatch hinge inlet pivot release shelf_max shelf_min work",
                "discharge feed rack","arc_deg hand levels lift parcel_half pitch width piece_height piece_width"),
        LATEX_WORKS("bin drop inlet intake output pivot power rack_first rack_last release water work bowl_in bowl_out water_lip",
                "bowl_drop bowl_return discharge dry feed rack_0 rack_1 rack_2 side water","deck_top depth_step drop hook_y parcel_half planes press_width sheet_depth travel_y packet_depth receiver_top"),
        LUMBER_FACTORY("bin inlet pivot power release table_left table_right work",
                "discharge feed side","parcel_half"),
        MACHINE_SHOP("bin first inlet last pivot power release work handoff landing near_bin far_bin cutter",
                "chuck discharge feed side tool","parcel_half bar_radius bore_radius cutter_travel rail_top"),
        MILKING_PARLOUR("bin gate inlet pivot rack release trough_0 trough_1 trough_2 work",
                "return_path stall_0 stall_1 stall_2","arc_deg parcel_half rail_bottom"),
        PEARL_RECOVERY("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        POWER_LOOM("bin inlet pivot release shaft work",
                "discharge drive feed shuttle","parcel_half travel_y warp_top deck_top warp_width"),
        PRISM_VEIL("applicator inlet pivot release work",
                "feed treatment","contact_height deck_top parcel_half"),
        PULP_BEATER("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        QUARTZ_SPLITTER("bin inlet pivot release work",
                "discharge feed","contact_height deck_top parcel_half travel_y"),
        RECLAIMER("bin drum inlet pivot press release settle solids water work hopper wet_lip dry_lip press_in",
                "discharge feed organic side compact","parcel_half travel_y deck_top feed_top contact_height contact_stroke stroke_limit"),
        RELAY_STRIPPER("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        SINTERING_FURNACE("bin chute gas inlet lift mouth pivot power release turn work",
                "discharge feed outlet","parcel_half port_ceiling port_floor port_width travel_y"),
        SOUL_CONDENSER("applicator inlet pivot release work",
                "feed treatment","contact_height deck_top parcel_half"),
        SOUL_WINNOWER("bin inlet pivot release work",
                "discharge feed","contact_height deck_top parcel_half screen_travel travel_x"),
        SPRING_HOUSE("basin bin inlet pivot release spout work wet_min wet_max seep nozzle",
                "water","arc_deg parcel_half liner_y water_y"),
        STARFIRE_TEMPER("applicator carrier inlet pivot release work",
                "feed treatment","contact_height deck_top parcel_half travel_y"),
        STONEWORKS_YARD("bin drive inlet pivot release work",
                "advance discharge feed","deck_y parcel_half plunge travel_x"),
        STORM_GROUND("bin inlet pivot release work",
                "discharge feed","contact_height deck_top electrode_gap parcel_half travel_y"),
        VACUUM_FREEZER("bin inlet pivot release work",
                "discharge feed","deck_top parcel_half"),
        VOID_ANCHOR("applicator inlet pivot release work",
                "feed treatment","contact_height deck_top parcel_half travel_y");

        final List<String> points,runs,limits;
        boolean process() { return limits.contains("parcel_half"); }
        Kind(String points,String runs,String limits) {
            this.points=List.of(points.split(" "));
            this.runs=List.of(runs.split(" "));
            this.limits=List.of(limits.split(" "));
        }
    }

    record Run(List<Vec3> path,double length) {
        static Run of(List<Vec3> path) {
            check(path.size()>=2 && path.size()<=32,"Invalid path length");
            double total=0;
            for (int i=1;i<path.size();i++) {
                double span=path.get(i-1).distanceTo(path.get(i));
                check(span>1e-4,"Zero-length contact");
                total+=span;
            }
            return new Run(List.copyOf(path),total);
        }

        Vec3 at(double fraction) {
            double left=clamp(fraction,0,1)*length;
            for (int k=1;k<path.size();k++) {
                var a=path.get(k-1);
                var b=path.get(k);
                double span=a.distanceTo(b);
                if (left<=span) return a.lerp(b,left/span);
                left-=span;
            }
            return path.getLast();
        }
    }

    Vec3 at(String key) { return points.get(key); }
    Run run(String key) { return runs.get(key); }
    double limit(String key) { return limits.get(key); }
    int size() { return limits.get("size").intValue(); }
    static Vec3 cell(BlockPos offset) { return Vec3.atCenterOf(offset).scale(16); }

    boolean column(Vec3 centre) {
        if (kind!=Kind.RBMK) return false;
        var local=centre.subtract(at("column_origin"));
        double pitch=limit("pitch");
        return local.y==0 && local.x>=0 && local.z>=0 && local.x<size()*pitch && local.z<size()*pitch
                && local.x%pitch==0 && local.z%pitch==0;
    }

    private static Map<String,PhysicalRoute> cache;
    static void clear() { cache=null; }
    @Nullable static PhysicalRoute get(FormedMasterBlockEntity m) {
        if (cache==null) {
            var all=new HashMap<String,PhysicalRoute>();
            load(all,"physical_routes.json",false);
            load(all,"process_seats.json",true);
            cache=Map.copyOf(all);
        }
        var route=cache.get(m.definition().toString());
        return route!=null && route.model.equals(m.model())?route:null;
    }

    private static void load(Map<String,PhysicalRoute> entries,String file,boolean process) {
        var name=ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,file);
        try (var reader=Minecraft.getInstance().getResourceManager().openAsReader(name)) {
            read(JsonParser.parseReader(reader).getAsJsonObject()).forEach((key,value)->{
                if (value.kind.process()==process) entries.putIfAbsent(key,value);
            });
        } catch (IOException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Cannot read {}. Keeping native carriers.",name,ex);
        }
    }

    static Map<String,PhysicalRoute> read(JsonObject root) {
        fields(root,"version","routes");
        integer(root,"version",1,1);
        var routes=object(root,"routes");
        check(routes.size()<=512,"Too many mechanism paths");
        var result=new HashMap<String,PhysicalRoute>();
        for (var key:routes.keySet()) {
            try {
                result.put(identifier(key),one(object(routes,key)));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Ignoring invalid mechanism path for {}: {}",key,ex.getMessage());
            }
        }
        return Map.copyOf(result);
    }

    static PhysicalRoute one(JsonObject data) {
        fields(data,"model","kind","points","runs","limits");
        var kind=value(Kind.class,string(data,"kind"));
        var pts=object(data,"points");
        var paths=object(data,"runs");
        var values=object(data,"limits");
        check(pts.size()<=96 && paths.size()<=48 && values.size()<=64,"Excessive detail");
        check(pts.keySet().containsAll(kind.points) && paths.keySet().containsAll(kind.runs)
                && values.keySet().containsAll(kind.limits),"Incomplete mechanism geometry");
        var points=new HashMap<String,Vec3>();
        for (var k:pts.keySet()) points.put(k,WorkingBook.point(pts,k,1024));
        var runs=new HashMap<String,Run>();
        for (var k:paths.keySet()) {
            var a=array(paths,k);
            check(a.size()<=32,"Too many links");
            var path=new java.util.ArrayList<Vec3>();
            for (var p:a) {
                var xyz=p.getAsJsonArray();
                check(xyz.size()==3,"Expected XYZ");
                path.add(new Vec3(decimal(xyz.get(0),-1024,1024),decimal(xyz.get(1),-1024,1024),
                        decimal(xyz.get(2),-1024,1024)));
            }
            runs.put(k,Run.of(path));
        }
        var limits=new HashMap<String,Double>();
        for (var k:values.keySet()) limits.put(k,number(values,k,-1024,1024));
        for (var k:kind.limits) {
            double n=limits.get(k);
            boolean valid=switch (k) {
                case "hand" -> abs(n)==1;
                case "tower_step" -> n<0 && n>=-128;
                case "travel_x","travel_y" -> abs(n)>0 && abs(n)<=256;
                case "parcel_half" -> n>0 && n<=16;
                case "rows","columns","levels","width","height","planes","frames","rings","decks" ->
                        n>0 && n<=256 && n==rint(n);
                default -> k.endsWith("_deg")?abs(n)<=180:n>0;
            };
            check(valid,"Invalid range for "+k);
        }
        var route=new PhysicalRoute(identifier(string(data,"model")),kind,Map.copyOf(points),
                Map.copyOf(runs),Map.copyOf(limits));
        if (kind==Kind.RECLAIMER) check(route.limit("contact_stroke")==4 && route.limit("stroke_limit")==5
                && route.limit("deck_top")==16 && route.limit("contact_height")==3 && route.limit("parcel_half")==1.5
                && route.limit("travel_y")==-5 && route.at("work").y==17.5,"Invalid press contact");
        if (kind==Kind.CLONING_VAT) check(route.limit("feed_lift_max")==2 && route.limit("travel_y")==14
                && route.limit("parcel_half")==1.5,"Invalid incubator stroke");
        if (kind==Kind.DEEP_BORE) check(route.limit("head_radius")<=7.5 && route.limit("parcel_half")==1.5
                && route.run("discharge").path().getFirst().equals(route.at("release")),"Invalid bore outlet");
        if (kind==Kind.GRAND_ASSEMBLY) check(route.limit("pitch")==2.5 && route.limit("rows")==6
                && route.limit("columns")==6 && route.limit("piece_width")==2 && route.limit("contact_stroke")==4
                && abs(route.limit("press_top")-13.6)<.001 && abs(route.limit("claw_limit")-4.8)<.001
                && route.limit("travel_y")==-5 && route.limit("deck_top")==14
                && route.at("grid_first").equals(new Vec3(17.75,15,1.75))
                && route.at("grid_last").equals(new Vec3(30.25,15,14.25)),"Invalid assembly grid");
        if (kind==Kind.GREAT_CAULDRON) check(route.limit("park_deg")==12 && route.limit("parcel_half")==1.5
                && route.run("feed").path().getLast().equals(route.at("lip")),"Invalid cauldron reach");
        if (kind==Kind.WINDMILL) {
            check(route.limit("radius")>=24 && route.limit("radius")<=144 && route.limit("tower_sections")<=4
                    && route.limit("tower_sections")==rint(route.limit("tower_sections"))
                    && route.limit("frames")<=4 && route.limit("frame_step")<=32,"Invalid sail envelope");
        }
        if (kind==Kind.FUSION_REACTOR) {
            check(route.limit("rings")<=3 && route.limit("ring_step")==16
                    && route.limit("plasma_radius")<=20 && route.limit("plasma_half_height")<=4,"Invalid coil span");
        }
        if (HandMotion.supports(route)) {
            var work=route.at("work");
            var path=route.run("feed").path();
            boolean therapy=route.run("treatment")!=null;
            var next=route.run(therapy?"treatment":"discharge").path();
            check(path.getFirst().equals(route.at("inlet")) && path.getLast().equals(work)
                    && next.getFirst().equals(work)
                    && next.getLast().equals(route.at(therapy?"applicator":"bin"))
                    && therapy==(route.at("bin")==null)
                    && abs(work.y-route.limit("parcel_half")-route.limit("deck_top"))<1e-5,
                    "Discontinuous stroke surfaces");
            if (kind==Kind.STORM_GROUND || kind==Kind.QUARTZ_SPLITTER || kind==Kind.VOID_ANCHOR
                    || kind==Kind.DESCENT_RIG || kind==Kind.STARFIRE_TEMPER) {
                double separation=route.limit("contact_height")-work.y-route.limit("parcel_half");
                check(abs(separation-route.limits.getOrDefault("electrode_gap",0d))<1e-5,
                        "Incorrect tool or electrical gap");
            }
        }
        if (kind==Kind.KILN) {
            int width=(int)route.limit("width");
            check(width>=1 && width<=5 && route.limit("levels")==4*width && route.limit("pitch")==8
                    && route.limit("lift")==4 && route.limit("piece_width")<=6.72 && route.limit("piece_height")<=3.8
                    && route.at("shelf_max").distanceTo(route.at("shelf_min")
                            .add(16*width-8,16*width-4,16*width-8))<1e-5,"Invalid shelf grid");
        }
        if (kind==Kind.BLOOMERY) {
            int height=(int)route.limit("levels");
            check(height>=3 && height<=8 && route.limit("pitch")==16 && route.limit("travel_y")<0
                    && route.at("tap").add(0,16,0).equals(route.at("work"))
                    && route.at("work").add(0,height*16,0).equals(route.at("inlet")),"Invalid hearth depth");
        }
        if (LineMotion.supports(route)) LineMotion.checkSeats(route);
        if (StoreMotion.supports(route)) StoreMotion.checkSeats(route);
        if (kind==Kind.FIELD_GANTRY || kind==Kind.GREENHOUSE) WorkRig.checkGrid(route);
        if (kind==Kind.EVAPORATION_TOWER) BrineColumn.check(route);
        if (kind==Kind.GAS_WASH_PLANT || kind==Kind.CATALYTIC_PLANT || kind==Kind.DISSOLVING_PLANT)
            ReagentDrive.check(route);
        if (kind==Kind.RBMK) {
            int n=integer(values,"size",3,19);
            var origin=route.at("column_origin");
            check(route.limit("pitch")==16 && route.at("column_last").equals(origin.add((n-1)*16,0,(n-1)*16))
                    && route.at("lid_origin").equals(origin.add(0,16,0)) && route.limit("grab_radius")<8
                    && route.limit("rail_y")>route.limit("travel_y") && route.limit("travel_y")>route.limit("lid_y"),
                    "Invalid column array or crane clearance");
        }
        return route;
    }
}
