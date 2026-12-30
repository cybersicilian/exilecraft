package com.cybersicilian.exile_core.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

/**
 * A caller with a blank can ask the installed tool system what cutting and assembling it makes.
 * This is a quote, never an inventory operation. An absent provider or an unsupported combination yields nothing.
 * The caller owns collection, reserving the quoted ingredients and paying them once on completion.
 */
public final class FieldAssembly extends Event {
    public final ServerLevel level;
    public final Item target;
    public final Item blank;
    /** The two pieces used to tie the head. Unspecified requests use the provider's original cord binding. */
    @javax.annotation.Nullable public final Item binding;
    private ItemStack result = ItemStack.EMPTY;

    public FieldAssembly(ServerLevel level, Item target, Item blank) {
        this(level, target, blank, null);
    }

    public FieldAssembly(ServerLevel level, Item target, Item blank, @javax.annotation.Nullable Item binding) {
        this.binding = binding;
        this.level = level;
        this.target = target;
        this.blank = blank;
    }

    public ItemStack result() { return result.copy(); }

    public void offer(ItemStack made) {
        if (result.isEmpty() && made.is(target) && made.getCount() == 1) result = made.copy();
    }
}
