package io.github.stainlessstasis.satiscraftory.building;

import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Quote carried units once across all lines. Reserve any shortfall until placement succeeds. */
final class BuildPayment implements AutoCloseable {
    private final ServerPlayer player;
    private final Map<ItemStack, Integer> held = new IdentityHashMap<>();
    private Extra extra;

    BuildPayment(ServerPlayer player) { this.player = player; }

    CostInput missing(List<CostInput> inputs) {
        if (player.isCreative()) return null;
        var inv = player.getInventory();
        for (var input : inputs.stream().sorted(Comparator.comparing(CostInput::tag)).toList()) {
            int left = input.amount();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                var stack = inv.getItem(i);
                if (stack.isEmpty() || !input.matches(stack)) continue;
                int take = Math.min(left, stack.getCount() - held.getOrDefault(stack, 0));
                if (take > 0) held.merge(stack, take, Integer::sum);
                left -= take;
            }
            if (left == 0) continue;
            if (!ModList.get().isLoaded("exile_core")) return input.withAmount(left);
            if (extra == null) extra = new Extra(player);
            if (!extra.reserve(input, left)) return input.withAmount(left);
        }
        return null;
    }

    void commit() {
        held.forEach(ItemStack::shrink);
        if (!held.isEmpty()) player.getInventory().setChanged();
        if (extra != null) extra.commit();
    }

    @Override public void close() {
        if (extra != null) extra.close();
    }

    // Isolate the optional dependency so the base mod can still load by itself.
    private static final class Extra {
        private final com.cybersicilian.exile_core.storage.nearby.NearbySupplies supplies;
        Extra(ServerPlayer player) {
            supplies = new com.cybersicilian.exile_core.storage.nearby.NearbySupplies(player);
        }
        boolean reserve(CostInput input, int count) {
            return supplies.reserve(s -> s.getComponentsPatch().isEmpty() && input.matches(s), count);
        }
        void commit() { supplies.commit(); }
        void close() { supplies.close(); }
    }
}
