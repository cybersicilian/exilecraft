package io.github.stainlessstasis.manifold.factory_component.consumer;

import io.github.stainlessstasis.manifold.adapter.EdgeFlows;
import io.github.stainlessstasis.manifold.adapter.Flow;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

/**
 * The lab's item edge (#1145, #3257): one insert-only slot as {@code Capabilities.ItemHandler.BLOCK}, so a Create
 * funnel, a chute or a hopper at the end of a kit line feeds the lab before the engine's own lanes and containers exist
 * (the lab is Act 1; containers are Act 6). It takes, one payload per item, only what the lab's consumer accepts: kits
 * some queued technology costs, while its buffer has room. Nothing comes back out. Stacks with components are refused,
 * as at the container. Kits that actually enter are reported to {@link EdgeFlows}, so an adapted line that takes inputs
 * from the engine can replay into the lab while unloaded (#3257).
 */
public final class LabItemHandler implements IItemHandler {
    private final Supplier<Consumer> lab;
    private final Runnable changed;
    private final EdgeFlows flows;

    public LabItemHandler(Supplier<Consumer> lab, Runnable changed) {
        this(lab, changed, EdgeFlows.NONE);
    }

    public LabItemHandler(Supplier<Consumer> lab, Runnable changed, EdgeFlows flows) {
        this.lab = lab;
        this.changed = changed;
        this.flows = flows == null ? EdgeFlows.NONE : flows;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        Consumer consumer = lab.get();
        if (consumer == null || stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
        Payload kit = new Payload(ItemUtils.idOf(stack.getItem()));
        int moved = 0;
        if (simulate) {
            // canAccept counts the buffer; without accepting, one is all we can promise.
            moved = consumer.canAccept(kit) ? 1 : 0;
        } else {
            while (moved < stack.getCount() && consumer.canAccept(kit)) {
                consumer.accept(kit);
                moved++;
            }
            if (moved > 0) {
                changed.run();
                flows.crossed(Flow.Kind.ITEM, kit.itemId(), moved, true);
            }
        }
        return moved == 0 ? stack : stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        Consumer consumer = lab.get();
        return consumer != null && stack.getComponentsPatch().isEmpty()
                && consumer.canAccept(new Payload(ItemUtils.idOf(stack.getItem())));
    }
}
