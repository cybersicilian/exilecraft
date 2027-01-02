package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** The chamber, intake and storage mechanisms project existing contents.
 * A transfer clock is never a licence to construct a second inventory. */
final class StoreMotion {
    private StoreMotion() {}

    static boolean supports(PhysicalRoute r) {
        return switch(r.kind()) {
            case GRAIN_SILO, CURING_CHAMBER, SPRING_HOUSE, FISH_WEIR -> true;
            default -> false;
        };
    }

    static void checkSeats(PhysicalRoute r) {
        boolean valid=switch(r.kind()) {
            case SPRING_HOUSE -> r.at("wet_min").y==r.limit("liner_y") && r.at("wet_max").y==r.limit("water_y")
                    && r.limit("liner_y")<r.limit("water_y") && r.limit("water_y")<15
                    && r.at("wet_max").x>r.at("wet_min").x && r.at("wet_max").z>r.at("wet_min").z;
            case CURING_CHAMBER -> r.limit("loft_step")==48 && r.limit("lofts")==4 && r.limit("hooks")==4;
            case FISH_WEIR -> r.at("bin").y==r.limit("deck_top")+r.limit("parcel_half")
                    && r.at("release").equals(r.at("bin").add(0,r.limit("travel_y"),0))
                    && r.at("inlet").y-r.limit("parcel_half")>r.limit("rim_top");
            case GRAIN_SILO -> (r.limit("height")==48 || r.limit("height")==80 || r.limit("height")==112)
                    && r.limit("travel_y")>=r.limit("gate_lift") && r.limit("gate_lift")>=4.5
                    && r.limit("bucket_half")<=1.25 && r.limit("parcel_half")*2<r.limit("opening_height")
                    && r.limit("parcel_half")*2<r.limit("throat_width") && r.at("sight_top").y>r.at("sight_base").y
                    && r.run("bucket").path().getFirst().equals(r.at("bucket_low"))
                    && r.run("bucket").path().getLast().equals(r.at("bucket_low"))
                    && r.run("bucket").path().get(1).equals(r.at("bucket_high"));
            default -> false;
        };
        InstrumentBook.check(valid,"Invalid storage surfaces");
    }

    static List<Goods> read(FormedMasterBlockEntity m,PhysicalRoute route) {
        if (m.getLevel()==null) return List.of();
        var data=m.data();
        var registry=m.getLevel().registryAccess();
        if (route.kind()==PhysicalRoute.Kind.GRAIN_SILO) {
            var silo=data.getCompound("silo");
            int n=silo.getInt("count");
            if (n<=0) return List.of(); // Remembering a locked kind is not grain.
            var item=ItemStack.parseOptional(registry,silo.getCompound("kind"));
            return item.isEmpty()?List.of():List.of(new Goods(item,n));
        }
        if (route.kind()!=PhysicalRoute.Kind.FISH_WEIR) return List.of();
        var basket=data.getList("basket",Tag.TAG_COMPOUND);
        if (basket.size()>9) return List.of();
        var items=new ArrayList<Goods>(basket.size());
        for (int i=0;i<basket.size();i++) {
            var stack=ItemStack.parseOptional(registry,basket.getCompound(i));
            if (!stack.isEmpty()) items.add(new Goods(stack,stack.getCount()));
        }
        return List.copyOf(items);
    }

    static boolean replaces(PhysicalRoute r,String model) {
        return switch(r.kind()) {
            case FISH_WEIR -> model.endsWith("/fish_weir_catch");
            case SPRING_HOUSE -> model.endsWith("/spring_house_stream");
            case GRAIN_SILO -> model.equals(r.model()+"_grain");
            default -> false;
        };
    }

    static float slide(FormedMasterBlockEntity m,PhysicalRoute r,String model,float step,long tick,float partial) {
        var a=ActivityState.of(m);
        if (a==null) return 0;
        if (r.kind()==PhysicalRoute.Kind.GRAIN_SILO && model.endsWith("_counterweight"))
            return (float)(step*GrainTower.gate(a,tick,partial));
        if (r.kind()==PhysicalRoute.Kind.FISH_WEIR && model.endsWith("_float")) {
            var signal=a.latest(tick,"weir_lift");
            if (signal==null || !BlockPos.ZERO.equals(signal.from()) || signal.count()<1) return 0;
            return (float)(step*TrapBasket.lift(signal,tick,partial));
        }
        return Float.NaN;
    }

    static CarrierPose draw(WorkshopFrame f) {
        return switch(f.route.kind()) {
            case CURING_CHAMBER -> f.activity.hooks==null?CarrierPose.PARKED:
                    f.activity.hooks.cowl(f.tick,f.partial,f.reduced);
            case GRAIN_SILO -> GrainTower.draw(f);
            case SPRING_HOUSE -> SpringFlow.draw(f);
            case FISH_WEIR -> TrapBasket.draw(f);
            default -> throw new IllegalStateException("Unexpected store");
        };
    }
}
