package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.PhysicalRoute.cell;
import static java.lang.Math.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * One decoded optional game bridge sample. The game port enumerates world axes,
 * so a column is located by its supplied local cell, never by list index.
 * The array is built on receipt. Only the visible rows are visited by the renderer.
 */
final class ColumnDeck {
    private static final Set<String> STATUS=Set.of("cold","running","hot","scrammed","too_big");
    record Probe(BlockPos pos,Vec3 lid,int flags) {
        int kind() { return flags&15; }
        boolean covered() { return (flags&16)!=0; }
        boolean wet() { return (flags&32)!=0; }
        boolean boiling() { return (flags&64)!=0; }
        boolean input() { return (flags&128)!=0; }
        boolean output() { return (flags&256)!=0; }
        int count() { return flags>>>9&3; }
        int setting() { return flags>>>11&127; }
        int heat() { return flags>>>18; }
        boolean adjustable() { return kind()==2 || kind()==3; }
        boolean hatch() { return covered() && (kind()==1 || kind()==8 || kind()==9); }
    }

    record Rack(BlockPos pos,Vec3 top,ResourceLocation[] slots) {
        Vec3 socket(int slot) { return top.add(((slot&3)-1.5)*3.5,1.1,slot<4?-3.2:3.2); }
        boolean occupied(int slot) { return slots[slot]!=null; }
    }

    record Transfer(ActivityPulse pulse,@Nullable Probe source,@Nullable Probe target,@Nullable Rack rack) {
        boolean manual() { return rack==null; }
        private static Vec3 grip(Probe column) { return column.lid.add(0,3.1,0); }
        Vec3 start() {
            if (source!=null) return grip(source);
            return manual()?grip(target).add(0,9,0):rack.socket(pulse.slot()).add(0,1.8,0);
        }
        Vec3 end() {
            if (target!=null) return grip(target);
            return manual()?grip(source).add(0,9,0):rack.socket(pulse.slot()).add(0,1.8,0);
        }
    }

    final PhysicalRoute route;
    final String status;
    final int size,limit,condensate,capacity;
    final Vec3 origin;
    final Probe[] grid;
    final Map<BlockPos,Rack> racks;
    final List<Rack> ordered;
    final double setting;
    final double firstTravel;
    final int hot;
    final int populated;

    private ColumnDeck(PhysicalRoute route,CompoundTag data,Probe[] grid,Map<BlockPos,Rack> racks) {
        this.route=route;
        this.size=route.size();
        this.status=data.getString("status");
        this.limit=data.getInt("limit");
        this.capacity=data.getInt("capacity");
        this.condensate=data.getInt("condensate");
        this.origin=route.at("column_origin");
        this.grid=grid;
        this.racks=Map.copyOf(racks);
        this.ordered=racks.values().stream().sorted(java.util.Comparator.comparingLong(r->r.pos().asLong())).toList();
        firstTravel=max(route.limit("travel_y"),ordered.stream().mapToDouble(r->r.top().y+12).max().orElse(0));
        int count=0,sum=0,heat=0,present=0;
        for (var c:grid) if (c!=null) {
            present++;
            if (c.adjustable()) { count++;sum+=c.setting(); }
            heat=max(heat,c.heat());
        }
        hot=heat;
        populated=present;
        setting=count==0?0:sum/(100.*count);
    }

    /** Reading order does not matter. Inconsistent snapshots fail as a whole. */
    @Nullable static ColumnDeck read(PhysicalRoute route,CompoundTag data) {
        if (route.kind()!=PhysicalRoute.Kind.RBMK || data.getInt("size")!=route.size()
                || !STATUS.contains(data.getString("status")) || data.getInt("limit")<=0
                || data.getInt("capacity")<=0 || data.getInt("condensate")<0
                || !data.contains("cells",Tag.TAG_LONG_ARRAY) || !data.contains("readings",Tag.TAG_INT_ARRAY)
                || !data.contains("racks",Tag.TAG_LONG_ARRAY) || !data.contains("slots",Tag.TAG_INT_ARRAY)) return null;
        var cells=data.getLongArray("cells");
        var readings=data.getIntArray("readings");
        var grid=new Probe[route.size()*route.size()];
        if (cells.length!=readings.length || cells.length>grid.length) return null;
        for (int i=0;i<cells.length;i++) {
            var pos=BlockPos.of(cells[i]);
            int index=index(route,pos);
            var probe=new Probe(pos,cell(pos).add(0,route.limit("lid_y")-route.at("column_origin").y,0),readings[i]);
            if (index<0 || grid[index]!=null || probe.kind()<1 || probe.kind()>10
                    || (probe.adjustable() && probe.setting()>100)) return null;
            grid[index]=probe;
        }
        var at=data.getLongArray("racks");
        var slots=data.getIntArray("slots");
        var names=data.getList("palette",Tag.TAG_STRING);
        if (at.length>16 || slots.length!=at.length*8 || names.size()>128) return null;
        var palette=new ResourceLocation[names.size()+1];
        for (int i=0;i<names.size();i++) {
            palette[i+1]=ResourceLocation.tryParse(names.getString(i));
            if (palette[i+1]==null) return null;
        }
        var racks=new HashMap<BlockPos,Rack>();
        for (int i=0;i<at.length;i++) {
            var pos=BlockPos.of(at[i]);
            if (!near(route,pos) || racks.containsKey(pos)) return null;
            var ids=new ResourceLocation[8];
            for (int k=0;k<8;k++) {
                int slot=slots[i*8+k];
                if (slot<0 || slot>=palette.length) return null;
                ids[k]=palette[slot];
            }
            racks.put(pos,new Rack(pos,cell(pos).add(0,8,0),ids));
        }
        return new ColumnDeck(route,data,grid,racks);
    }

    static boolean near(PhysicalRoute route,BlockPos pos) {
        return pos!=null && pos.distSqr(BlockPos.ZERO)<=pow(route.limit("service_reach")/16,2);
    }

    private static int index(PhysicalRoute route,BlockPos pos) {
        if (pos==null) return -1;
        var centre=cell(pos);
        if (!route.column(centre)) return -1;
        var off=centre.subtract(route.at("column_origin"));
        return (int)(off.z/16)*route.size()+(int)(off.x/16);
    }

    @Nullable Probe column(BlockPos pos) {
        int k=index(route,pos);
        return k<0?null:grid[k];
    }

    /** Only positions, directions and slots confirmed by the bridge can move.
     * Sealed work uses its own indicator and never borrows a crane. */
    @Nullable Transfer transfer(ActivityPulse e) {
        if (e.count()<1 || e.item()==null || e.from()==null || e.to()==null || e.from().equals(e.to())) return null;
        var a=column(e.from());
        var b=column(e.to());
        var rack=e.via()==null?null:racks.get(e.via());
        boolean valid=switch(e.type()) {
            case "rbmk_spent" -> rack!=null && e.slot()==-1 && a!=null && a.kind()==1 && b!=null && b.kind()==9;
            case "rbmk_load" -> rack!=null && e.slot()>=0 && e.slot()<4 && e.from().equals(e.via())
                    && b!=null && b.kind()==1;
            case "rbmk_unload" -> rack!=null && e.slot()>=4 && e.slot()<8 && e.to().equals(e.via())
                    && a!=null && a.kind()==9;
            case "rbmk_hand_in" -> e.via()==null && e.slot()==-1 && b!=null && b.hatch()
                    && e.from().equals(e.to().above());
            case "rbmk_hand_out" -> e.via()==null && e.slot()==-1 && a!=null && a.hatch()
                    && e.to().equals(e.from().above());
            default -> false;
        };
        if (!valid || a!=null && !a.hatch() || b!=null && !b.hatch()) return null;
        return new Transfer(e,a,b,rack);
    }

    List<Transfer> transfers(List<ActivityPulse> events) {
        if (events.isEmpty()) return List.of();
        var accepted=new ArrayList<Transfer>();
        for (var e:events) {
            var next=transfer(e);
            if (next!=null) accepted.add(next);
        }
        return List.copyOf(accepted);
    }
}
