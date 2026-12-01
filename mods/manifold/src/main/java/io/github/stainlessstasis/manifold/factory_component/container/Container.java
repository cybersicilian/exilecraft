package io.github.stainlessstasis.manifold.factory_component.container;

import io.github.stainlessstasis.manifold.adapter.EdgeStore;
import io.github.stainlessstasis.manifold.factory_component.FactoryComponent;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Container implements Port, FactoryComponent, Steppable, EdgeStore {
    private final Payload[] slots;
    private @Nullable Port output;
    private int nextExtractIndex = 0;

    public Container(int slotCount) {
        this.slots = new Payload[slotCount];
    }

    public int getSlotCount() {
        return slots.length;
    }

    public @Nullable Payload getSlot(int index) {
        return slots[index];
    }

    public void setSlot(int index, @Nullable Payload payload) {
        slots[index] = payload;
    }

    public boolean isEmpty() {
        for (Payload slot : slots) if (slot != null) return false;
        return true;
    }

    public void clear() {
        Arrays.fill(slots, null);
    }

    public void setOutput(@Nullable Port output) {
        this.output = output;
    }

    @Override
    public void setOutputPort(int slot, Port port) {
        setOutput(port);
    }

    @Override
    public int outputSlotCount() {
        return 1;
    }

    @Override
    public boolean canAccept(Payload payload) {
        return findSlotFor(payload) >= 0;
    }

    @Override
    public void accept(Payload payload) {
        int index = findSlotFor(payload);
        if (index < 0) throw new IllegalStateException("Container has no room for this payload");
        Payload existing = slots[index];
        slots[index] = existing == null ? payload : existing.withCount(existing.count() + payload.count());
    }

    /** A matching partial stack with room for this payload, or the first empty slot; -1 if neither exists*/
    private int findSlotFor(Payload payload) {
        int maxStack = ItemUtils.maxStackSizeFor(payload.itemId());
        int firstEmpty = -1;
        for (int i = 0; i < slots.length; i++) {
            Payload slot = slots[i];
            if (slot == null) {
                if (firstEmpty < 0) firstEmpty = i;
                continue;
            }
            if (!slot.hasExtraData() && !payload.hasExtraData()
                    && slot.itemId().equals(payload.itemId())
                    && slot.count() + payload.count() <= maxStack) {
                return i;
            }
        }
        return firstEmpty;
    }

    // --- whole-item access by id, for adapted lines (#1144); plain stacks only, as the item edge keeps ---

    /** Items of {@code itemId} held in plain stacks. */
    public int countOf(ResourceLocation itemId) {
        int count = 0;
        for (Payload slot : slots) if (isPlain(slot, itemId)) count += slot.count();
        return count;
    }

    /** How many more items of {@code itemId} fit: room in its plain stacks and in empty slots. */
    public int roomFor(ResourceLocation itemId) {
        int maxStack = ItemUtils.maxStackSizeFor(itemId), room = 0;
        for (Payload slot : slots) {
            if (slot == null) room += maxStack;
            else if (isPlain(slot, itemId)) room += Math.max(0, maxStack - slot.count());
        }
        return room;
    }

    /** Takes up to {@code count} items of {@code itemId}; returns how many it took. */
    public int take(ResourceLocation itemId, int count) {
        int taken = 0;
        for (int i = 0; i < slots.length && taken < count; i++) {
            Payload slot = slots[i];
            if (!isPlain(slot, itemId)) continue;
            int moved = Math.min(count - taken, slot.count());
            slots[i] = moved < slot.count() ? slot.withCount(slot.count() - moved) : null;
            taken += moved;
        }
        return taken;
    }

    /** Puts up to {@code count} items of {@code itemId}, topping up its stacks first; returns how many fit. */
    public int put(ResourceLocation itemId, int count) {
        int maxStack = ItemUtils.maxStackSizeFor(itemId), put = 0;
        for (int i = 0; i < slots.length && put < count; i++) {
            Payload slot = slots[i];
            if (!isPlain(slot, itemId)) continue;
            int moved = Math.max(0, Math.min(count - put, maxStack - slot.count()));
            if (moved > 0) slots[i] = slot.withCount(slot.count() + moved);
            put += moved;
        }
        for (int i = 0; i < slots.length && put < count; i++) {
            if (slots[i] != null) continue;
            int moved = Math.min(count - put, maxStack);
            slots[i] = new Payload(itemId, moved);
            put += moved;
        }
        return put;
    }

    // --- as an adapted line's store (EdgeStore): whole amounts ---

    @Override public double available(ResourceLocation resource) { return countOf(resource); }
    @Override public double room(ResourceLocation resource) { return roomFor(resource); }
    @Override public void withdraw(ResourceLocation resource, double amount) { take(resource, (int) amount); }
    @Override public void deposit(ResourceLocation resource, double amount) { put(resource, (int) amount); }

    private static boolean isPlain(@Nullable Payload slot, ResourceLocation itemId) {
        return slot != null && !slot.hasExtraData() && slot.itemId().equals(itemId);
    }

    public void tick(long currentTick) {
        step(currentTick, 1);
    }

    /** Hands one item per tick of {@code dt} to the output, taking slots round-robin. */
    @Override
    public void step(long currentTick, int dt) {
        if (output == null) return;
        for (int handed = 0; handed < dt; handed++) {
            if (!handOverOne(Port.handOverAge(dt, handed))) return;
        }
    }

    private boolean handOverOne(int ageTicks) {
        for (int attempt = 0; attempt < slots.length; attempt++) {
            int i = (nextExtractIndex + attempt) % slots.length;
            Payload slot = slots[i];
            if (slot == null) continue;

            Payload single = slot.withCount(1);
            if (!output.canAccept(single)) continue;

            output.acceptAged(single, 0, ageTicks);
            slots[i] = slot.count() > 1 ? slot.withCount(slot.count() - 1) : null;
            nextExtractIndex = (i + 1) % slots.length;
            return true;
        }
        return false;
    }

    public List<Payload> snapshotSlots() {
        List<Payload> result = new ArrayList<>(slots.length);
        result.addAll(Arrays.asList(slots));
        return result;
    }

    public static Container restore(int slotCount, List<Payload> savedSlots) {
        Container container = new Container(slotCount);
        for (int i = 0; i < slotCount && i < savedSlots.size(); i++) {
            container.slots[i] = savedSlots.get(i);
        }
        return container;
    }
}