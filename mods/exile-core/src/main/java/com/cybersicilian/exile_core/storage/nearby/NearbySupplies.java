package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server-side shortfall only. Keep the actual stacks until the caller commits its action. */
public final class NearbySupplies implements AutoCloseable {
    private final ServerPlayer player;
    private final List<ItemStack> reserved = new ArrayList<>();
    private int radius = -1;

    public NearbySupplies(ServerPlayer player) {
        this.player = player;
    }

    public static Map<ResourceLocation, Long> contents(ServerPlayer player) {
        return NearbyStorage.contents(player, NearbyStorage.reach(player));
    }

    public boolean reserve(Predicate<ItemStack> accepts, int missing) {
        if (missing <= 0) return true;
        if (radius < 0) radius = NearbyStorage.reach(player);
        while (missing > 0) {
            var stack = ExileServices.stockpiles().takeNear(player.serverLevel(), player.blockPosition(),
                    radius, accepts, missing, false);
            if (stack.isEmpty()) return false;
            reserved.add(stack);
            if (!accepts.test(stack) || stack.getCount() > missing) return false;
            missing -= stack.getCount();
        }
        return true;
    }

    /** A build may stop at a blocked cell. Return the unplaced tail on close. */
    public void commitUsed(int units) {
        for (var stack : reserved) {
            if (units <= 0) return;
            int used = Math.min(units, stack.getCount());
            stack.shrink(used);
            units -= used;
        }
        if (units > 0) throw new IllegalArgumentException("More used than reserved");
    }

    public void commit() {
        reserved.clear();
    }

    @Override
    public void close() {
        for (var stack : reserved) {
            if (stack.isEmpty()) continue;
            var rest = ExileServices.stockpiles().putNear(player.serverLevel(), player.blockPosition(), radius, stack, false);
            if (!rest.isEmpty()) player.getInventory().placeItemBackInInventory(rest);
        }
        reserved.clear();
    }
}
