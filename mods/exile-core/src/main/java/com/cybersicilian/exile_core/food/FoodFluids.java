package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Food fluids keep their age (#1051, Ian 30 Nov): a spoiling bowl or bottle drained into a tank gives a fluid that
 * carries its {@link FluidBatch}; batches poured together take the volume-weighted day, so tanks and pipes never
 * refuse to mix two days of one soup; a vessel filled from it takes that day. Fluids that don't spoil carry no batch
 * and behave as before; a tank in a cold room ages its batch slower ({@link #keep}). The hooks: {@code FluidStackBatchMixin} (two batches of one fluid are the same fluid),
 * {@code FluidTankBatchMixin} (NeoForge's tank, which Create's tanks, basins, drains and spouts extend, averages on
 * fill), the Create emptying and filling mixins (drain and spout) and {@code CreateTankKeepMixin} (cold tanks).
 */
public final class FoodFluids {
    private FoodFluids() {}

    private static DataComponentType<FluidBatch> type() { return ExileFood.FLUID_BATCH.get(); }

    /** The batch a fluid carries, or null when it has none (or before the component is registered). */
    public static FluidBatch batch(FluidStack fluid) {
        return ExileFood.FLUID_BATCH.isBound() ? fluid.get(type()) : null;
    }

    /** The batch a food item pours out: its stamp, or today for an unstamped one; null when the food never spoils. */
    public static FluidBatch batchOf(Level level, ItemStack food) {
        if (food.isEmpty() || FoodStacks.shelf(FoodStacks.food(food)).neverSpoils()) return null;
        FoodStamp s = food.get(ExileFood.STAMP.get());
        return s != null ? FluidBatch.of(s) : FluidBatch.made(FoodStacks.today(level));
    }

    /** A copy of {@code fluid} carrying {@code batch}; the fluid itself when there is no batch to carry. */
    public static FluidStack withBatch(FluidStack fluid, FluidBatch batch) {
        if (batch == null || fluid.isEmpty()) return fluid;
        FluidStack out = fluid.copy();
        out.set(type(), batch);
        return out;
    }

    /** Stamps a vessel just filled from a fluid of {@code batch}, when the vessel is a food that spoils. */
    public static ItemStack stampFilled(FluidBatch batch, ItemStack filled) {
        if (batch == null || filled.isEmpty()) return filled;
        Spoilage.Shelf shelf = FoodStacks.shelf(FoodStacks.food(filled));
        if (!shelf.neverSpoils()) filled.set(ExileFood.STAMP.get(), batch.stamp(shelf));
        return filled;
    }

    /** True when either stack carries a batch, so sameness must look past it. */
    public static boolean carriesBatch(FluidStack a, FluidStack b) {
        return ExileFood.FLUID_BATCH.isBound() && (a.has(type()) || b.has(type()));
    }

    /** One fluid with the same components but for the batch: two days of one soup are one fluid. */
    public static boolean sameButBatch(FluidStack a, FluidStack b) {
        if (!a.is(b.getFluid())) return false;
        if (a.isEmpty() && b.isEmpty()) return true;
        return a.getComponentsPatch().forget(t -> t == type()).equals(b.getComponentsPatch().forget(t -> t == type()));
    }

    /**
     * {@code filled} mB of {@code incoming} poured onto {@code tank}: the tank's batch becomes the volume-weighted
     * mix. A side with no batch (a soup a machine just made) counts as made today.
     */
    public static void mixInto(FluidStack tank, FluidStack incoming, int filled) {
        FluidBatch a = batch(tank);
        FluidBatch b = batch(incoming);
        if (a == null && b == null || filled <= 0) return;
        FluidBatch fresh = today();
        if (a == null) a = fresh;
        if (b == null) b = fresh;
        FluidBatch mixed = a == null ? b : b == null ? a : FluidBatch.mix(a, tank.getAmount(), b, filled);
        tank.set(type(), mixed);
    }

    /**
     * Cold tanks spoil slower (#1051, Ian 30 Nov): a tank holding a food fluid settles its batch once a day for the
     * room it stands in, read from Core's room climate at a day's average sun as crocks read it
     * ({@link RoomClimates#at}). A tank is an open container, so only the room slows it: a cellar halves the ageing,
     * an icebox quarters it, a hot room speeds it up. Called from the tank's own tick ({@code CreateTankKeepMixin}).
     */
    public static void keep(BlockEntity tank, FluidStack fluid) {
        Level level = tank.getLevel();
        FluidBatch b = level == null || level.isClientSide() || fluid.isEmpty() ? null : batch(fluid);
        if (b == null) return;
        long today = FoodStacks.today(level);
        if (b.kept() == today) return;
        double rate = b.kept() == FluidBatch.NOT_KEPT || b.kept() > today ? Spoilage.Storage.WARM.rate()
                : RoomClimates.at(level, tank.getBlockPos(), RoomClimate.AVERAGE_SUN).storage().rate();
        fluid.set(type(), b.keptTo(today, rate));
        tank.setChanged();
    }

    private static FluidBatch today() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : FluidBatch.made(FoodStacks.today(server.overworld()));
    }
}
