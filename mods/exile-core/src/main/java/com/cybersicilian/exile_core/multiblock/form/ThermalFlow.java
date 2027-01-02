package com.cybersicilian.exile_core.multiblock.form;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** The kept hatch or hearth owns the stock. Report only completed changes; in particular,
 * a slot number is never a promise of a future item or permission to extract one. */
public final class ThermalFlow {
    private ThermalFlow() {}

    /** Count at transformation, even when the output is withdrawn on the same tick. */
    public static void finished(BlockEntity cell, int made) {
        if (made <= 0) return;
        KeptUse.owner(cell).ifPresent(m -> {
            com.cybersicilian.exile_core.multiblock.panel.MachineRecord.add(m,made);
            m.changed();
        });
    }

    /** Same display limit as PotteryRenderers. Occupancy is in world X, then Z, then Y. */
    public static final int DISPLAY_PER_STACK = 16;

    public static int[] before(List<ItemStack> stacks) {
        int[] old = new int[stacks.size()];
        for (int i = 0; i < old.length; i++) old[i] = stacks.get(i).getCount();
        return old;
    }

    /** The two kept stores merge into existing slots and append. Report each affected
     * stack, including a partial merge followed by an appended stack of the same kind. */
    public static void loaded(BlockEntity cell, String event, List<ItemStack> stacks, int[] old, int first) {
        KeptUse.owner(cell).ifPresent(m -> {
            boolean changed = false;
            for (int i = 0; i < stacks.size(); i++) {
                var stack = stacks.get(i);
                int previous = i < old.length ? old[i] : 0;
                int n = stack.getCount() - previous;
                if (n > 0) {
                    long start = changed ? -1 : first;
                    MachineActivity.emit(m,event,16,null,cell.getBlockPos(),stack,n,i,start);
                    changed = true;
                }
            }
            if (changed) m.changed();
        });
    }

    /** Snapshot occupied order before mutation. A slot can disappear and repack all
     * subsequent stacks. Only copy representatives, never the entire expanded chamber. */
    public static final class Seats {
        private final List<ItemStack> old;
        private final int limit;
        private Seats(List<ItemStack> parts, int volume) {
            old = parts.stream().map(ItemStack::copy).toList();
            limit = Math.max(0, volume) * DISPLAY_PER_STACK;
        }
        public int difference(List<ItemStack> next) {
            int i=0,j=0,left=0,right=0,seat=0;
            while (seat < limit) {
                while (left==0 && i<old.size()) left = Math.min(DISPLAY_PER_STACK,old.get(i++).getCount());
                while (right==0 && j<next.size()) right = Math.min(DISPLAY_PER_STACK,next.get(j++).getCount());
                if (left==0 || right==0) return left==right ? -1 : seat;
                if (!ItemStack.isSameItemSameComponents(old.get(i-1), next.get(j-1))) return seat;
                int n = Math.min(left,right);
                left -= n;
                right -= n;
                seat += n;
            }
            return -1;
        }
        public void entered(BlockEntity cell, List<ItemStack> next) {
            int start=difference(next);
            int[] counts=before(old);
            loaded(cell,"kiln_load",next,counts,start);
        }
    }

    public static Seats shelves(List<ItemStack> stacks, int volume) {
        return new Seats(stacks,volume);
    }

    public static void in(BlockEntity cell, String event, ItemStack accepted, int count, long value) {
        if (count <= 0 || accepted.isEmpty()) return;
        KeptUse.owner(cell).ifPresent(m -> {
            MachineActivity.emit(m,event,14,null,cell.getBlockPos(),accepted,count,-1,value);
            m.changed();
        });
    }

    public static void out(BlockEntity cell, String event, ItemStack removed, int slot, int seat) {
        if (removed.isEmpty()) return;
        KeptUse.owner(cell).ifPresent(m -> {
            MachineActivity.emit(m,event,14,cell.getBlockPos(),null,removed,removed.getCount(),slot,seat);
            m.changed();
        });
    }

    public static void delivered(BlockEntity cell, String event, BlockPos from, BlockPos to,
                                 ItemStack actual, int accepted) {
        if (accepted <= 0 || actual.isEmpty()) return;
        KeptUse.owner(cell).ifPresent(m -> {
            MachineActivity.emit(m,event,10,from,to,actual,accepted,-1,0);
            m.changed();
        });
    }

    public static void action(BlockEntity cell, String event, int period, int count, long value) {
        KeptUse.owner(cell).ifPresent(m -> {
            MachineActivity.emit(m,event,period,cell.getBlockPos(),null,ItemStack.EMPTY,count,-1,value);
            m.changed();
        });
    }

    /** Drop the previous clock when the kept member disappears. Held and cold chambers
     * publish only intervening changes. Timing is a measurement, not stored heat. */
    public static void read(FormedMachine m, BlockEntity cell, CompoundTag sample) {
        sample.putLong("cell", MachineActivity.local(m,cell.getBlockPos()).asLong());
        var old = MachineActivity.state(m.data());
        sample.putLong("sampled", old.getLong("sampled"));
        if (old.equals(sample)) return;
        sample.putLong("sampled", m.level().getGameTime());
        if (MachineActivity.sample(m, sample)) m.changed();
    }

    public static void missing(FormedMachine m) {
        if (!MachineActivity.state(m.data()).isEmpty() && MachineActivity.sample(m,new CompoundTag())) m.changed();
    }
}
