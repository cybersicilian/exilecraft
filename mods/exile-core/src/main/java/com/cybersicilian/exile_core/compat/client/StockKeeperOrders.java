package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.simibubi.create.content.logistics.stockTicker.CraftableBigItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Stage a complete crafting request from the Ledger. The stock keeper keeps its own address and send action. */
public final class StockKeeperOrders implements RecipeBook.Screens {
    @Override
    public Leaf.Fill fill(AbstractContainerScreen<?> screen, Leaf leaf) {
        if (!(screen instanceof StockKeeperRequestScreen keeper) || keeper.isSchematicListMode() || leaf.id() == null)
            return null;
        var level = Minecraft.getInstance().level;
        var hand = level.getRecipeManager().byKey(leaf.id()).orElse(null);
        if (hand == null || !GridShapedRecipe.expanded(hand.value())) return null;
        return new Order(keeper, (GridShapedRecipe) hand.value(), hand.value().getResultItem(level.registryAccess()));
    }

    private record Order(StockKeeperRequestScreen keeper, GridShapedRecipe recipe, ItemStack output) implements Leaf.Fill {
        @Override public boolean ready() {
            return keeper.itemsToOrder.isEmpty() && keeper.recipesToOrder.isEmpty()
                    && keeper.getMenu().contentHolder.getLastClientsideStockSnapshotAsSummary() != null;
        }

        @Override public List<Component> why() {
            return List.of(Component.translatable(ready() ? "exile_core.assembly_order.prepare" : "exile_core.assembly_order.busy"));
        }

        @Override public void go(boolean most) {
            if (!ready()) return;
            var order = new CraftableBigItemStack(output.copyWithCount(1), recipe);
            order.count = 0;
            keeper.recipesToOrder.add(order);
            keeper.requestCraftable(order, output.getCount());
            if (order.count == 0) {
                keeper.recipesToOrder.remove(order);
                keeper.itemsToOrder.clear(); // ready() required an empty draft
                Minecraft.getInstance().player.displayClientMessage(Component.translatable("exile_core.assembly_order.short"), true);
            }
        }
    }
}
