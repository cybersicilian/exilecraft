package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile.rules.units.RotaryDrive;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.PaidLanes;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** Immutable presentation data decoded once per replaced master snapshot.
 * Job identity, material lots and the fitted hardware have different lifetimes. */
public record StrokeStock(List<Goods> inputs, List<PaidLanes.Lane> lanes, Goods screen,
                          Goods vessel, boolean free, boolean washed, String drive, double assisted, Cooling cooling) {
    /** The fitted tray can outlive a job or stay occupied at zero heat.
     * Read the same six output slots and 100 heat units as SinterTools. */
    public record Cooling(List<Goods> lots, double heat) {
        private static final Cooling NONE=new Cooling(List.of(),0);

        static Cooling read(CompoundTag data,HolderLookup.Provider registry) {
            if (!data.contains("sinter_cooling",Tag.TAG_COMPOUND)) return NONE;
            var tray=FormedStock.read(data,"sinter_cooling",6,registry);
            if (tray.table().isEmpty()) return NONE;
            var batch=new ProcessWork.Batch();
            for (var stack:tray.table()) batch.add(stack);
            return new Cooling(batch.view(),Math.clamp(data.getInt("sinter_heat"),0,100)/100.);
        }

        public boolean occupied() { return !lots.isEmpty(); }
    }

    public StrokeStock(List<Goods> inputs,List<PaidLanes.Lane> lanes,Goods screen,
                       Goods vessel,boolean free,boolean washed,String drive,double assisted) {
        this(inputs,lanes,screen,vessel,free,washed,drive,assisted,Cooling.NONE);
    }

    public static StrokeStock simple(Job job) {
        return new StrokeStock(job.inputs(),List.of(),Goods.EMPTY,Goods.EMPTY,false,false,"",0);
    }

    public static StrokeStock read(CompoundTag data,Job job,HolderLookup.Provider registry) {
        var details=data.getCompound(ProcessWork.JOB);
        var lanes=PaidLanes.read(data,job);
        var inputs=lanes.isEmpty()?job.inputs():lanes.stream().map(PaidLanes.Lane::input).toList();
        int credit=details.getInt("assisted_rpm_ticks");
        String drive=details.getString("drive");
        double assisted=drive.equals("crank") && credit>0 && credit<RotaryDrive.REVOLUTION
                ?credit/(double)RotaryDrive.REVOLUTION:0;
        return new StrokeStock(inputs,lanes,stored(data,"stroke_screen",registry),
                stored(data,"stroke_rinse",registry),details.getBoolean("free") || data.getBoolean("stroke_free"),
                details.getBoolean("wash") && !job.reagents().isEmpty(),drive,assisted,Cooling.read(data,registry));
    }

    static Goods stored(CompoundTag data,String key,HolderLookup.Provider registry) {
        if (!data.contains(key,Tag.TAG_COMPOUND)) return Goods.EMPTY;
        var stack=ItemStack.parseOptional(registry,data.getCompound(key));
        return stack.isEmpty()?Goods.EMPTY:new Goods(stack,stack.getCount());
    }
}
