package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.character.Characters;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagePort.postbox.PostboxBlockEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.schedule.ScheduleItem;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import com.simibubi.create.content.trains.station.GlobalStation;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/** Use Create's chosen destinations and actual train cargo. Never ticket a missing chunk for a survey. */
public final class RailFreight {
    private static final String DOCK = "exile_cross_dock";

    private RailFreight() {}

    public static boolean schedule(ServerPlayer p, ItemStack held, boolean apply) {
        if (!(held.getItem() instanceof ScheduleItem) || held.getCount() != 1) return false;
        var data = held.get(AllDataComponents.TRAIN_SCHEDULE);
        if (data == null || !data.hasUUID("ExileAuthor") || !Characters.id(p).equals(data.getUUID("ExileAuthor")))
            return false;
        if (apply) {
            var edit = data.copy();
            boolean on = !data.getBoolean("ExileMilkRun");
            if (on) edit.putBoolean("ExileMilkRun", true);
            else edit.remove("ExileMilkRun");
            held.set(AllDataComponents.TRAIN_SCHEDULE, edit);
            p.displayClientMessage(Component.translatable("exile_core.freight." + (on ? "milk" : "all")), true);
        }
        return true;
    }

    /** A missing destination remains Create's navigation error. Only advance after removing real matches. */
    public static boolean skip(ScheduleRuntime runtime, MinecraftServer server, List<GlobalStation> matches) {
        if (matches.isEmpty() || runtime.train == null || runtime.paused || runtime.completed
                || !(runtime.schedule instanceof ScheduleAuthor route) || !route.exile$milkRun()
                || route.exile$writer() == null || server == null || !server.isSameThread()) return false;
        matches.removeIf(station -> empty(server, station, runtime.train));
        if (!matches.isEmpty()) return false;
        runtime.currentEntry++;
        runtime.startCooldown();
        return true;
    }

    private static boolean empty(MinecraftServer server, GlobalStation station, Train train) {
        if (station.connectedPorts.isEmpty()) return false;
        var world = server.getLevel(station.getBlockEntityDimension());
        if (world == null || !world.isLoaded(station.getBlockEntityPos())
                || !(world.getBlockEntity(station.getBlockEntityPos()) instanceof StationBlockEntity block)
                || block.getStation() != station || block.getPersistentData().contains(DOCK)) return false;
        for (var entry : station.connectedPorts.entrySet()) {
            var pos = entry.getKey();
            String address = entry.getValue().address;
            if (!world.isLoaded(pos) || address == null
                    || !(world.getBlockEntity(pos) instanceof PostboxBlockEntity post)
                    || post.trackedGlobalStation == null || post.trackedGlobalStation.get() != station
                    || hasMail(post.inventory, address, false)) return false;
            for (var carriage : train.carriages) {
                if (carriage.storage == null || hasMail(carriage.storage.getAllItems(), address, true)) return false;
            }
        }
        return true;
    }

    /** An outbound package does not match its source box. An inbound package matches its destination. */
    static boolean hasMail(IItemHandler items, String address, boolean inbound) {
        if (items == null) return true;
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (Freight.parcel(stack) && PackageItem.matchAddress(stack, address) == inbound) return true;
        }
        return false;
    }

    public static boolean dock(ServerPlayer p, BlockPos pos, ItemStack sample, ItemStack paper,
                               boolean clear, boolean apply) {
        if (!(p.serverLevel().getBlockEntity(pos) instanceof StationBlockEntity block)) return false;
        var data = block.getPersistentData();
        UUID author = Characters.id(p);
        if (data.contains(DOCK) && !owns(data.getCompound(DOCK), author)) return false;
        var station = block.getStation();
        if (clear) {
            if (!data.contains(DOCK)) return false;
            if (apply) data.remove(DOCK);
        } else {
            if (station == null || station.name.isBlank() || sample.isEmpty()
                    || !paper.is(Items.PAPER) || !paper.has(DataComponents.CUSTOM_NAME)) return false;
            String to = paper.getHoverName().getString().strip();
            if (to.isBlank() || to.length() > 64 || to.equals(station.name)
                    || to.contains("*") || to.contains("?") || to.chars().anyMatch(Character::isISOControl)) return false;
            if (apply) {
                var mark = new CompoundTag();
                mark.putUUID("Owner", author);
                mark.putString("Item", id(sample));
                mark.putString("To", to);
                data.put(DOCK, mark);
            }
        }
        if (apply) {
            block.setChanged();
            p.displayClientMessage(Component.translatable("exile_core.freight." + (clear ? "clear" : "dock")), true);
        }
        return true;
    }

    static boolean owns(CompoundTag mark, UUID author) {
        return mark.hasUUID("Owner") && mark.getUUID("Owner").equals(author);
    }

    private static String id(ItemStack item) {
        return BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
    }

    /** Only plain mail explicitly entrusted to this named stop, never a through passenger's other parcels. */
    static ItemStack forward(ItemStack item, String station, String filter, String to) {
        if (!Freight.plain(item) || station.isBlank() || !Freight.address(item).equals(station)
                || to.isBlank() || to.equals(station)) return ItemStack.EMPTY;
        var inside = Freight.contents(item);
        if (inside.isEmpty() || inside.stream().anyMatch(s -> !filter.equals(id(s)))) return ItemStack.EMPTY;
        var copy = item.copy();
        PackageItem.addAddress(copy, to);
        return copy;
    }

    public static void sort(MinecraftServer server, GlobalStation station) {
        if (server == null || !server.isSameThread()) return;
        var train = station.getPresentTrain();
        if (train == null) return;
        var world = server.getLevel(station.getBlockEntityDimension());
        var at = station.getBlockEntityPos();
        if (world == null || !world.isLoaded(at) || !(world.getBlockEntity(at) instanceof StationBlockEntity block)
                || block.getStation() != station || !block.getPersistentData().contains(DOCK)) return;
        var mark = block.getPersistentData().getCompound(DOCK);
        if (!mark.hasUUID("Owner")) return;
        for (var carriage : train.carriages) {
            if (carriage.storage == null) continue;
            var cargo = carriage.storage.getAllItems();
            if (cargo == null) continue;
            for (int i = 0; i < cargo.getSlots(); i++) {
                var next = forward(cargo.getStackInSlot(i), station.name, mark.getString("Item"), mark.getString("To"));
                if (!next.isEmpty()) cargo.setStackInSlot(i, next);
            }
        }
    }
}
