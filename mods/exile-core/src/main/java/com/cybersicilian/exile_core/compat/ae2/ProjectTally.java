package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import com.cybersicilian.exile_core.multiblock.ConstructionPlans;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseRegistry;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A storehouse order at the terminal. The controller in hand is the sample and counts toward the build. */
public final class ProjectTally {
    private ProjectTally() {}

    public static void init(IEventBus game) {
        game.addListener(ProjectTally::use);
    }

    private static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isSecondaryUseActive()
                || !event.getItemStack().is(StorehouseRegistry.CONTROLLER_ITEM.get())) return;
        var terminal = CyberJack.terminal(event.getLevel(), event);
        if (terminal.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.mayBuild()
                || !player.level().mayInteract(player, event.getPos())) return;
        if (!player.isCreative() && Acts.of(player) < 7) {
            tell(player, "locked");
            return;
        }
        var node = terminal.get().getGridNode();
        if (node == null || !node.isActive() || node.getGrid() == null) {
            tell(player, "offline");
            return;
        }
        order(player, node.getGrid(), player.getOffhandItem().is(Items.PAPER));
    }

    private record Line(AEItemKey key, int required, int carried, int available) {
        int needed() { return Math.max(0, required - carried); }
        int shortfall() { return Math.max(0, needed() - available); }
    }

    private static void order(ServerPlayer player, IGrid grid, boolean collect) {
        var definition = MultiblockTable.INSTANCE.get(StorehouseControllerBlockEntity.DEFINITION);
        if (definition.isEmpty()) {
            tell(player, "unavailable");
            return;
        }
        var network = grid.getStorageService().getInventory();
        var source = IActionSource.ofPlayer(player);
        var carried = ConstructionPlans.carried(player);
        // Respect a material already chosen by the builder. Otherwise use the best supplied alternative.
        var plan = ConstructionPlans.resolve(definition.get(), id -> {
            int inHand = carried.getOrDefault(id, 0);
            return inHand > 0 ? 1_000_000 + inHand : available(network, source, id);
        });
        if (!plan.complete()) {
            tell(player, "unavailable");
            return;
        }
        Map<String, Integer> bill = new LinkedHashMap<>();
        for (var cell : plan.cells()) bill.merge(cell.block(), 1, Integer::sum);
        var lines = bill.entrySet().stream().map(entry -> {
            String id = entry.getKey();
            return new Line(key(id), entry.getValue(), carried.getOrDefault(id, 0), available(network, source, id));
        }).toList();
        int total = lines.stream().mapToInt(Line::needed).sum();
        if (total == 0) {
            tell(player, "ready");
            return;
        }
        boolean missing = lines.stream().anyMatch(line -> line.shortfall() > 0);
        if (!collect || missing) {
            tell(player, "header", total);
            for (var line : lines) {
                tell(player, "line", line.key().toStack(1).getHoverName(), line.required(), line.carried(),
                        line.available(), line.shortfall());
            }
            if (!missing) tell(player, "collect");
            return;
        }
        // Use only open empty slots. A short powered extraction leaves the delivered blocks with the builder.
        var inventory = player.getInventory();
        var slots = new java.util.ArrayDeque<Integer>();
        for (int i = 0; i < inventory.items.size(); i++) {
            if (!InventoryLock.isLocked(player, i) && inventory.items.get(i).isEmpty()) slots.add(i);
        }
        int spaces = lines.stream().mapToInt(l -> (l.needed() + l.key().getMaxStackSize() - 1)
                / l.key().getMaxStackSize()).sum();
        if (spaces > slots.size()) {
            tell(player, "space", spaces - slots.size());
            return;
        }
        int moved = 0;
        for (var line : lines) {
            int left = line.needed();
            while (left > 0) {
                int amount = Math.min(left, line.key().getMaxStackSize());
                int got = (int) StorageHelper.poweredExtraction(grid.getEnergyService(), network, line.key(), amount, source);
                if (got > 0) {
                    inventory.setItem(slots.removeFirst(), line.key().toStack(got));
                    inventory.setChanged();
                    moved += got;
                }
                if (got < amount) {
                    tell(player, "partial", moved, total);
                    return;
                }
                left -= got;
            }
        }
        tell(player, "delivered", moved);
    }

    private static AEItemKey key(String block) {
        return AEItemKey.of(new ItemStack(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(block))));
    }

    private static int available(MEStorage network, IActionSource source, String id) {
        AEItemKey key = key(id);
        return key == null ? 0 : (int) network.extract(key, 1_000_000, Actionable.SIMULATE, source);
    }

    private static void tell(ServerPlayer player, String key, Object... arguments) {
        player.sendSystemMessage(Component.translatable("exile_core.tally." + key, arguments));
    }
}
