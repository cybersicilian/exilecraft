package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One incoming shelf. The hatch keeps its item, model, components and
 * lighting. Only its position changes. Older, merged or inaccessible stacks
 * retain their native arrival and no second copy is drawn by the master. */
public final class KilnTray {
    private static final Map<KilnHatchBlockEntity,WeakReference<FormedMasterBlockEntity>> LINKS=new WeakHashMap<>();
    final int ordinal;
    final Vec3 place;
    final Vec3 settled;
    final Vec3 offset;
    final ItemStack item;
    final double slide;

    static void clear() { LINKS.clear(); }

    static void attach(FormedMasterBlockEntity m,ActivityState a) {
        if (ThermalMotion.cell(m,a) instanceof KilnHatchBlockEntity cell)
            LINKS.put(cell,new WeakReference<>(m));
    }

    private KilnTray(int ordinal,Vec3 position,Vec3 settled,ItemStack item,double slide,
                     PhysicalRoute r,int turns) {
        this.ordinal=ordinal;
        this.place=position;
        this.settled=settled;
        this.item=item;
        this.slide=slide;
        Vec3 d=position.subtract(r.at("hatch"));
        for (int turn=0;turn<turns;turn++) d=new Vec3(-d.z,d.y,d.x);
        offset=d.scale(1/16.).add(.5,.5,.5);
    }

    /** Checked again on the native renderer. A chunk can have been dropped,
     * reformed or replaced between rendering the master and the hatch. */
    @Nullable public static KilnTray current(KilnHatchBlockEntity hatch,float partial) {
        var ref=LINKS.get(hatch);
        var m=ref==null?null:ref.get();
        if (m==null || m.getLevel()!=hatch.getLevel() || m.isRemoved() || m.getLevel()==null
                || !m.getLevel().hasChunkAt(m.getBlockPos()) || m.getLevel().getBlockEntity(m.getBlockPos())!=m)
            return null;
        var a=ActivityState.of(m);
        if (ThermalMotion.cell(m,a)!=hatch) return null;
        return incoming(hatch,a,m.getLevel().getGameTime(),partial);
    }

    @Nullable public Vec3 shift(int seat,ItemStack stack) {
        return seat==ordinal && ItemStack.isSameItemSameComponents(item,stack)?offset:null;
    }

    /** The room is ordered in world X, Z and Y after rotation. The hinge
     * reverses on a mirror. The stored order never does. */
    static Vec3 local(PhysicalRoute r,int index,int turn) {
        int width=2*(int)r.limit("width");
        int x=index%width,z=index/width%width,y=index/(width*width);
        for(int i=0;i<(turn&3);i++) {
            int old=x;
            x=z;
            z=width-1-old;
        }
        return r.at("shelf_min").add(x*r.limit("pitch"),y*r.limit("lift"),z*r.limit("pitch"));
    }

    @Nullable static KilnTray incoming(KilnHatchBlockEntity be,ActivityState a,long tick,float partial) {
        var e=a.latest(tick,"kiln_load");
        if (net.minecraft.client.Minecraft.getInstance().options.screenEffectScale().get()<=.05
                || e==null || e.slot()<0 || e.count()<1 || e.item()==null || e.value()<0
                || !ThermalMotion.matches(e,a,true) || be.box()==null || !Float.isFinite(partial)
                || be.lit() || be.pieceCount()!=a.sample.getInt("count")) return null;
        var unload=a.latest(tick,"kiln_out");
        if (unload!=null && unload.serial()>e.serial()) return null;
        var r=a.route;
        int width=(int)r.limit("width");
        int room=16*width*width*width;
        if (e.value()>=room || e.slot()>=be.pieces().size()) return null;
        int seat=(int)e.value(),begin=0,used=0;
        for (int i=0;i<be.pieces().size() && used<room;i++) {
            if (i==e.slot()) begin=used;
            used+=min(16,be.pieces().get(i).getCount());
        }
        ItemStack s=be.pieces().get(e.slot());
        if (s.isEmpty() || seat<begin || seat>=begin+min(16,s.getCount()) || seat>=used
                || !BuiltInRegistries.ITEM.getKey(s.getItem()).equals(e.item())) return null;
        var destination=local(r,seat,a.turn);
        // If any already occupied space cuts the approach, leave the
        // native item in its real seat and operate the hatch only.
        var inside=r.at("work");
        var turn=new Vec3(inside.x,destination.y,inside.z);
        var across=new Vec3(destination.x,destination.y,inside.z);
        if (!clear(r,seat,used,a.turn,inside,turn,across,destination)) return null;
        double t=e.fraction(tick,partial);
        if (t>=.878) return null;
        double slide=during(t,.16,.87);
        var p=t<.45?r.run("feed").at(during(t,.16,.45))
                :t<.61?inside.lerp(turn,during(t,.45,.61))
                :t<.74?turn.lerp(across,during(t,.61,.74))
                :across.lerp(destination,during(t,.74,.87));
        return new KilnTray(seat,p,destination,s,slide,r,a.turn&3);
    }

    private static boolean clear(PhysicalRoute r,int seat,int used,int turns,Vec3... path) {
        var mouth=r.at("hatch");
        double w=r.limit("piece_width"),h=r.limit("piece_height");
        for (int i=0;i<used;i++) {
            if(i==seat) continue;
            var slot=local(r,i,turns);
            var from=mouth;
            for (var to:path) {
                if (slot.x>min(from.x,to.x)-w && slot.x<max(from.x,to.x)+w
                        && slot.y>min(from.y,to.y)-h && slot.y<max(from.y,to.y)+h
                        && slot.z>min(from.z,to.z)-w && slot.z<max(from.z,to.z)+w) return false;
                from=to;
            }
        }
        return true;
    }
}
