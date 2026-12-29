package com.li64.tide.data.rods;

//? if >=1.21 {
import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class BaitContents {
    public static final Codec<BaitContents> CODEC = ItemStack.CODEC.listOf().xmap(BaitContents::new, contents -> contents.items);
    public static final StreamCodec<RegistryFriendlyByteBuf, BaitContents> STREAM_CODEC = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()).map(BaitContents::new, contents -> contents.items);

    private final List<ItemStack> items;

    public BaitContents() {
        this(List.of());
    }

    public BaitContents(List<ItemStack> items) {
        this.items = items;
    }

    public List<ItemStack> items() {
        return items;
    }

    public ItemStack get(int index) {
        return items().get(index);
    }

    public int size() {
        return this.items.size();
    }

    public boolean isEmpty() {
        return this.items.isEmpty();
    }

    @SuppressWarnings("deprecation")
    public boolean equals(Object other) {
        if (this == other) return true;
        if (other instanceof BaitContents contents)
            return ItemStack.listMatches(this.items, contents.items);
        return false;
    }

    @SuppressWarnings("deprecation")
    public int hashCode() {
        return ItemStack.hashStackList(this.items);
    }

    public String toString() {
        return "BaitContents" + this.items;
    }

    @SuppressWarnings("SimplifyStreamApiCallChains")
    public static class Mutable {
        private final List<ItemStack> items;

        public Mutable(BaitContents contents) {
            if (contents == null) this.items = new ArrayList<>();
            else this.items = new ArrayList<>(contents.items);
        }

        private int findStackIndex(ItemStack stack) {
            for (int i = 0; i < this.items.size(); i++) {
                if (ItemStack.isSameItemSameComponents(this.items.get(i), stack)) return i;
            }
            return -1;
        }

        // inserts stack to the contents
        public void tryInsert(ItemStack stack, int maxStacks) {
            if (stack.isEmpty() || !stack.getItem().canFitInsideContainerItems()) return;

            int index = this.findStackIndex(stack);
            int count = stack.getCount();

            if (index != -1 && stack.isStackable()) {
                ItemStack current = this.items.get(index);

                int stackSize = stack.getMaxStackSize();
                int amountToAdd = Math.min(stackSize - current.getCount(), stack.getCount());

                ItemStack added = current.copyWithCount(current.getCount() + amountToAdd);
                stack.shrink(amountToAdd);

                this.items.set(index, added);
            }
            else if (items.size() < maxStacks) this.items.add(stack.split(count));
        }

        // transfer items from slot to contents
        public void tryTransfer(Slot slot, Player player, int maxStacks) {
            ItemStack slotStack = slot.safeTake(slot.getItem().getCount(), slot.getMaxStackSize(), player);
            this.tryInsert(slotStack, maxStacks);
            if (!slotStack.isEmpty()) slot.safeInsert(slotStack);
        }

        @Nullable
        public ItemStack removeStack() {
            if (this.items.isEmpty()) return null;
            return this.items.removeFirst().copy();
        }

        public void shrinkStack(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return;
            int index = findStackIndex(stack);
            if (index == -1) return;
            // Exilecraft fork (FORK.md, change 8): bait that takes damage (a lure) wears by one instead of being eaten.
            ItemStack bait = this.items.get(index);
            if (bait.isDamageableItem()) {
                ItemStack worn = bait.copy();
                worn.setDamageValue(worn.getDamageValue() + 1);
                if (worn.getDamageValue() >= worn.getMaxDamage()) worn.setCount(0);
                this.items.set(index, worn);
                return;
            }
            this.items.set(index, bait.copyWithCount(bait.getCount() - 1));
        }

        public void shrinkAll() {
            this.items.stream().forEach(this::shrinkStack);
            this.items.removeIf(stack -> stack == null || stack.isEmpty());
        }

        /**
         * Exilecraft fork (FORK.md, change 22): one fish's worth of every bait is used unless the catch gates say the
         * fish left it on the hook ({@code "bait_kept"}); returns the baits that were used.
         */
        public List<ItemStack> shrinkEaten(@Nullable net.minecraft.world.entity.player.Player angler,
                                           net.minecraft.util.RandomSource rng) {
            List<ItemStack> eaten = new java.util.ArrayList<>();
            for (ItemStack bait : List.copyOf(this.items)) {
                if (bait == null || bait.isEmpty()) continue;
                double kept = com.li64.tide.compat.CatchGates.baitKept(angler, bait);
                if (kept > 0 && rng.nextDouble() < kept) continue;
                eaten.add(bait.copyWithCount(1));
                this.shrinkStack(bait);
            }
            this.items.removeIf(stack -> stack == null || stack.isEmpty());
            return eaten;
        }

        public BaitContents toImmutable() {
            return new BaitContents(List.copyOf(this.items));
        }

        public boolean isEmpty() {
            return this.items.isEmpty();
        }
    }
}
//?} else {
/*import com.google.common.collect.ImmutableList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class BaitContents implements TooltipComponent {
    public static final int MAX_STACKS = 3;
    private final List<ItemStack> items;

    public BaitContents() {
        this(List.of());
    }

    public BaitContents(List<ItemStack> items) {
        this.items = items;
    }

    public List<ItemStack> items() {
        return items;
    }

    public ItemStack get(int index) {
        return items().get(index);
    }

    public int size() {
        return this.items.size();
    }

    public boolean isEmpty() {
        return this.items.isEmpty();
    }

    public String toString() {
        return "BaitContents" + this.items;
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("size", size());
        for (int i = 0; i < size(); i++) tag.put("item-" + i, items.get(i).save(new CompoundTag()));
        return tag;
    }

    public static BaitContents fromNbt(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return new BaitContents();
        ImmutableList.Builder<ItemStack> itemsBuilder = ImmutableList.builder();
        int size = tag.getInt("size");
        for (int i = 0; i < size; i++) itemsBuilder.add(ItemStack.of(tag.getCompound("item-" + i)));
        return new BaitContents(itemsBuilder.build());
    }

    @SuppressWarnings("SimplifyStreamApiCallChains")
    public static class Mutable {
        private final List<ItemStack> items;

        public Mutable(BaitContents contents) {
            if (contents == null) this.items = new ArrayList<>();
            else this.items = new ArrayList<>(contents.items);
        }

        private int findStackIndex(ItemStack stack) {
            for (int i = 0; i < this.items.size(); ++i) {
                if (ItemStack.isSameItemSameTags(this.items.get(i), stack)) {
                    return i;
                }
            }
            return -1;
        }

        // inserts stack to the contents
        public void tryInsert(ItemStack stack, int maxStacks) {
            if (stack.isEmpty() || !stack.getItem().canFitInsideContainerItems()) return;

            int index = this.findStackIndex(stack);
            int count = stack.getCount();

            if (index != -1 && stack.isStackable()) {
                ItemStack current = this.items.get(index);

                int stackSize = stack.getMaxStackSize();
                int amountToAdd = Math.min(stackSize - current.getCount(), stack.getCount());

                ItemStack added = current.copyWithCount(current.getCount() + amountToAdd);
                stack.shrink(amountToAdd);

                this.items.set(index, added);
            }
            else if (items.size() < maxStacks) this.items.add(stack.split(count));
        }

        // transfer items from slot to contents
        public void tryTransfer(Slot slot, Player player, int maxStacks) {
            ItemStack slotStack = slot.safeTake(slot.getItem().getCount(), slot.getMaxStackSize(), player);
            this.tryInsert(slotStack, maxStacks);
            if (!slotStack.isEmpty()) slot.safeInsert(slotStack);
        }

        @Nullable
        public ItemStack removeStack() {
            if (this.items.isEmpty()) {
                return null;
            } else {
                return this.items.remove(0).copy();
            }
        }

        public void shrinkStack(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return;
            int index = findStackIndex(stack);
            if (index == -1) return;
            this.items.get(index).shrink(1);
        }

        public void shrinkAll() {
            this.items.stream().forEach(this::shrinkStack);
            this.items.removeIf(stack -> stack == null || stack.isEmpty());
        }

        public BaitContents toImmutable() {
            return new BaitContents(List.copyOf(this.items));
        }

        public boolean isEmpty() {
            return this.items.isEmpty();
        }
    }
}
*///?}