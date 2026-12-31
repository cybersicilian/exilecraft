package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Read public presentation and inventory methods only. CelesTech and Oritech
 * are optional. Never call a crafting method, a transfer (even simulated),
 * a menu action or a client renderer from the production server. */
final class NativeProbe {
    private NativeProbe() {}
    private static final Set<String> READ=Set.of("getSlotAssignments","inputStart","inputCount","outputStart",
            "outputCount","getProgress","getDisplayedInventory","inventario","tipo","entradas","salidas",
            "progreso","progresoPorcentaje","progresoDisparo","progresoCondensado","progresoMontaje",
            "progresoAnalisis","carga","trabajando","tanques","fluidosQueAcepta","fluidosQueOfrece");

    private static final ClassValue<Map<String,Method>> LOOKUP=new ClassValue<>() {
        @Override protected Map<String,Method> computeValue(Class<?> type) {
            var found=new HashMap<String,Method>();
            for (var m:type.getMethods())
                if (m.getParameterCount()==0 && !Modifier.isStatic(m.getModifiers()) && !m.isBridge()
                        && READ.contains(m.getName())) found.put(m.getName(),m);
            return Map.copyOf(found);
        }
    };
    private static Object value(Object owner,String name) throws ReflectiveOperationException {
        if (owner==null) return null;
        var method=LOOKUP.get(owner.getClass()).get(name);
        return method==null?null:method.invoke(owner);
    }
    private static int slots(Object assignment,String name) throws ReflectiveOperationException {
        return value(assignment,name) instanceof Number count ? Math.clamp(count.intValue(),0,256):0;
    }
    private static float progress(Object owner,String key,float scale) throws ReflectiveOperationException {
        if (!(value(owner,key) instanceof Number n)) return 0;
        float amount=n.floatValue()/scale;
        return Float.isFinite(amount)?Math.clamp(amount,0,1):0;
    }

    /** Snapshots contain only detached stacks. Keep at most sixteen distinct
     * samples per compartment, using the same network budget as the formed body. */
    record Tray(List<ItemStack> items,List<FluidStack> tanks) {
        Tray() { this(new ArrayList<>(),new ArrayList<>()); }

        void take(Object inventory,int start,int count) {
            int slots=inventory instanceof Container c?c.getContainerSize():
                    inventory instanceof IItemHandler h?h.getSlots():0;
            for (int i=start;i<Math.min(slots,start+count) && items.size()<16;i++) {
                var stack=inventory instanceof Container c?c.getItem(i):((IItemHandler)inventory).getStackInSlot(i);
                if (!stack.isEmpty()) items.add(stack.copy());
            }
        }
        void fill(FluidStack fluid) {
            if (!fluid.isEmpty() && tanks.size()<16) tanks.add(fluid.copy());
        }
        boolean same(Tray other) {
            if (items.size()!=other.items.size() || tanks.size()!=other.tanks.size()) return false;
            for (int i=0;i<items.size();i++) if (!ItemStack.matches(items.get(i),other.items.get(i))) return false;
            for (int i=0;i<tanks.size();i++) {
                var a=tanks.get(i);
                var b=other.tanks.get(i);
                if (a.getAmount()!=b.getAmount() || !FluidStack.isSameFluidSameComponents(a,b)) return false;
            }
            return true;
        }
        boolean gained(Tray prior) {
            for (var item:items) if (count(item)>prior.count(item)) return true;
            for (var fluid:tanks) if (amount(fluid)>prior.amount(fluid)) return true;
            return false;
        }
        private long count(ItemStack key) {
            long n=0;
            for (var item:items) if (ItemStack.isSameItemSameComponents(key,item)) n+=item.getCount();
            return n;
        }
        private long amount(FluidStack key) {
            long n=0;
            for (var fluid:tanks) if (FluidStack.isSameFluidSameComponents(key,fluid)) n+=fluid.getAmount();
            return n;
        }
        ProcessWork.Batch batch() {
            var b=new ProcessWork.Batch().addAll(items);
            for (var f:tanks) b.fluid(f,f.getAmount());
            return b;
        }
    }

    record Reading(Tray inputs,Tray outputs,float phase) {}
    static Reading sample(ServerLevel level,BlockEntity machine,NativeFrames.Drawing plan,Direction facing) {
        var in=new Tray();
        var out=new Tray();
        float phase=0;
        try {
            var work=plan.work();
            var layout=work.slots();
            switch(layout) {
                case "oritech" -> {
                    var assignment=value(machine,"getSlotAssignments");
                    var storage=value(machine,"getDisplayedInventory");
                    if (assignment!=null && storage!=null) {
                        in.take(storage,slots(assignment,"inputStart"),slots(assignment,"inputCount"));
                        out.take(storage,slots(assignment,"outputStart"),slots(assignment,"outputCount"));
                        if (!in.items.isEmpty() || work.fluids()>0) phase=progress(machine,"getProgress",1);
                    }
                }
                case "procesado" -> {
                    var type=value(machine,"tipo");
                    var store=value(machine,"inventario");
                    int feed=slots(type,"entradas");
                    in.take(store,0,feed);
                    out.take(store,feed,slots(type,"salidas"));
                    phase=progress(machine,"progreso",1);
                }
                case "positions" -> {
                    var inv=level.getCapability(Capabilities.ItemHandler.BLOCK,machine.getBlockPos(),facing);
                    for (int i:work.feed()) in.take(inv,i,1);
                    for (int i:work.receipts()) out.take(inv,i,1);
                }
                case "none" -> {}
                default -> throw new IllegalArgumentException("Unknown slot rule "+layout);
            }
            if (!work.gauge().isEmpty()) phase=progress(machine,work.gauge(),work.divisor());
            if (work.fluids()>=0) {
                var tanks=level.getCapability(Capabilities.FluidHandler.BLOCK,machine.getBlockPos(),facing);
                if (tanks!=null) partition(tanks,in,out,work.fluids());
            }
            return new Reading(in,out,phase);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) {
            return null;
        }
    }

    private static void partition(IFluidHandler storage,Tray in,Tray out,int feeds) {
        for (int i=0;i<Math.min(storage.getTanks(),16);i++) {
            var tank=storage.getFluidInTank(i);
            if (!tank.isEmpty()) (i<feeds?in:out).fill(tank);
        }
    }
}
