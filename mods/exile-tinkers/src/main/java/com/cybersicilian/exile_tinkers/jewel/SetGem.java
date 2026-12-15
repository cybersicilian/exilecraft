package com.cybersicilian.exile_tinkers.jewel;

import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * The cut gem set in a {@link Jewelry#SETTING} part: one stack, held by value. An {@link ItemStack} has no
 * {@code equals} or {@code hashCode} of its own, and a data component's value must have both (NeoForge checks it when
 * the component is set), so the stack is wrapped here and compared by item and components. It saves as the bare stack,
 * the same as before the wrapper.
 */
public record SetGem(ItemStack stack) {
    public static final Codec<SetGem> CODEC = ItemStack.SINGLE_ITEM_CODEC.xmap(SetGem::new, SetGem::stack);
    public static final StreamCodec<RegistryFriendlyByteBuf, SetGem> STREAM =
            ItemStack.STREAM_CODEC.map(SetGem::new, SetGem::stack);

    /** Keeps its own single copy, so the caller's stack can change without changing the component. */
    public SetGem {
        stack = stack.copyWithCount(1);
    }

    /** A copy of the gem: a component's value is never handed out to be changed. */
    public ItemStack gem() {
        return stack.copy();
    }

    /** The gem set in {@code setting}, or the empty stack. */
    public static ItemStack in(ItemStack setting) {
        SetGem set = setting.get(Jewelry.SET_GEM.get());
        return set == null ? ItemStack.EMPTY : set.gem();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SetGem other && ItemStack.matches(stack, other.stack);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(stack);
    }
}
