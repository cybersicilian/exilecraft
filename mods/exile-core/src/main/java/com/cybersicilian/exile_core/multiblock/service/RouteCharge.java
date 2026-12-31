package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A prepaid delivery stays at the outlet. Respect each cell's per-tick limit even for megastructure batches. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class RouteCharge {
    private static final String KEY = "exile_core.route_reserve";
    private RouteCharge() {}

    static int remaining(ServerPlayer p) {
        return RouteWork.saved(p).getCompound(KEY).getInt("fe");
    }

    static boolean start(ServerPlayer p, BlockPos pos, ResourceLocation host, int amount) {
        if (remaining(p) == 0 && transfer(p, amount, true) == amount) return false;
        var tag = new CompoundTag();
        tag.putLong("core", pos.asLong());
        tag.putString("world", p.level().dimension().location().toString());
        tag.putString("host", host.toString());
        tag.putInt("fe", amount);
        RouteWork.saved(p).put(KEY, tag);
        return true;
    }

    private static int transfer(ServerPlayer p, int left, boolean simulate) {
        for (int i = 0; i < 9 && left > 0; i++) {
            var device = p.getInventory().getItem(i);
            if (device.getCount() != 1) continue;
            var store = device.getCapability(Capabilities.EnergyStorage.ITEM);
            if (store != null && store.canReceive()) left -= Math.clamp(store.receiveEnergy(left, simulate), 0, left);
        }
        return left;
    }

    static String location(ServerPlayer p) {
        var t = RouteWork.saved(p).getCompound(KEY);
        return PhysicalUnits.stored(t.getInt("fe")) + " · " + t.getString("world") + " · " + BlockPos.of(t.getLong("core")).toShortString();
    }

    @SubscribeEvent public static void charge(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)
                || !p.getPersistentData().contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                || !RouteWork.saved(p).contains(KEY)
                || !p.isAlive() || p.isSpectator()) return;
        pulse(p);
    }

    static void pulse(ServerPlayer p) {
        var t = RouteWork.saved(p).getCompound(KEY);
        if (!p.level().dimension().location().toString().equals(t.getString("world"))) return;
        var pos = BlockPos.of(t.getLong("core"));
        if (!pos.closerToCenterThan(p.position(), 6)) return;
        // Only check machines when a device can receive. A full battery leaves the rest in reserve.
        int fe = t.getInt("fe");
        if (transfer(p, fe, true) == fe || !RouteWork.stations(p, pos).contains(ResourceLocation.parse(t.getString("host")))) return;
        int left = transfer(p, fe, false);
        t.putInt("fe", left);
        if (left == 0) RouteWork.saved(p).remove(KEY);
        if (left == 0 || p.tickCount % 20 == 0)
            p.displayClientMessage(Component.literal("⚡ " + PhysicalUnits.stored(left)), true);
    }
}
