package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** A completed operation may outgrow its destination between quote and
 * delivery. Keep only the actual remainder on the working carrier. Each
 * receipt is allocated once. Returning a tool is never product output. */
public class TransferShelf {
    public static final String RETURN = "work_returns";
    private final FormedMachine m;
    private final String key;

    public TransferShelf(FormedMachine m) { this(m, RETURN); }

    protected TransferShelf(FormedMachine m, String key) {
        this.m = m;
        this.key = key;
    }

    private ListTag stacks() { return m.data().getList(key, Tag.TAG_COMPOUND); }

    public static boolean queued(FormedMachine m) { return pending(m, RETURN); }

    protected static boolean pending(FormedMachine m, String key) {
        return m.data().contains(key, Tag.TAG_LIST) && !m.data().getList(key, Tag.TAG_COMPOUND).isEmpty();
    }

    public void keep(BlockPos at, ItemStack goods) { keep(at, goods, true); }

    public void keep(BlockPos at, ItemStack goods, boolean output) {
        if (goods.isEmpty()) return;
        var remaining = stacks();
        int limit = Math.max(1, goods.getMaxStackSize());
        for (int left = goods.getCount(); left > 0; left -= limit) {
            var entry = new CompoundTag();
            entry.putLong("offset", at.subtract(m.controllerPos()).asLong());
            entry.put("stack", goods.copyWithCount(Math.min(left, limit)).save(m.level().registryAccess()));
            if (!output) entry.putBoolean("returning", true);
            remaining.add(entry);
        }
        m.data().put(key, remaining);
    }

    /** Use the handler's actual remainder, even if a previous quote differed. */
    public int deposit(IItemHandler bin, BlockPos at, ItemStack goods, boolean output) {
        if (goods.isEmpty()) return 0;
        var left = ItemHandlerHelper.insertItemStacked(bin, goods.copy(), false);
        keep(at, left, output);
        return goods.getCount() - left.getCount();
    }

    private BlockPos origin(CompoundTag entry) {
        return m.controllerPos().offset(BlockPos.of(entry.getLong("offset")));
    }

    private ItemStack load(CompoundTag entry) {
        return ItemStack.parseOptional(m.level().registryAccess(), entry.getCompound("stack"));
    }

    public ListTag view() {
        var held = new ListTag();
        for (Tag raw : stacks()) {
            var entry = (CompoundTag) raw;
            var goods = load(entry);
            if (goods.isEmpty()) continue;
            var item = new CompoundTag();
            item.putLong("at", MachineActivity.local(m, origin(entry)).asLong());
            item.putString("item", BuiltInRegistries.ITEM.getKey(goods.getItem()).toString());
            item.putInt("count", goods.getCount());
            if (entry.getBoolean("returning")) item.putBoolean("returning", true);
            held.add(item);
        }
        return held;
    }

    public int deliver(IItemHandler bin, WorkPass travel) {
        var reserved = stacks();
        m.data().remove(key);
        int moved = 0;
        for (Tag raw : reserved) {
            var entry = (CompoundTag) raw;
            var at = origin(entry);
            var goods = load(entry);
            if (goods.isEmpty()) {
                // Preserve a missing data-pack entry through a temporary registry mismatch.
                var unread = stacks();
                unread.add(entry);
                m.data().put(key, unread);
                continue;
            }
            int units = goods.getCount();
            var left = ItemHandlerHelper.insertItemStacked(bin, goods.copy(), false);
            int accepted = units - left.getCount();
            if (accepted > 0) {
                if (!entry.getBoolean("returning")) travel.leg(at, true, goods, accepted);
                moved += accepted;
            }
            keep(at, left, !entry.getBoolean("returning"));
        }
        return moved;
    }

    public void release() {
        var at = m.controllerPos();
        var reserved = stacks();
        m.data().remove(key);
        for (Tag raw : reserved) {
            var goods = load((CompoundTag) raw);
            if (!goods.isEmpty()) Containers.dropItemStack(m.level(), at.getX() + .5,
                    at.getY() + .5, at.getZ() + .5, goods);
        }
    }
}
