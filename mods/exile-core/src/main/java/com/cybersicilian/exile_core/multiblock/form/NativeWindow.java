package com.cybersicilian.exile_core.multiblock.form;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;

/** Ephemeral visual state for an attached native machine. The original
 * controller alone owns the recipe, inventory, speed and operating state.
 * Observe the controller once, on one selected fitted part. Every hatch
 * independently shows the payloads that actually moved across that face. */
public final class NativeWindow {
    static final int ADVANCE=63;
    private static final String KEY="native_window";
    private static final int SCALE=240;
    private static final int MAX_DISTANCE=64;

    public record Port(BlockPos offset,Direction side) {
        private void save(CompoundTag tag,String name) {
            tag.putLong(name,offset.asLong());
            tag.putByte(name+"_side",(byte)side.get3DDataValue());
        }
        static Port read(CompoundTag tag,String name) {
            if (!tag.contains(name,Tag.TAG_LONG)) return null;
            var pos=BlockPos.of(tag.getLong(name));
            var side=Direction.from3DDataValue(tag.getByte(name+"_side"));
            return pos.distManhattan(BlockPos.ZERO)>MAX_DISTANCE || !side.getAxis().isHorizontal()?null:new Port(pos,side);
        }
    }

    public record Bed(String action,Port inlet,Port outlet,Port bay,List<ProcessWork.Goods> stock,
                      List<ProcessWork.Goods> products,List<FluidStack> wet,List<FluidStack> gases,
                      long released) {}

    private CompoundTag passing;
    private CompoundTag contents;
    private int prior,current;
    private long arrived=Long.MIN_VALUE;
    private Bed bed;
    private List<ProcessWork.Passage> incoming=List.of(),outgoing=List.of();

    CompoundTag passing() {
        if (passing==null) passing=new CompoundTag();
        return passing;
    }
    public Bed bed() { return bed; }
    public List<ProcessWork.Passage> incoming() { return incoming; }
    public List<ProcessWork.Passage> outgoing() { return outgoing; }
    public float phase(long tick,float partial) {
        if (tick==arrived && prior<current) return net.minecraft.util.Mth.lerp(partial,prior,current)/SCALE;
        return (float)current/SCALE;
    }

    void mark(int value,long now) {
        if (current==value) return;
        prior=current;
        current=Math.clamp(value,0,SCALE);
        arrived=now;
    }

    static void update(FormedPartBlockEntity part) {
        var level=part.getLevel();
        var state=part.getBlockState();
        level.sendBlockUpdated(part.getBlockPos(),state,state,Block.UPDATE_CLIENTS);
    }

    /** Position fits in a block event. Only topology or actual cargo changes
     * require a new description of the items. A newly tracking client receives
     * the complete current snapshot, including the position while stalled. */
    void apply(FormedPartBlockEntity part,CompoundTag description,float phase) {
        int next=Float.isFinite(phase)?Math.clamp(Math.round(phase*SCALE),0,SCALE):0;
        if (contents!=description) {
            contents=description;
            prior=current=next;
            update(part);
        } else if (current!=next) {
            current=next;
            part.getLevel().blockEvent(part.getBlockPos(),part.getBlockState().getBlock(),ADVANCE,next);
        }
    }

    void write(CompoundTag tag,long now) {
        var display=passing==null?new CompoundTag():ProcessWork.snapshot(passing,now,true);
        if (contents!=null) {
            display.put("bed",contents.copy());
            display.putInt("position",current);
        }
        if (!display.isEmpty()) tag.put(KEY,display);
    }

    static NativeWindow read(CompoundTag root,HolderLookup.Provider registry) {
        if (!root.contains(KEY,Tag.TAG_COMPOUND)) return null;
        var data=root.getCompound(KEY);
        var w=new NativeWindow();
        w.incoming=ProcessWork.Passage.all(data,registry,ProcessWork.ARRIVAL,ProcessWork.INTAKE);
        w.outgoing=ProcessWork.Passage.all(data,registry,ProcessWork.DISPATCH,ProcessWork.OUTFLOW);
        if (data.contains("bed",Tag.TAG_COMPOUND)) {
            var t=data.getCompound("bed");
            w.prior=w.current=Math.clamp(data.getInt("position"),0,SCALE);
            w.bed=new Bed(t.getString("action"),Port.read(t,"in"),Port.read(t,"out"),Port.read(t,"bay"),
                    ProcessWork.Job.goods(t,"input",registry),ProcessWork.Job.goods(t,"output",registry),
                    ProcessWork.Job.fluids(t,"fluid_in",registry),ProcessWork.Job.fluids(t,"fluid_out",registry),
                    t.getLong("released"));
        }
        return w;
    }

    static CompoundTag pack(HolderLookup.Provider registry,String action,Port in,Port out,Port bay,
                            ProcessWork.Batch input,ProcessWork.Batch output,long released) {
        var t=new CompoundTag();
        t.putString("action",action);
        if (bay!=null) bay.save(t,"bay");
        if (in!=null) in.save(t,"in");
        if (out!=null) out.save(t,"out");
        t.putLong("released",released);
        input.describe(t,"input","fluid_in",registry);
        output.describe(t,"output","fluid_out",registry);
        return t;
    }
}
