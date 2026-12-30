package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.BuildNetwork.Delivery;
import com.cybersicilian.exile_command.net.BuildNetwork.Need;
import com.cybersicilian.exile_command.net.BuildNetwork.Site;
import com.cybersicilian.exile_command.net.BuildNetwork.Works;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The keeper can bring a plain door, bed or bench to an open bill, even when a barrel cannot hold one. */
public final class MaterialDelivery {
    private MaterialDelivery() {}

    private static boolean accepts(ItemStack stack, Item item) {
        return !stack.isEmpty() && stack.is(item) && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem();
    }

    /** One exact, reviewable amount. Nothing in the offhand, equipment, bags or named stacks is offered. */
    public static Optional<Delivery> quote(@Nullable Player keeper, Works book, Site site, Need line) {
        if (keeper == null || !book.mayPlan() || site.mode().held() || line.need() <= line.have()) return Optional.empty();
        var id = ResourceLocation.tryParse(line.item());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return Optional.empty();
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.BARRIER || item == Items.AIR) return Optional.empty();
        var items = keeper.getInventory().items;
        int held = 0;
        for (int i = 0; i < items.size(); i++) {
            var stack = items.get(i);
            if (accepts(stack, item) && !InventoryLock.isLocked(keeper, i)) held += stack.getCount();
        }
        int amount = Math.min(held, Math.min(64, line.need() - line.have()));
        if (amount <= 0) return Optional.empty();
        var order = new BuildNetwork.Order(book.townId(), site.key(), site.stage(), site.revision(), -1, book.first());
        return Optional.of(new Delivery(order, line, held, amount));
    }

    /** Caller has verified the active session and signature. Re-check town, site, bill and player on this thread. */
    public static boolean commit(ServerPlayer keeper, CommonsTowns.View town, Delivery msg) {
        var order = msg.order();
        var level = keeper.serverLevel();
        if (!keeper.server.isSameThread() || !town.id().equals(order.townId()) || order.change() != -1
                || order.site().isEmpty() || msg.quantity() <= 0 || msg.quantity() > 64) return false;
        var book = WorksBook.of(level, Optional.of(town), "", "", "", true, order.first(), BuildNetwork.Feedback.NONE, order.site());
        var row = book.rows().stream().filter(r -> r.site().key().equals(order.site())).findFirst().orElse(null);
        if (row == null || !row.needs().contains(msg.line())
                || quote(keeper, book, row.site(), msg.line()).filter(msg::equals).isEmpty()) return false;
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(msg.line().item()));
        int amount = msg.quantity();
        // Foreign plans can appear on a site without being eligible for construction-only stock. Never charge part.
        if (!ConstructionSupply.receiveExact(level, town.id(), town.hall(), item, amount)) return false;
        var items = keeper.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            var stack = items.get(i);
            if (!accepts(stack, item) || InventoryLock.isLocked(keeper, i)) continue;
            int take = Math.min(amount, stack.getCount());
            stack.shrink(take);
            amount -= take;
            if (amount == 0) break;
        }
        keeper.getInventory().setChanged();
        keeper.inventoryMenu.broadcastChanges();
        return true;
    }
}
