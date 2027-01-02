package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Read-only view of one completed operation and recent material transfers.
 * Counts are separate from the one-item appearance, so a batch need not fit
 * in an item stack. Never read this as inventory, payment or pending work.
 * No events are produced by slot probes, failed passes or recipe previews.
 */
public final class ProcessWork {
    private ProcessWork() {}
    public static final String JOB="process_view";
    public static final String INTAKE="process_liquid_in", OUTFLOW="process_liquid_out";
    public static final String ARRIVAL="process_in", DISPATCH="process_out";
    private static final int MAX_LANES=8;
    private static final int FLIGHT=10;
    private static final int MAX_KINDS=16;
    private static final int MAX_BYTES=2048;
    public enum Destination { TABLE, PLAYER, CHUTE, EFFECT }

    /** Discard stale effects when writing updates. Transfers are transient and
     * are never rehydrated after chunk reload. Keep live history for at most
     * one paid cycle, even if the recipe never runs again. */
    static CompoundTag snapshot(CompoundTag data,long now,boolean network) {
        if (!data.contains(JOB) && !data.contains(ARRIVAL) && !data.contains(DISPATCH)
                && !data.contains(INTAKE) && !data.contains(OUTFLOW)) return data.copy();
        var out=new CompoundTag();
        for (String key:data.getAllKeys()) {
            boolean transfer=key.equals(ARRIVAL) || key.equals(DISPATCH) || key.equals(INTAKE) || key.equals(OUTFLOW);
            if (transfer && !network) continue;
            if (key.equals(JOB) || transfer) {
                var event=data.getCompound(key);
                long dt=now-event.getLong("start");
                int life=transfer?FLIGHT:event.getInt("period");
                if (dt<0 || dt>=life) continue;
            }
            out.put(key,data.get(key).copy());
        }
        return out;
    }

    public record Goods(ItemStack sample, int units) {
        public static final Goods EMPTY=new Goods(ItemStack.EMPTY,0);
        public boolean empty() { return units<=0 || sample.isEmpty(); }
        public boolean matches(ItemStack item) { return !empty() && ItemStack.isSameItemSameComponents(sample,item); }
        public static Goods read(CompoundTag tag,HolderLookup.Provider registry) {
            if (!tag.contains("kind",Tag.TAG_COMPOUND) || tag.getInt("count")<1) return EMPTY;
            var sample=ItemStack.parseOptional(registry,tag.getCompound("kind"));
            return sample.isEmpty()?EMPTY:new Goods(sample,tag.getInt("count"));
        }
        private CompoundTag write(HolderLookup.Provider registry) {
            var t=new CompoundTag();
            if (empty()) return t;
            var look=sample.copyWithCount(1).save(registry);
            // Rich items can themselves contain whole inventories. Never copy
            // an oversized inventory into a process effect or invent a substitute.
            if (look.sizeInBytes()>MAX_BYTES) return t;
            t.put("kind",look);
            t.putInt("count",units);
            return t;
        }
    }

    public static final class Batch {
        private final List<Goods> goods = new ArrayList<>();
        private final List<FluidStack> fluids = new ArrayList<>();

        public Batch fluid(FluidStack fluid,int mb) {
            if (fluid.isEmpty() || mb<=0) return this;
            for (var held:fluids) if (FluidStack.isSameFluidSameComponents(held,fluid)) {
                held.setAmount(Math.clamp((long)held.getAmount()+mb,1,Integer.MAX_VALUE));
                return this;
            }
            if (fluids.size()<MAX_KINDS) fluids.add(fluid.copyWithAmount(mb));
            return this;
        }

        private void saveFluids(CompoundTag record,String key,HolderLookup.Provider registry) {
            if (fluids.isEmpty()) return;
            var list=new ListTag();
            int left=MAX_BYTES;
            for (var fluid:fluids) {
                var saved=fluid.save(registry);
                if (saved.sizeInBytes()>left) continue;
                left-=saved.sizeInBytes();
                list.add(saved);
            }
            if (!list.isEmpty()) record.put(key,list);
        }

        void describe(CompoundTag t,String items,String liquid,HolderLookup.Provider registry) {
            t.put(items,write(registry));
            saveFluids(t,liquid,registry);
        }

        public Batch add(ItemStack stack) { return add(stack,stack.getCount()); }
        public Batch add(ItemStack stack,int units) {
            if (stack.isEmpty() || units<=0) return this;
            for (int i=0;i<goods.size();i++) {
                var old=goods.get(i);
                if (!old.matches(stack)) continue;
                goods.set(i,new Goods(old.sample,Math.clamp((long)old.units+units,1,Integer.MAX_VALUE)));
                return this;
            }
            if (goods.size()<MAX_KINDS) goods.add(new Goods(stack.copyWithCount(1),units));
            return this;
        }
        public Batch addAll(List<ItemStack> products) {
            for (var stack:products) add(stack);
            return this;
        }
        public boolean empty() { return goods.isEmpty() && fluids.isEmpty(); }
        public List<Goods> view() { return List.copyOf(goods); }
        private ListTag write(HolderLookup.Provider registry) {
            var list=new ListTag();
            int left=MAX_BYTES;
            for (var product:goods) {
                var tag=product.write(registry);
                if (tag.isEmpty() || tag.sizeInBytes()>left) continue;
                left-=tag.sizeInBytes();
                list.add(tag);
            }
            return list;
        }
    }

    public record Job(long start,int period,List<Goods> inputs,List<Goods> outputs,
                      List<FluidStack> reagents,List<FluidStack> products, String destination,List<Goods> unshipped,List<WorkPass.Leg> legs,
                      List<FluidStack> undrained) {
        public float phase(long tick,float partial) {
            long elapsed=tick-start;
            if (period<=0 || elapsed<0 || elapsed>=period) return 1;
            return Math.clamp((elapsed+partial)/period,0f,1f);
        }
        public static Job read(CompoundTag data,HolderLookup.Provider registry) {
            var tag=data.getCompound(JOB);
            var inputs=goods(tag,"input",registry);
            var outputs=goods(tag,"output",registry);
            var products=fluids(tag,"fluid_out",registry);
            return new Job(tag.getLong("start"),tag.getInt("period"),inputs,outputs,
                    fluids(tag,"fluid_in",registry),products,tag.getString("destination"),
                    tag.contains("shipped")?remaining(tag,outputs):outputs,WorkPass.read(tag,inputs,outputs),
                    ProcessTransit.remaining(tag,products));
        }
        private static List<Goods> remaining(CompoundTag tag,List<Goods> items) {
            int[] removed=tag.getIntArray("shipped");
            var rest=new ArrayList<Goods>();
            for (int i=0;i<items.size();i++) {
                var good=items.get(i);
                int count=good.units-(i<removed.length?Math.clamp(removed[i],0,good.units):0);
                if (count>0) rest.add(new Goods(good.sample,count));
            }
            return List.copyOf(rest);
        }
        static List<FluidStack> fluids(CompoundTag job,String field,HolderLookup.Provider registry) {
            var list=job.getList(field,Tag.TAG_COMPOUND);
            if (list.isEmpty()) return List.of();
            var results=new ArrayList<FluidStack>();
            for (int i=0;i<Math.min(MAX_KINDS,list.size());i++) {
                var fluid=FluidStack.parseOptional(registry,list.getCompound(i));
                if (!fluid.isEmpty()) results.add(fluid);
            }
            return List.copyOf(results);
        }
        static List<Goods> goods(CompoundTag job,String field,HolderLookup.Provider registry) {
            var list=job.getList(field,Tag.TAG_COMPOUND);
            if (list.isEmpty()) return List.of();
            var results=new ArrayList<Goods>();
            for (int i=0;i<Math.min(MAX_KINDS,list.size());i++) {
                var good=Goods.read(list.getCompound(i),registry);
                if (!good.empty()) results.add(good);
            }
            return List.copyOf(results);
        }
    }

    /** One dispatch for all paid transactions in a single batch. A no-op,
     * denied recipe or retry does not cancel an animation already in flight. */
    public record Operation(Batch input,Batch output) {
        public Operation() { this(new Batch(),new Batch()); }
        public void publish(FormedMachine host,int ticks,Destination destination) {
            if (input.empty() && output.empty()) return;
            commit(host,ticks,input,output,destination);
            host.changed();
        }
        public void retained(net.minecraft.world.level.block.entity.BlockEntity cell,int ticks,Destination destination) {
            if (!input.empty() || !output.empty())
                KeptUse.owner(cell).ifPresent(m -> publish(m,ticks,destination));
        }
    }

    /** A bore can cut on several heads in one tick. A press can release dry sheets
     * while other racks take fresh latex. Carry only the unshipped part of the
     * previous operation, without reintroducing goods that have already left. */
    public static void chute(FormedMachine machine, int ticks, Operation fresh) {
        if (machine.level().isClientSide() || fresh.input().empty() && fresh.output().empty()) return;
        var tag = machine.data().getCompound(JOB);
        if (tag.getLong("start") == machine.level().getGameTime()
                && Destination.CHUTE.name().equals(tag.getString("destination"))) {
            var prior = Job.read(machine.data(), machine.level().registryAccess());
            for (var item : prior.inputs()) fresh.input().add(item.sample(), item.units());
            for (var item : prior.unshipped()) fresh.output().add(item.sample(), item.units());
            for (var fluid : prior.reagents()) fresh.input().fluid(fluid, fluid.getAmount());
            for (var fluid : prior.undrained()) fresh.output().fluid(fluid, fluid.getAmount());
            ticks = Math.max(ticks, prior.period());
        }
        commit(machine, ticks, fresh.input(), fresh.output(), Destination.CHUTE);
    }

    /** Called in the same mutation as the authoritative stock update, before changed(). */
    public static void commit(FormedMachine machine,int ticks,Batch consumed,Batch produced) {
        commit(machine,ticks,consumed,produced,Destination.TABLE);
    }

    public static void commit(FormedMachine machine,int ticks,Batch consumed,Batch produced,Destination destination) {
        if (machine.level().isClientSide()) return;
        var registry=machine.level().registryAccess();
        var record=new CompoundTag();
        long now=machine.level().getGameTime();
        record.putLong("start",now);
        record.putString("destination",destination.name());
        record.putInt("period",Math.clamp(ticks,1,72000));
        consumed.describe(record,"input","fluid_in",registry);
        produced.describe(record,"output","fluid_out",registry);
        ProcessFeed.cleared(machine.data());
        machine.data().put(JOB,record);
        if ((!consumed.empty() || !produced.empty())
                && machine.level() instanceof net.minecraft.server.level.ServerLevel server)
            RackGrid.operated(server,machine.controllerPos());
    }

    /** The previous stock can still leave while this whole batch is on a separate
     * cooling tray. The tray is removed only once its contents fit on the table. */
    static boolean releasedToTable(CompoundTag data) {
        return !data.contains("sinter_cooling");
    }

    /** Physical transfers can accompany or precede work. An in-world item
     * transfer is shown only at the paid face that actually accepted it. */
    static void transfer(FormedPartBlockEntity part,Direction face,ItemStack stack,int n,boolean output,IItemHandler items) {
        transfer(part,face,stack,FluidStack.EMPTY,n,output,items,null);
    }

    static void transfer(FormedPartBlockEntity part, Direction face, FluidStack fluid, int mb, boolean output,IFluidHandler tanks) {
        transfer(part,face,ItemStack.EMPTY,fluid,mb,output,null,tanks);
    }

    private static void transfer(FormedPartBlockEntity part,Direction face,ItemStack stack,FluidStack fluid,
                                 int n,boolean output,IItemHandler items,IFluidHandler tanks) {
        var level=part.getLevel();
        boolean liquid=!fluid.isEmpty();
        if (n<=0 || !liquid && stack.isEmpty() || level==null || level.isClientSide() || !level.hasChunkAt(part.masterPos())) return;
        CompoundTag data;
        Runnable publish;
        if (level.getBlockEntity(part.masterPos()) instanceof FormedMasterBlockEntity master) {
            data=master.data();
            publish=master::changed;
        } else if (!part.nativeDesign().isEmpty()) {
            data=part.window().passing();
            publish=()->NativeWindow.update(part);
        } else return;
        var key=liquid?(output?OUTFLOW:INTAKE):(output?DISPATCH:ARRIVAL);
        var offset=part.getBlockPos().subtract(part.masterPos());
        var now=level.getGameTime();
        var last=data.getCompound(key);
        if (output && data.contains(JOB)) {
            var job=data.getCompound(JOB);
            long age=now-job.getLong("start");
            if (age>=0 && age<job.getInt("period")) {
                if (liquid) ProcessTransit.drained(job,level.registryAccess(),fluid,tanks,n);
                else if (releasedToTable(data)) ProcessTransit.shipped(job,level.registryAccess(),stack,items,n);
            }
        }
        // Preserve simultaneous paths. Repeated packets on a single face may
        // not keep restarting its motion at the mouth. Combine like cargos
        // from the same tick, including a pull followed by active delivery.
        var previous=last.getList("lanes",Tag.TAG_COMPOUND);
        long revision=part.rack().revision(face);
        int[] earlier=null;
        int replace=-1;
        for (int i=0;i<previous.size();i++) {
            var old=previous.getCompound(i);
            long dt=now-old.getLong("start");
            if (dt<0 || dt>=FLIGHT || old.getLong("offset")!=offset.asLong() || old.getLong("revision")!=revision
                    || old.getInt("side")!=face.get3DDataValue()) continue;
            int before;
            if (liquid) {
                var prior=FluidStack.parseOptional(level.registryAccess(),old.getCompound("liquid"));
                if (!FluidStack.isSameFluidSameComponents(prior,fluid)) continue;
                before=prior.getAmount();
            } else {
                var prior=Goods.read(old,level.registryAccess());
                if (!prior.matches(stack)) continue;
                before=prior.units();
            }
            if (dt>0) {
                // Store a sample, face and revision once per lane. The previous
                // nine ticks need only the accepted counts, including gaps.
                earlier=new int[FLIGHT-1];
                int age=(int)dt;
                earlier[age-1]=before;
                int[] history=old.getIntArray("earlier");
                System.arraycopy(history,0,earlier,age,Math.min(history.length,earlier.length-age));
                replace=i;
                break;
            }
            int total=Math.clamp((long)before+n,0,Integer.MAX_VALUE);
            if (liquid) old.put("liquid",fluid.copyWithAmount(total).save(level.registryAccess()));
            else old.putInt("count",total);
            publish.run();
            return;
        }
        var tag=liquid?new CompoundTag():new Goods(stack,n).write(level.registryAccess());
        if (liquid) {
            var sample=fluid.copyWithAmount(n).save(level.registryAccess());
            if (sample.sizeInBytes()<=MAX_BYTES) tag.put("liquid",sample);
        }
        if (!tag.isEmpty()) {
            tag.putLong("start",now);
            tag.putLong("offset",offset.asLong());
            tag.putInt("side",face.get3DDataValue());
            tag.putLong("revision",revision);
            if (earlier!=null) tag.putIntArray("earlier",earlier);
            var lanes=new ListTag();
            lanes.add(tag);
            int budget=MAX_BYTES*2-tag.sizeInBytes();
            for (int i=0;i<previous.size() && lanes.size()<MAX_LANES;i++) {
                if (i==replace) continue;
                var other=previous.getCompound(i);
                long dt=now-other.getLong("start");
                if (dt<0 || dt>=FLIGHT || other.sizeInBytes()>budget) continue;
                if (other.getLong("offset")==offset.asLong() && other.getInt("side")==face.get3DDataValue()
                        && other.getLong("revision")!=revision) continue;
                lanes.add(other);
                budget-=other.sizeInBytes();
            }
            var streams=new CompoundTag();
            streams.putLong("start",now);
            streams.put("lanes",lanes);
            data.put(key,streams);
        }
        publish.run();
    }

    public record Passage(long start,BlockPos offset,Direction side,long revision,Goods cargo,FluidStack liquid) {
        public static Passage read(CompoundTag data,String key,HolderLookup.Provider registry) {
            return decode(data.getCompound(key).getList("lanes",Tag.TAG_COMPOUND).getCompound(0),registry);
        }
        public static List<Passage> all(CompoundTag data,HolderLookup.Provider registry,String... keys) {
            var result=new ArrayList<Passage>();
            for (String key:keys) {
                var lanes=data.getCompound(key).getList("lanes",Tag.TAG_COMPOUND);
                for (int i=0;i<Math.min(MAX_LANES,lanes.size());i++) {
                    var lane=lanes.getCompound(i);
                    var latest=decode(lane,registry);
                    result.add(latest);
                    int[] earlier=lane.getIntArray("earlier");
                    for (int j=0;j<Math.min(FLIGHT-1,earlier.length);j++) {
                        int n=earlier[j];
                        if (n<=0) continue;
                        var items=latest.cargo.empty()?Goods.EMPTY:new Goods(latest.cargo.sample,n);
                        var fluid=latest.liquid.isEmpty()?FluidStack.EMPTY:latest.liquid.copyWithAmount(n);
                        result.add(new Passage(latest.start-j-1,latest.offset,latest.side,latest.revision,items,fluid));
                    }
                }
            }
            return List.copyOf(result);
        }
        private static Passage decode(CompoundTag tag,HolderLookup.Provider registry) {
            return new Passage(tag.getLong("start"),BlockPos.of(tag.getLong("offset")),
                    Direction.from3DDataValue(tag.getInt("side")),tag.getLong("revision"),Goods.read(tag,registry),
                    tag.contains("liquid")?FluidStack.parseOptional(registry,tag.getCompound("liquid")):FluidStack.EMPTY);
        }
        public float phase(long now,float partial) {
            long dt=now-start;
            return cargo.empty() && liquid.isEmpty() || dt<0 || dt>=FLIGHT ? 1 : Math.clamp((dt+partial)/FLIGHT,0f,1f);
        }
    }
}
