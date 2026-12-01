package io.github.stainlessstasis.manifold.factory_component.container;

import io.github.stainlessstasis.manifold.adapter.EdgeFlows;
import io.github.stainlessstasis.manifold.adapter.EdgeStore;
import io.github.stainlessstasis.manifold.adapter.Flow;
import io.github.stainlessstasis.manifold.rules.TransferBudget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

/**
 * The fluid edge (#1272): one tank of one fluid beside a container's slots, as {@code Capabilities.FluidHandler.BLOCK},
 * so pipes and pumps put fluid into the engine and take it out. In mB (#35). Each way is rate-limited like the item
 * edge, from a {@link TransferBudget} refilled by game time. Fluids with components are refused, as items with
 * components are: the tank keeps only the fluid's id and amount. What really crosses is reported to {@link EdgeFlows},
 * so the adapters count a fluid-fed or fluid-giving foreign line's rate here.
 *
 * <p>The tank belongs to the factory network ({@code adapter.ForeignLines}), like the grid interface's FE store: it
 * stays while the container's chunk is unloaded, an adapted line fills and drains it there through {@link #countOf},
 * {@link #roomFor}, {@link #take} and {@link #put} (never through the capability), and it is saved under the network's
 * {@code adapters} key. The container's own model (item slots, lane output) is unchanged: the engine moves no fluid
 * itself, so the tank is a buffer between foreign lines and the engine's adapters.
 */
public final class ContainerTank implements IFluidHandler, EdgeStore {
    /** Five buckets a second each way. */
    public static final int MB_PER_TICK = 250;
    public static final double BURST_TICKS = 20;
    /** Sixteen buckets: more than three seconds at the full rate, so a 20-tick step can always draw a step's worth. */
    public static final int CAPACITY_MB = 16_000;

    private final int capacityMb;
    private final TransferBudget in = new TransferBudget(MB_PER_TICK, BURST_TICKS);
    private final TransferBudget out = new TransferBudget(MB_PER_TICK, BURST_TICKS);
    private @Nullable ResourceLocation fluid;
    private int amountMb;
    private LongSupplier gameTime = () -> 0;
    private EdgeFlows flows = EdgeFlows.NONE;
    private Runnable changed = () -> {};

    public ContainerTank(int capacityMb) {
        this.capacityMb = capacityMb;
    }

    /** Wires the capability side: the clock its budgets refill by, the crossing counter and the save mark. */
    public void bind(LongSupplier gameTime, EdgeFlows flows, Runnable changed) {
        this.gameTime = gameTime;
        this.flows = flows;
        this.changed = changed;
    }

    public @Nullable ResourceLocation fluid() { return fluid; }
    public int amountMb() { return amountMb; }
    public int capacityMb() { return capacityMb; }

    /** Sets the contents directly (loading a save, tests); an empty amount clears the fluid. */
    public void set(@Nullable ResourceLocation fluidId, int mb) {
        amountMb = fluidId == null ? 0 : Math.clamp(mb, 0, capacityMb);
        fluid = amountMb > 0 ? fluidId : null;
    }

    // --- by id, for adapted lines: the same shape as Container's whole-item access ---

    /** mB of {@code fluidId} held. */
    public int countOf(ResourceLocation fluidId) {
        return fluidId.equals(fluid) ? amountMb : 0;
    }

    /** How many more mB of {@code fluidId} fit: all of the room when empty or holding it, none when holding another. */
    public int roomFor(ResourceLocation fluidId) {
        return fluid == null || fluid.equals(fluidId) ? capacityMb - amountMb : 0;
    }

    /** Takes up to {@code mb} of {@code fluidId}; returns how much it took. */
    public int take(ResourceLocation fluidId, int mb) {
        int moved = Math.min(Math.max(mb, 0), countOf(fluidId));
        if (moved > 0) set(fluid, amountMb - moved);
        return moved;
    }

    /** Puts up to {@code mb} of {@code fluidId}; returns how much fit. */
    public int put(ResourceLocation fluidId, int mb) {
        int moved = Math.min(Math.max(mb, 0), roomFor(fluidId));
        if (moved > 0) set(fluidId, amountMb + moved);
        return moved;
    }

    // --- as an adapted line's store (EdgeStore): whole mB ---

    @Override public double available(ResourceLocation resource) { return countOf(resource); }
    @Override public double room(ResourceLocation resource) { return roomFor(resource); }
    @Override public void withdraw(ResourceLocation resource, double amount) { take(resource, (int) amount); }
    @Override public void deposit(ResourceLocation resource, double amount) { put(resource, (int) amount); }

    // --- the capability ---

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public @NotNull FluidStack getFluidInTank(int tank) {
        Fluid held = heldFluid();
        return held == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(held, amountMb);
    }

    @Override
    public int getTankCapacity(int tank) {
        return capacityMb;
    }

    @Override
    public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
        return !stack.isEmpty() && stack.isComponentsPatchEmpty() && roomFor(idOf(stack)) > 0;
    }

    @Override
    public int fill(@NotNull FluidStack resource, @NotNull FluidAction action) {
        if (resource.isEmpty() || !resource.isComponentsPatchEmpty()) return 0;
        ResourceLocation id = idOf(resource);
        long now = gameTime.getAsLong();
        int moved = Math.min(resource.getAmount(), Math.min(roomFor(id), in.available(now)));
        if (moved <= 0) return 0;
        if (action.execute()) {
            put(id, moved);
            in.spend(now, moved);
            changed.run();
            flows.crossed(Flow.Kind.FLUID, id, moved, true);
        }
        return moved;
    }

    @Override
    public @NotNull FluidStack drain(@NotNull FluidStack resource, @NotNull FluidAction action) {
        if (resource.isEmpty() || !resource.isComponentsPatchEmpty() || !idOf(resource).equals(fluid)) return FluidStack.EMPTY;
        return drain(resource.getAmount(), action);
    }

    @Override
    public @NotNull FluidStack drain(int maxDrain, @NotNull FluidAction action) {
        Fluid held = heldFluid();
        if (held == Fluids.EMPTY || maxDrain <= 0) return FluidStack.EMPTY;
        ResourceLocation id = fluid;
        long now = gameTime.getAsLong();
        int moved = Math.min(Math.min(maxDrain, amountMb), out.available(now));
        if (moved <= 0) return FluidStack.EMPTY;
        if (action.execute()) {
            take(id, moved);
            out.spend(now, moved);
            changed.run();
            flows.crossed(Flow.Kind.FLUID, id, moved, false);
        }
        return new FluidStack(held, moved);
    }

    /** The held fluid, or {@link Fluids#EMPTY} when empty or its mod is gone. */
    private Fluid heldFluid() {
        return fluid == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(fluid);
    }

    private static ResourceLocation idOf(FluidStack stack) {
        return BuiltInRegistries.FLUID.getKey(stack.getFluid());
    }
}
