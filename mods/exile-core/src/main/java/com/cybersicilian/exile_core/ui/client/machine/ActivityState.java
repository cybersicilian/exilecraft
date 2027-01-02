package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.HashMap;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An immutable reading per published payload plus its finite event window.
 * The server owns progress. Only the event subset changes between packets. */
final class ActivityState {
    private static final Map<FormedMasterBlockEntity,ActivityState> CURRENT=new WeakHashMap<>();
    final PhysicalRoute route;
    final CompoundTag data;
    final CompoundTag sample;
    final @Nullable ColumnDeck columns;
    final List<LatexRack.Batch> sheets;
    final List<com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods> store;
    final @Nullable HookPose hooks;
    final @Nullable WorkRig rig;
    final int turn;
    final AABB bounds;
    final String status;
    private final boolean timed;
    private long tick=Long.MIN_VALUE;
    private List<ActivityPulse> events=List.of();
    private List<ColumnDeck.Transfer> transfers=List.of();
    private final Map<Long,Optional<CraneReach.Height>> flights=new HashMap<>();

    static void reset() {
        CURRENT.clear();
        KilnTray.clear();
        PhysicalRoute.clear();
    }

    @Nullable static ActivityState of(FormedMasterBlockEntity m) {
        var route=PhysicalRoute.get(m);
        if (route==null) return null;
        var previous=CURRENT.get(m);
        if (previous!=null && previous.route==route && previous.data==m.data()
                && previous.turn==m.rotation()) return previous;
        var snapshot=new ActivityState(m,route);
        CURRENT.put(m,snapshot);
        return snapshot;
    }

    private ActivityState(FormedMasterBlockEntity m,PhysicalRoute path) {
        data=m.data();
        route=path;
        turn=m.rotation();
        sample=MachineActivity.state(data);
        store=StoreMotion.read(m,route);
        hooks=route.kind()==PhysicalRoute.Kind.CURING_CHAMBER && "curing".equals(sample.getString("kind"))
                ?new HookPose(this):null;
        if (route.kind()==PhysicalRoute.Kind.KILN) KilnTray.attach(m,this);
        timed=data.getCompound("mechanism").contains("events",Tag.TAG_LIST);
        status=sample.getString("status");
        rig=WorkRig.read(m,this);
        columns=ColumnDeck.read(route,sample);
        sheets=route.kind()==PhysicalRoute.Kind.LATEX_WORKS?LatexRack.read(data):List.of();
        var box=new AABB(m.getBlockPos());
        for (var point:route.points().values()) box=include(m,box,point);
        if (route.kind()==PhysicalRoute.Kind.WINDMILL) {
            double radial=route.limit("radius")+route.limit("frames")*route.limit("frame_step");
            for (int side:new int[]{-1,1}) box=include(m,box,route.at("hub").add(radial*side,radial*side,0));
            box=include(m,box,route.at("spur").add(0,route.limit("tower_sections")*route.limit("tower_step"),0));
        }
        if (route.kind()==PhysicalRoute.Kind.FUSION_REACTOR) {
            int rings=Math.clamp(sample.getInt("rings"),1,(int)route.limit("rings"));
            box=include(m,box,route.at("coil").add(0,(rings-1)*route.limit("ring_step"),0));
        }
        if (rig instanceof BlanketDrive blanket && blanket.rows>0)
            box=include(m,box,route.at("pivot").add(0,6,16*blanket.rows));
        if (hooks!=null) box=include(m,box,route.at("work").add(0,route.limit("loft_step")
                *Math.clamp(sample.getInt("lofts"),0,(int)route.limit("lofts")),0));
        if (route.kind()==PhysicalRoute.Kind.TELEPORTER_PAD) {
            int decks=Math.clamp(sample.getInt("decks"),0,(int)route.limit("decks"));
            if (decks>0) box=include(m,box,route.at("extension_min").add(route.limit("deck_step")*decks,0,48));
        }
        if (columns!=null) for (var rack:columns.racks.values()) {
            box=include(m,box,rack.top());
            double top=columns.firstTravel+(columns.ordered.size()==1?48:(columns.ordered.size()-1)*24)
                    +route.limit("rail_y")-route.limit("travel_y")+3;
            box=include(m,box,new Vec3(rack.top().x,top,rack.top().z));
        }
        for (var run:route.runs().values()) for (var point:run.path()) box=include(m,box,point);
        bounds=box.inflate(1.25);
    }

    /** Rotate once, about the controller centre. This is only for world queries
     * and culling. The submitted vertices remain in pattern coordinates. */
    static BlockPos world(FormedMasterBlockEntity m,BlockPos cell) {
        int x=cell.getX(),z=cell.getZ();
        for (int i=0;i<(m.rotation()&3);i++) {
            int old=x;
            x=-z;
            z=old;
        }
        return m.getBlockPos().offset(x,cell.getY(),z);
    }

    private static AABB include(FormedMasterBlockEntity m,AABB box,Vec3 p) {
        for (int i=0;i<(m.rotation()&3);i++) p=new Vec3(16-p.z,p.y,p.x);
        var a=p.scale(1/16.).add(Vec3.atLowerCornerOf(m.getBlockPos()));
        return box.minmax(new AABB(a,a));
    }

    List<ActivityPulse> events(long now) {
        if (timed && now!=tick) {
            var current=ActivityPulse.read(data,now);
            if (!events.equals(current)) {
                events=current;
                transfers=columns==null?List.of():columns.transfers(events);
            }
            tick=now;
        }
        return events;
    }

    @Nullable ActivityPulse latest(long now,String type) {
        var list=events(now);
        ActivityPulse latest=null;
        for (var e:list) if (type.equals(e.type()) && (latest==null || e.serial()>latest.serial())) latest=e;
        return latest;
    }

    List<ColumnDeck.Transfer> transfers(long now) {
        events(now);
        return transfers;
    }

    @Nullable CraneReach.Height flight(FormedMasterBlockEntity master,ColumnDeck.Rack rack,
                                       @Nullable ColumnDeck.Transfer travel,int bay) {
        long token=travel==null?-1L-bay:travel.pulse().serial();
        return flights.computeIfAbsent(token,unused->
                Optional.ofNullable(CraneReach.height(master,columns,rack,travel,bay))).orElse(null);
    }

    double fill(String current,String maximum) {
        long available=sample.getLong(current),capacity=sample.getLong(maximum);
        return capacity>0?DriveScene.unit((double)available/capacity):0;
    }

    /** A timed preparation is allowed only while its public state is present.
     * After abort, an older start or a local button event cannot resurrect it. */
    double phase(long now,float partial) {
        if (!sample.contains("start",Tag.TAG_LONG) || !sample.contains("period",Tag.TAG_INT)) return -1;
        int duration=sample.getInt("period");
        long start=sample.getLong("start");
        if (start<0 || start>now || duration<=0 || now-start>=duration) return -1;
        return DriveScene.unit((now-start+Math.clamp(partial,0,1))/(double)duration);
    }
}
