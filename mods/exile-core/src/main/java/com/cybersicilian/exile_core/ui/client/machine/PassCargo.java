package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Separate the successful leg list from the remainder still on a machine.
 * A retry may deliver a previous cut without a second trip to the crop. */
final class PassCargo {
    enum Flow { SUPPLY, DELIVERED, HELD, RETURN }
    record Load(BlockPos at,Goods goods,Flow flow) {}
    final List<Load> waiting;
    private final Predicate<BlockPos> inside;
    private final long start;
    private final int period;
    private Job last;
    private List<Load> paid=List.of();

    PassCargo(CompoundTag sample,Predicate<BlockPos> inside) {
        this.inside=inside;
        start=sample.contains("start",Tag.TAG_LONG)?sample.getLong("start"):-1;
        period=sample.getInt("period");
        var list=new ArrayList<Load>();
        var data=sample.getList("waiting",Tag.TAG_COMPOUND);
        for (int i=0;i<data.size();i++) {
            var e=data.getCompound(i);
            var at=WorkRig.address(e,"at");
            if (at==null || !inside.test(at)) continue;
            var goods=goods(e.getString("item"),e.getInt("count"));
            if (goods.empty()) continue;
            list.add(new Load(at,goods,e.getBoolean("returning")?Flow.RETURN:Flow.HELD));
        }
        waiting=List.copyOf(list);
    }

    static Goods goods(String key,int count) {
        var id=ResourceLocation.tryParse(key);
        if (id==null || count<=0) return Goods.EMPTY;
        var item=BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) return Goods.EMPTY;
        var stack=new ItemStack(item.get());
        return stack.isEmpty()?Goods.EMPTY:new Goods(stack,count);
    }

    List<Load> paid(WorkshopFrame f) {
        if (!f.current || start<0 || f.job.start()!=start || f.job.period()!=period) return List.of();
        if (last!=f.job) {
            var list=new ArrayList<Load>();
            for (var leg:f.job.legs()) {
                if (leg.cargo().empty() || !inside.test(leg.offset())) continue;
                list.add(new Load(leg.offset(),leg.cargo(),leg.outward()?Flow.DELIVERED:Flow.SUPPLY));
            }
            paid=List.copyOf(list);
            last=f.job;
        }
        return paid;
    }

    /** Contact area is finite. Group matching units by component, show one
     * stack per visible seat, leave excess enclosed. No extra item stands in. */
    static final class Rack {
        private final List<Goods> slots=new ArrayList<>();
        private final int capacity;
        Rack(int n) { capacity=n; }
        void add(Goods g) {
            if (g.empty()) return;
            for (int i=0;i<slots.size();i++) {
                Goods q=slots.get(i);
                if (q.matches(g.sample())) {
                    slots.set(i,new Goods(q.sample(),(int)min(Integer.MAX_VALUE,(long)q.units()+g.units())));
                    return;
                }
            }
            if (slots.size()<capacity) slots.add(g);
        }
        boolean empty() { return slots.isEmpty(); }
        void draw(WorkshopFrame f,Vec3 floor,double width,double depth,double height) {
            if (empty()) return;
            int cols=(int)ceil(sqrt(slots.size()*width/depth));
            cols=clamp(cols,1,slots.size());
            int rows=(slots.size()+cols-1)/cols;
            double dx=width/cols,dz=depth/rows;
            double side=min(dx,dz)*.92;
            for (int i=0;i<slots.size();i++) {
                var g=slots.get(i);
                double dy=min(height,side*(1+.16*min(4,g.units()-1)));
                var p=floor.add((i%cols+.5-cols*.5)*dx,dy*.5,(i/cols+.5-rows*.5)*dz);
                f.place(g,p,side,dy,side,0,0,false);
            }
        }
    }
}
