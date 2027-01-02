package com.cybersicilian.exile_core.alchemy;

import java.util.Optional;
import net.minecraft.core.HolderLookup;
import javax.annotation.Nullable;
import java.util.function.Predicate;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.HubStores;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Observe the final receiving shelf, even when it changed in flight. The
 * courier remains the sole owner until a shelf or the world accepts the vial. */
final class VialDelivery {
    private static final String WAITING = "waiting_vial";

    private VialDelivery() {}

    static boolean waiting(CompoundTag hub) { return hub.contains(WAITING); }

    static Optional<Carry> pending(CompoundTag hub, HolderLookup.Provider access) {
        return Carry.read(hub, WAITING, access).filter(c -> !c.item().isEmpty());
    }

    /** Carry exactly one confirmed vessel. A shelf may reject a simulated offer
     * or return a different stack. A failed exchange is only a return trip. */
    static Optional<HubStores.Taken> take(ServerLevel level, CompoundTag hub, List<HubStores.Bin> shelves,
                                          Predicate<ItemStack> accepts) {
        for (var bin : shelves) for (int slot = 0; slot < bin.items().getSlots(); slot++) {
            var item = bin.items().getStackInSlot(slot);
            if (item.isEmpty() || !accepts.test(item)) continue;
            var one = item.copyWithCount(1);
            var offer = bin.items().extractItem(slot, 1, true);
            if (offer.getCount() != 1 || !ItemStack.isSameItemSameComponents(one, offer)) continue;
            var actual = bin.items().extractItem(slot, 1, false);
            if (actual.isEmpty()) continue;
            if (actual.getCount() == 1 && ItemStack.isSameItemSameComponents(one, actual))
                return Optional.of(new HubStores.Taken(bin, actual));
            giveBack(level, hub, shelves, bin.at(), actual);
            return Optional.empty();
        }
        return Optional.empty();
    }

    static void giveBack(ServerLevel level, CompoundTag hub, List<HubStores.Bin> shelves, BlockPos at, ItemStack item) {
        if (!item.isEmpty()) arrive(level, hub, shelves, new Carry("return", item, at, at, 1, 0));
    }

    static void arrive(ServerLevel level, CompoundTag hub, List<HubStores.Bin> shelves, Carry c) {
        var rest = c.item();
        for (int pass = 0; pass < 2; pass++) for (var bin : shelves) {
            if (rest.isEmpty()) return;
            if ((pass == 0) != bin.at().equals(c.to())) continue;
            var offered = rest.copy();
            rest = ItemHandlerHelper.insertItem(bin.items(), rest, false);
            int accepted = offered.getCount() - rest.getCount();
            if (accepted > 0 && ApothecaryHub.isProduct(c))
                CauldronWork.delivered(level, c.from(), bin.at(), offered, accepted, false);
        }
        if (rest.isEmpty()) return;
        var at = c.to();
        if (level.hasChunkAt(at) && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            var drop = new ItemEntity(level, at.getX() + .5, at.getY() + .5, at.getZ() + .5, rest.copy());
            drop.setDefaultPickUpDelay();
            if (level.addFreshEntity(drop)) {
                if (ApothecaryHub.isProduct(c)) CauldronWork.delivered(level, c.from(), at, rest, rest.getCount(), true);
                return;
            }
        }
        // A veto is not a second carry. Preserve it without advancing the brew.
        new Carry(c.kind(), rest, c.from(), c.to(), c.total(), 0).write(hub, WAITING, level.registryAccess());
    }

    static boolean retry(ServerLevel level, CompoundTag hub, List<HubStores.Bin> shelves) {
        if (!waiting(hub)) return false;
        var c = pending(hub, level.registryAccess()).orElse(null);
        if (c == null) { hub.remove(WAITING); return true; }
        int before = c.item().getCount();
        hub.remove(WAITING);
        arrive(level, hub, shelves, c);
        return !waiting(hub) || before != pending(hub, level.registryAccess()).orElseThrow().item().getCount();
    }

    /** A refused parcel travels in the picked-up bench without its old room or
     * destination. Use the new bench as its return point, never a second brew. */
    @Nullable
    static CompoundTag pack(CompoundTag hub, HolderLookup.Provider access, @Nullable CompoundTag measure) {
        var blocked = pending(hub, access);
        if (blocked.isEmpty()) return measure;
        var result = measure == null ? new CompoundTag() : measure;
        result.put("ApothecaryParcel", blocked.get().item().save(access));
        return result;
    }

    static void restore(CompoundTag data, CompoundTag item, BlockPos at, HolderLookup.Provider access) {
        if (!item.contains("ApothecaryParcel")) return;
        var stack = ItemStack.parseOptional(access, item.getCompound("ApothecaryParcel"));
        if (stack.isEmpty()) return;
        var hub = data.getCompound(ApothecaryHub.TAG);
        new Carry("return", stack, at, at, 1, 0).write(hub, WAITING, access);
        data.put(ApothecaryHub.TAG, hub);
    }
}
