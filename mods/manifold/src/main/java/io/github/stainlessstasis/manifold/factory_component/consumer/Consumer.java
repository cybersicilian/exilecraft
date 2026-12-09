package io.github.stainlessstasis.manifold.factory_component.consumer;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.factory_component.FactoryComponent;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;


public class Consumer implements Port, FactoryComponent, Steppable {
    private final int capacity;
    private final int processTime;
    private Direction inputDirection;
    private final Deque<Payload> buffer = new ArrayDeque<>();
    private @Nullable Payload processing = null;
    private long processStartTick = -1;
    private int consumedCount = 0;
    private int measuredWindow = 0;

    public Consumer(int capacity, int processTime) {
        this.capacity = capacity;
        this.processTime = processTime;
    }

    @Override
    public boolean canAccept(Payload payload) {
        return buffer.size() < capacity + ClockSettings.perWindow(measuredWindow, processTime + 1L);
    }

    @Override
    public void setMeasuredWindow(int ticks) {
        this.measuredWindow = ticks;
    }

    @Override
    public void accept(Payload payload) {
        if (!canAccept(payload)) throw new IllegalStateException("Consumer buffer overflow");
        buffer.add(payload);
    }

    public void tick(long currentTick) {
        step(currentTick, 1);
    }

    /**
     * Runs the ticks {@code currentTick - dt + 1 .. currentTick} as the per-tick consumer would: each tick an idle
     * consumer takes the next buffered item, and an item finishes {@code processTime} ticks after it started.
     */
    @Override
    public void step(long currentTick, int dt) {
        long tick = currentTick - dt + 1;
        while (tick <= currentTick) {
            if (processing == null) {
                if (buffer.isEmpty()) return;
                processing = buffer.poll();
                processStartTick = tick;
            }
            long done = Math.max(processStartTick + processTime, tick);
            if (done > currentTick) return;
            consumedCount++;
            processing = null;
            tick = done + 1;
        }
    }

    public int getConsumedCount() {
        return consumedCount;
    }

    public int getBufferedCount() {
        return buffer.size();
    }

    public boolean isProcessing() {
        return processing != null;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getProcessTime() {
        return processTime;
    }

    public void setInputDirection(Direction direction) {
        this.inputDirection = direction;
    }

    public boolean acceptsFrom(Direction direction) {
        return inputDirection == null || direction == inputDirection;
    }

    public List<ResourceLocation> getBufferedItemIds() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (Payload payload : buffer) ids.add(payload.itemId());
        return ids;
    }

    /** ResourceLocation of the item currently mid-process, or null if nothing is processing. */
    public @Nullable ResourceLocation getProcessingItemId() {
        return processing != null ? processing.itemId() : null;
    }

    public long getProcessStartTick() {
        return processStartTick;
    }

    /** Sets the buffer to what a line replayed elsewhere left, and counts what it consumed there (#2215). */
    public void restoreBuffer(List<ResourceLocation> buffered, int consumedThere) {
        buffer.clear();
        processing = null;
        processStartTick = -1;
        for (ResourceLocation id : buffered) if (buffer.size() < capacity) buffer.add(new Payload(id));
        consumedCount += Math.max(0, consumedThere);
    }

    public static Consumer restore(
            int capacity, int processTime, List<ResourceLocation> bufferedItemIds, ResourceLocation processingItemId, long processStartTick, int consumedCount)
    {
        Consumer consumer = new Consumer(capacity, processTime);
        for (ResourceLocation itemId : bufferedItemIds) consumer.buffer.add(new Payload(itemId));
        if (processingItemId != null) {
            consumer.processing = new Payload(processingItemId);
            consumer.processStartTick = processStartTick;
        }
        consumer.consumedCount = consumedCount;
        return consumer;
    }

    @Override
    public void setOutputPort(int slot, Port port) {
        Manifold.LOGGER.warn("setOutputPort on Consumer is no-op");
    }

    @Override
    public int outputSlotCount() {
        Manifold.LOGGER.warn("outputSlotCount on Consumer is no-op (will always be 0)");
        return 0;
    }
}

