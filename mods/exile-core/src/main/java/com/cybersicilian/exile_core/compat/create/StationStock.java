package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.FreightMath;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;

/** The sample is a target, never a payment. Only the actual exposed stack on a depot can supply stock. */
public final class StationStock {
    private static final String RULE = "exile_station_stock";
    private static final String LINK = "exile_supply_link";

    private StationStock() {}

    private record Ends(BarrelBlockEntity barrel, DepotBlockEntity depot) {}

    private static boolean access(ServerPlayer p, BlockPos at) {
        var level = p.serverLevel();
        return level.isLoaded(at) && level.getWorldBorder().isWithinBounds(at) && p.mayBuild()
                && level.mayInteract(p, at) && p.mayUseItemAt(at, Direction.UP, p.getMainHandItem())
                && !Locks.keepsOut(level, at, p);
    }

    private static Ends find(ServerPlayer p, BlockPos at) {
        var level = p.serverLevel();
        var below = at.below();
        if (!access(p, below) || !(level.getBlockEntity(below) instanceof BarrelBlockEntity barrel)
                || barrel.getLootTable() != null || !barrel.canOpen(p)) return null;
        DepotBlockEntity source = null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            var pos = below.relative(direction);
            if (!level.isLoaded(pos)) return null;
            if (level.getBlockEntity(pos) instanceof DepotBlockEntity depot) {
                if (source != null || !access(p, pos)) return null;
                source = depot;
            }
        }
        return source == null ? null : new Ends(barrel, source);
    }

    public static boolean mark(ServerPlayer p, BlockPos at, ItemStack sample, boolean clear, boolean apply) {
        if (!(p.serverLevel().getBlockEntity(at) instanceof StationBlockEntity station)) return false;
        var data = station.getPersistentData();
        UUID author = Characters.id(p);
        if (data.contains(RULE) && !RailFreight.owns(data.getCompound(RULE), author)) return false;
        if (clear) {
            if (!data.contains(RULE)) return false;
            if (apply) data.remove(RULE);
        } else {
            if (sample.isEmpty() || sample.getCount() > sample.getMaxStackSize() || Freight.parcel(sample)
                    || station.getStation() == null) return false;
            var ends = find(p, at);
            if (ends == null) return false;
            if (apply) {
                var ticket = new CompoundTag();
                ticket.putUUID("Owner", author);
                ticket.put("Sample", sample.save(p.registryAccess()));
                UUID link = UUID.randomUUID();
                ticket.putUUID(LINK, link);
                stamp(ends.depot, link);
                stamp(ends.barrel, link);
                data.put(RULE, ticket);
            }
        }
        if (apply) {
            station.setChanged();
            p.displayClientMessage(Component.translatable("exile_core.freight." + (clear ? "clear" : "stock"),
                    sample.getCount(), sample.getHoverName()), true);
        }
        return true;
    }

    private static void stamp(BlockEntity end, UUID id) {
        end.getPersistentData().putUUID(LINK, id);
        end.setChanged();
    }

    private static boolean paired(BlockEntity end, UUID id) {
        var data = end.getPersistentData();
        return data.hasUUID(LINK) && id.equals(data.getUUID(LINK));
    }

    public static void supply(StationBlockEntity station) {
        if (!(station.getLevel() instanceof ServerLevel level) || station.isRemoved()
                || (level.getGameTime() + station.getBlockPos().hashCode()) % 20 != 0
                || !station.getPersistentData().contains(RULE) || station.getStation() == null) return;
        var rule = station.getPersistentData().getCompound(RULE);
        if (!rule.hasUUID("Owner") || !rule.hasUUID(LINK) || !rule.contains("Sample")) return;
        var author = Characters.awake(level.getServer(), rule.getUUID("Owner"));
        if (author == null || author.serverLevel() != level || !access(author, station.getBlockPos())) return;
        var ends = find(author, station.getBlockPos());
        var id = rule.getUUID(LINK);
        if (ends == null || !paired(ends.barrel, id) || !paired(ends.depot, id)) return;
        var depot = BlockEntityBehaviour.get(level, ends.depot.getBlockPos(), DepotBehaviour.TYPE);
        if (depot == null || depot.getHeldItemStack().isEmpty()) return;
        var sample = ItemStack.parse(level.registryAccess(), rule.get("Sample")).orElse(ItemStack.EMPTY);
        fill(ends.barrel, depot.itemHandler, sample);
    }

    /** Production passes only a vanilla barrel and the real Create depot's slot zero.
     * Never take more than can be committed in a single known slot. */
    static int fill(Container barrel, IItemHandler depot, ItemStack sample) {
        if (sample.isEmpty() || depot.getSlots() < 1 || sample.getCount() > sample.getMaxStackSize()) return 0;
        var held = depot.getStackInSlot(0);
        if (!ItemStack.isSameItemSameComponents(sample, held)) return 0;
        int stocked = 0, slot = -1, room = 0;
        int max = Math.min(barrel.getMaxStackSize(), sample.getMaxStackSize());
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            var current = barrel.getItem(i);
            if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(sample, current)) continue;
            stocked += current.getCount();
            if (stocked >= sample.getCount()) return 0;
            if (current.getCount() < max && barrel.canPlaceItem(i, sample) && (slot < 0 || !current.isEmpty())) {
                slot = i;
                room = max - current.getCount();
            }
        }
        int take = FreightMath.request(sample.getCount(), stocked, room, held.getCount());
        if (take == 0 || !ItemStack.matches(held.copyWithCount(take), depot.extractItem(0, take, true))) return 0;
        var before = barrel.getItem(slot);
        var withdrawn = depot.extractItem(0, take, false);
        if (withdrawn.isEmpty()) return 0;
        barrel.setItem(slot, withdrawn.copyWithCount(before.getCount() + withdrawn.getCount()));
        barrel.setChanged();
        return withdrawn.getCount();
    }
}
