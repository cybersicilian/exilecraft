package io.github.stainlessstasis.manifold.factory_component.container;

import io.github.stainlessstasis.manifold.adapter.EdgeFlows;
import io.github.stainlessstasis.manifold.adapter.Flow;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.PayloadItems;
import io.github.stainlessstasis.manifold.rules.TransferBudget;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

import java.util.function.LongSupplier;

/**
 * The item edge: a container's slots as {@code Capabilities.ItemHandler.BLOCK}, so hoppers, Create funnels and AE2
 * put items into the engine and take them out. Each way is rate-limited like the container's own output (one item a
 * tick), refilled by game time so the rate holds however often a caller comes. Stacks with components are refused:
 * a payload keeps only the item and count. What really crosses is reported to {@link EdgeFlows} (#1144: the adapters
 * count a foreign line's rates here, without polling it).
 */
public final class ContainerItemHandler implements IItemHandler {
    public static final double ITEMS_PER_TICK = 1;
    public static final double BURST_TICKS = 20;

    private final Container container;
    private final LongSupplier gameTime;
    private final Runnable changed;
    private final EdgeFlows flows;
    private final TransferBudget in = new TransferBudget(ITEMS_PER_TICK, BURST_TICKS);
    private final TransferBudget out = new TransferBudget(ITEMS_PER_TICK, BURST_TICKS);

    public ContainerItemHandler(Container container, LongSupplier gameTime, Runnable changed, EdgeFlows flows) {
        this.container = container;
        this.gameTime = gameTime;
        this.changed = changed;
        this.flows = flows;
    }

    @Override
    public int getSlots() {
        return container.getSlotCount();
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        Payload payload = container.getSlot(slot);
        ItemStack stack = payload == null ? null : PayloadItems.toItemStack(payload);
        return stack == null ? ItemStack.EMPTY : stack;
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
        Payload incoming = PayloadItems.fromItemStack(stack);
        Payload existing = container.getSlot(slot);
        int room;
        if (existing == null) room = ItemUtils.maxStackSizeFor(incoming.itemId());
        else if (existing.hasExtraData() || !existing.itemId().equals(incoming.itemId())) room = 0;
        else room = ItemUtils.maxStackSizeFor(incoming.itemId()) - existing.count();

        long now = gameTime.getAsLong();
        int moved = Math.min(stack.getCount(), Math.min(room, in.available(now)));
        if (moved <= 0) return stack;
        if (!simulate) {
            container.setSlot(slot, existing == null ? incoming.withCount(moved) : existing.withCount(existing.count() + moved));
            in.spend(now, moved);
            changed.run();
            flows.crossed(Flow.Kind.ITEM, incoming.itemId(), moved, true);
        }
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        Payload existing = container.getSlot(slot);
        if (existing == null || amount <= 0) return ItemStack.EMPTY;

        long now = gameTime.getAsLong();
        int moved = Math.min(Math.min(amount, existing.count()), out.available(now));
        if (moved <= 0) return ItemStack.EMPTY;
        ItemStack result = PayloadItems.toItemStack(existing.itemId(), moved);
        if (result == null) return ItemStack.EMPTY;
        if (!simulate) {
            container.setSlot(slot, moved < existing.count() ? existing.withCount(existing.count() - moved) : null);
            out.spend(now, moved);
            changed.run();
            flows.crossed(Flow.Kind.ITEM, existing.itemId(), moved, false);
        }
        return result;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return stack.getComponentsPatch().isEmpty();
    }
}
