package io.github.stainlessstasis.manifold.factory_component.generator;

import io.github.stainlessstasis.manifold.util.Scheduler;
import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.RunMeter;
import io.github.stainlessstasis.manifold.factory_power.PowerProducingFactoryComponent;
import io.github.stainlessstasis.manifold.recipe.GeneratorFuel;
import io.github.stainlessstasis.manifold.recipe.ManifoldGeneratorFuels;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public class Generator implements Port, PowerProducingFactoryComponent {
    private static final int MAX_CAPACITY = 64;

    private final ResourceLocation generatorType;
    private final double powerRate;
    private final Scheduler scheduler;

    private Direction inputDirection;
    private @Nullable ResourceLocation heldItemId;
    private @Nullable ResourceLocation burningItemId;
    private int heldCount;
    private boolean burning;
    private long burnEndTick = -1;
    private long burnDurationTicks = -1;
    private Scheduler.@Nullable ScheduledTask burnTask;
    private RunMeter meter = RunMeter.NONE;

    public Generator(ResourceLocation generatorType, double powerRate, Scheduler scheduler) {
        this.generatorType = generatorType;
        this.powerRate = powerRate;
        this.scheduler = scheduler;
    }

    public static Generator restore(
            ResourceLocation generatorType, double powerRate, Scheduler scheduler,
            @Nullable ResourceLocation heldItemId, int heldCount, boolean burning, long burnEndTick,
            @Nullable ResourceLocation burningItemId, long burnDurationTicks
    ) {
        Generator generator = new Generator(generatorType, powerRate, scheduler);
        generator.heldItemId = heldItemId;
        generator.heldCount = heldCount;
        generator.burning = burning;
        generator.burnEndTick = burnEndTick;
        generator.burningItemId = burningItemId;
        generator.burnDurationTicks = burnDurationTicks;

        if (burning) {
            generator.burnTask = scheduler.schedule(burnEndTick, generator::finishBurning);
        } else {
            generator.tryStartBurning();
        }
        return generator;
    }

    /** Told each fuel item's burn time when it burns out, under the generator type (its kind). */
    public void setRunMeter(RunMeter meter) {
        this.meter = meter;
    }

    public void setInputDirection(Direction direction) {
        this.inputDirection = direction;
    }

    public boolean acceptsFrom(Direction direction) {
        return inputDirection == null || direction == inputDirection.getOpposite();
    }

    @Override
    public boolean canAccept(Payload payload) {
        if (heldItemId != null && !heldItemId.equals(payload.itemId())) return false;
        if (heldCount + payload.count() > capacityFor(payload.itemId())) return false;
        return ManifoldGeneratorFuels.isValidFuel(generatorType, payload.itemId());
    }

    @Override
    public void accept(Payload payload) {
        if (!canAccept(payload)) {
            throw new IllegalStateException("Generator at capacity or item mismatch, cannot accept " + payload);
        }
        if (heldItemId == null) heldItemId = payload.itemId();
        heldCount += payload.count();
        tryStartBurning();
    }

    public int tryExtractHeld(int amount) {
        if (amount <= 0 || heldCount <= 0) return 0;
        int taken = Math.min(amount, heldCount);
        heldCount -= taken;
        if (heldCount == 0) heldItemId = null;
        return taken;
    }

    public void setHeldClientSide(@Nullable ResourceLocation itemId, int amount) {
        this.heldItemId = itemId;
        this.heldCount = amount;
    }

    private void tryStartBurning() {
        if (burning || heldItemId == null || heldCount <= 0) return;

        GeneratorFuel fuel = ManifoldGeneratorFuels.get(generatorType, heldItemId);
        // A pack reload may withdraw a fuel recipe while an earlier load is still burning.
        // Keep the remaining stack available for withdrawal. Only a valid burn spends it.
        if (fuel == null) return;

        burningItemId = heldItemId;
        burnDurationTicks = fuel.burnTicks();

        heldCount--;
        burning = true;
        burnEndTick = scheduler.getCurrentTick() + fuel.burnTicks();
        burnTask = scheduler.schedule(burnEndTick, this::finishBurning);

        if (heldCount == 0) heldItemId = null;
    }

    private void finishBurning() {
        burnTask = null;
        meter.ran(generatorType, burnDurationTicks);
        burning = false;
        tryStartBurning();
    }

    private long pausedBurnTicks = -1;

    /** Holds what a line replayed elsewhere left in the burner (#2215); the burn under way was the replay's. */
    public void restoreHeld(@Nullable ResourceLocation itemId, int count) {
        cancelScheduledTask();
        pausedBurnTicks = -1;
        burning = false;
        heldItemId = count > 0 ? itemId : null;
        heldCount = heldItemId == null ? 0 : Math.min(count, capacityFor(heldItemId));
        tryStartBurning();
    }

    /** Stops the burn under way without finishing it, for a line handed elsewhere (#2215). */
    public void suspend() {
        if (burnTask != null) {
            pausedBurnTicks = Math.max(0, burnEndTick - scheduler.getCurrentTick());
        }
        cancelScheduledTask();
    }

    /** Restarts a burn paused by {@link #suspend()} when a hand-over is refused (#3213). */
    public void resume() {
        if (pausedBurnTicks < 0) return;
        long remaining = pausedBurnTicks;
        pausedBurnTicks = -1;
        if (burning && burnTask == null) {
            burnEndTick = scheduler.getCurrentTick() + remaining;
            burnTask = scheduler.schedule(burnEndTick, this::finishBurning);
        }
    }

    public void cancelScheduledTask() {
        if (burnTask != null) {
            burnTask.cancel();
            burnTask = null;
        }
    }

    @Override
    public double getSupplyRate() {
        return burning ? powerRate : 0d;
    }

    @Override
    public void setOutputPort(int slot, Port port) {}

    @Override
    public int outputSlotCount() {
        return 0;
    }

    public ResourceLocation getGeneratorType() {
        return generatorType;
    }

    public double getPowerRate() {
        return powerRate;
    }

    private static int capacityFor(ResourceLocation itemId) {
        return Math.min(MAX_CAPACITY, ItemUtils.maxStackSizeFor(itemId));
    }

    public int getRoomFor(ResourceLocation itemId) {
        if (heldItemId != null && !heldItemId.equals(itemId)) return 0;
        return capacityFor(itemId) - heldCount;
    }

    public int getCapacity() {
        return heldItemId != null ? capacityFor(heldItemId) : MAX_CAPACITY;
    }

    public @Nullable ResourceLocation getHeldItemId() {
        return heldItemId;
    }

    public int getHeldCount() {
        return heldCount;
    }

    public boolean isBurning() {
        return burning;
    }

    public long getBurnEndTick() {
        return burnEndTick;
    }

    public @Nullable ResourceLocation getBurningItemId() {
        return burningItemId;
    }

    public long getBurnDurationTicks() {
        return burnDurationTicks;
    }

    @Override
    public boolean isActivelyWorking() {
        return burning;
    }
}