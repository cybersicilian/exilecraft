package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * Observe detached stock snapshots at their one authoritative write. This class
 * cannot open an inventory, pay a job or start a machine. A fitted Passage
 * owns the external travel. A direct collection only proves the local change.
 */
public final class StockMotion {
    private StockMotion() {}
    private static final int FLIGHT = 10;

    @Nullable
    private static BlockPos single(FormedMachine m, String part) {
        if (part.isEmpty()) return null;
        var cells = m.layout().cellsOf(part);
        return cells.size() == 1 ? m.worldPos(cells.getFirst()) : null;
    }

    public static void committed(FormedMachine m, CompoundTag before, CompoundTag after,
                                 List<ItemStack> stock, String field, String inlet, String outlet) {
        if (m.level() == null || m.level().isClientSide()
                || m instanceof FormedMasterBlockEntity be && be.unforming()) return;
        var reg = m.level().registryAccess();
        if (!inlet.isEmpty() && bed(after) > bed(before)) intake(m, reg, before, after, inlet);
        if (outlet.isEmpty()) return;
        var old = before.getList(field, Tag.TAG_COMPOUND);
        if (old.isEmpty() || old.equals(after.getList(field, Tag.TAG_COMPOUND))) return;
        var job = m.data().getCompound(ProcessWork.JOB);
        long age = m.level().getGameTime() - job.getLong("start");
        boolean live = age >= 0 && age < job.getInt("period")
                && ProcessWork.Destination.TABLE.name().equals(job.getString("destination"))
                && ProcessWork.releasedToTable(m.data());
        removed(m,old,stock,"stock_out",outlet,live ? job : null);
    }

    /** A direct withdrawal outside a production table, with the old committed list
     * and the new contents from the same transaction. No other operation is settled. */
    public static void removed(FormedMachine m,ListTag old,List<ItemStack> stock,String event,String outlet) {
        if (m.level()==null || m.level().isClientSide() || old.isEmpty()
                || m instanceof FormedMasterBlockEntity be && be.unforming()) return;
        removed(m,old,stock,event,outlet,null);
    }

    private static void removed(FormedMachine m,ListTag old,List<ItemStack> stock,String event,String outlet,
                                @Nullable CompoundTag job) {
        var reg=m.level().registryAccess();
        // Compare by full identity; after compaction an identical pair has no unique slot.
        var previous = new ArrayList<ItemStack>(old.size());
        for (int i = 0; i < old.size(); i++) previous.add(ItemStack.parseOptional(reg, old.getCompound(i)));
        for (int i = 0; i < previous.size(); i++) {
            var item = previous.get(i);
            if (item.isEmpty()) continue;
            int slot = i, was = item.getCount(), left = 0;
            for (int j = i + 1; j < previous.size(); j++) {
                if (!ItemStack.isSameItemSameComponents(item, previous.get(j))) continue;
                was += previous.get(j).getCount();
                previous.set(j, ItemStack.EMPTY);
                slot = -1;
            }
            for (var stack : stock)
                if (ItemStack.isSameItemSameComponents(item, stack)) left += stack.getCount();
            if (was <= left) continue;
            if (job!=null) {
                // Settle against the retained quantity exactly as a fitted
                // passage does. A second report at the face is idempotent.
                var table = new FormedTableFace(() -> new FormedTableFace.Table(stock, () -> {}), Math.max(1, stock.size()));
                ProcessTransit.shipped(job, reg, item, table, was - left);
            }
            MachineActivity.emit(m, event, FLIGHT, single(m, outlet), null, item, was - left, slot, left);
        }
    }

    private static long bed(CompoundTag data) {
        long total = data.getInt("count");
        for (var entry : data.getList("reserves", Tag.TAG_COMPOUND)) total += ((CompoundTag)entry).getInt("count");
        return total;
    }

    private static void intake(FormedMachine m, HolderLookup.Provider reg, CompoundTag before, CompoundTag after, String inlet) {
        // A normal intake can increase one kind only. Never interpret a
        // consumed main stack promoting a reserve as a delivery.
        var old = before.getList("reserves", Tag.TAG_COMPOUND);
        var incoming = after.getList("reserves", Tag.TAG_COMPOUND);
        for (int i = 0; i <= incoming.size(); i++) {
            var next = i == 0 ? after : incoming.getCompound(i - 1);
            var prior = i == 0 ? before : old.getCompound(i - 1);
            int count = next.getInt("count"), delta = count - prior.getInt("count");
            if (delta <= 0 || delta != bed(after) - bed(before)) continue;
            if (prior.getInt("count") > 0 && !prior.getCompound("kind").equals(next.getCompound("kind"))) continue;
            var item = ItemStack.parseOptional(reg, next.getCompound("kind"));
            if (!item.isEmpty()) MachineActivity.emit(m, "stock_in", FLIGHT, null, single(m, inlet), item, delta, i, count);
            break;
        }
    }
}
