package io.github.stainlessstasis.manifold.factory_component.producer;


import io.github.stainlessstasis.manifold.util.Scheduler;
import io.github.stainlessstasis.manifold.factory_power.PowerConsumingFactoryComponent;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.factory_component.RunMeter;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class Producer implements PowerConsumingFactoryComponent, Steppable {
    public static final ResourceLocation DEFAULT_ITEM_TYPE = ItemUtils.idOf(Items.RAW_IRON);
    public static final long DEFAULT_INTERVAL_TICKS = 1;

    private ResourceLocation itemId;
    private long interval;
    private Port output;
    private final Scheduler scheduler;
    private Scheduler.@Nullable ScheduledTask productionTask;

    private int bufferedCount = 0;
    private boolean active = true;
    private long nextProductionTick;

    private boolean powered = true;
    private long pausedRemainingTicks = -1; // -1 = not paused
    private @Nullable ResourceLocation kind; // its machine kind, e.g. satiscraftory:miner_mk1; null runs free and clean
    private RunMeter meter = RunMeter.NONE;

    private Producer(ResourceLocation itemId, long interval, Port output, Scheduler scheduler, boolean active, int bufferedCount) {
        if (output == null) throw new IllegalArgumentException("Producer needs an output Port");
        this.itemId = itemId;
        this.interval = interval;
        this.output = output;
        this.scheduler = scheduler;
        this.active = active;
        this.bufferedCount = bufferedCount;
    }

    public Producer(ResourceLocation itemId, long interval, Port output, Scheduler scheduler) {
        this(itemId, interval, output, scheduler, true, 0);
        scheduleNextProduction(scheduler.getCurrentTick() + interval);
    }

    public long getPausedRemainingTicks() {
        return pausedRemainingTicks;
    }

    public static Producer restore(
            ResourceLocation itemId, long interval, Port output,
            Scheduler scheduler, boolean active, int bufferedCount, long nextProductionTick,
            boolean powered, long pausedRemainingTicks
    ) {
        Producer producer = new Producer(itemId, interval, output, scheduler, active, bufferedCount);
        producer.powered = powered;
        producer.pausedRemainingTicks = pausedRemainingTicks;
        if (powered && !producer.isBufferFull()) {
            producer.scheduleNextProduction(nextProductionTick);
        }
        return producer;
    }

    public void setOutput(@NotNull Port output) {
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

    private void scheduleNextProduction(long nextProductionTick) {
        this.nextProductionTick = nextProductionTick;
        if (productionTask != null) productionTask.cancel();
        productionTask = scheduler.schedule(nextProductionTick, this::produce);
    }

    public void cancelScheduledTask() {
        if (productionTask != null) {
            productionTask.cancel();
            productionTask = null;
        }
    }

    private void produce() {
        productionTask = null;
        if (!active || !powered) return;
        if (isBufferFull()) return;

        bufferedCount++;
        if (kind != null) meter.ran(kind, interval);
        scheduleNextProduction(scheduler.getCurrentTick() + interval);
    }

    public void tick(long currentTick) {
        step(currentTick, 1);
    }

    /** Hands buffered items to the output, one per tick of {@code dt}; production itself runs on the scheduler. */
    @Override
    public void step(long currentTick, int dt) {
        boolean wasFull = isBufferFull();
        int handed = 0;
        while (handed < dt && bufferedCount > 0) {
            Payload payload = new Payload(itemId, 1);
            if (!output.canAccept(payload)) break;
            output.acceptAged(payload, 0, Port.handOverAge(dt, handed));
            bufferedCount--;
            handed++;
        }

        if (handed > 0 && wasFull && active && powered) {
            scheduleNextProduction(currentTick + interval);
        }
    }

    public void setActive(boolean active) {
        boolean wasActive = this.active;
        this.active = active;
        if (active && !wasActive && powered) {
            scheduleNextProduction(scheduler.getCurrentTick());
        }
    }

    public boolean isActive() {
        return active;
    }

    public void setPowered(boolean powered) {
        boolean changed = this.powered != powered;
        this.powered = powered;

        if (!powered) {
            if (changed) pauseForPowerLoss();
            return;
        }

        if (changed) resumeFromPowerLoss();
        if (productionTask == null && active && !isBufferFull()) {
            scheduleNextProduction(scheduler.getCurrentTick() + interval);
        }
    }

    public boolean isPowered() {
        return powered;
    }

    @Override
    public void pauseForPowerLoss() {
        if (productionTask == null) return;
        pausedRemainingTicks = nextProductionTick - scheduler.getCurrentTick();
        productionTask.cancel();
        productionTask = null;
    }

    @Override
    public void resumeFromPowerLoss() {
        if (pausedRemainingTicks < 0) return;
        long remainingTicks = pausedRemainingTicks;
        pausedRemainingTicks = -1;

        if (active && !isBufferFull()) {
            scheduleNextProduction(scheduler.getCurrentTick() + remainingTicks);
        }
    }

    @Override
    public boolean isActivelyWorking() {
        return productionTask != null;
    }

    /** True when the buffer holds a full stack of {@link #itemId} and can't accept another produced item. */
    public boolean isBufferFull() {
        return bufferedCount >= ItemUtils.maxStackSizeFor(itemId);
    }

    public int getBufferCapacity() {
        return ItemUtils.maxStackSizeFor(itemId);
    }

    /** How many of {@link #itemId} are currently buffered, waiting to leave via output. */
    public int getBufferedCount() {
        return bufferedCount;
    }

    /** Sets the buffer to what a line replayed elsewhere left in it (#2215). */
    public void restoreBuffered(int count) {
        bufferedCount = Math.clamp(count, 0, getBufferCapacity());
    }

    /** Manually insert into the buffer (from GUI) */
    public int tryInsertBuffered(int amount) {
        int room = getBufferCapacity() - bufferedCount;
        int inserted = Math.min(amount, room);
        bufferedCount += inserted;
        return inserted;
    }

    /** Manually extract from the buffer (from GUI) */
    public int tryExtractBuffered(int amount) {
        if (amount <= 0 || bufferedCount <= 0) return 0;
        boolean wasFull = isBufferFull();
        int taken = Math.min(amount, bufferedCount);
        bufferedCount -= taken;
        // Funnels and manual extraction bypass step(). Wake a stalled, full producer once.
        if (wasFull && active && powered && productionTask == null) {
            scheduleNextProduction(scheduler.getCurrentTick() + interval);
        }
        return taken;
    }

    public void setBufferedCountClientSide(int amount) {
        this.bufferedCount = amount;
    }

    public void setKind(@Nullable ResourceLocation kind) {
        this.kind = kind;
    }

    public @Nullable ResourceLocation getKind() {
        return kind;
    }

    /** Told the interval each time an item is made, under {@link #getKind()}. */
    public void setRunMeter(RunMeter meter) {
        this.meter = meter;
    }

    public void setItemId(ResourceLocation itemId) {
        this.itemId = itemId;
    }
    public void setItemId(Item item) {
        this.itemId = ItemUtils.idOf(item);
    }
    public ResourceLocation getItemId() {
        return itemId;
    }

    public void setInterval(long interval) {
        this.interval = interval;
    }
    public long getInterval() {
        return interval;
    }


    /** Only meaningful when the buffer isn't full and the producer is powered; a full or unpowered producer has no standing scheduled event. */
    public long getNextProductionTick() {
        return nextProductionTick;
    }
}