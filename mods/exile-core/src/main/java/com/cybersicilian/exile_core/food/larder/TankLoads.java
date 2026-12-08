package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.Beverages;
import com.cybersicilian.exile_core.food.GrownWhere;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * What a serving of a fermented drink carries while it waits in a tank (#2811): the toxin load ({@link GrownWhere})
 * and the contamination load ({@link LandContamination}) of the batch's inputs, shared over the servings the batch
 * pours, each metal rounded up ({@link Toxins.Load#dish}). Every drink poured off the tank is stamped with one
 * serving's loads, so a batch's drinks are alike and stack; a batch of other loads waits until the output is taken.
 * Drinks poured back in pool with what the tank holds ({@link Toxins.Load#pooled}). The serving size is the drink's
 * {@link Beverages} row, else {@link #DEFAULT_MB}. A serving's contamination is pooled by {@link Contamination#batchShare},
 * so neither a big batch nor clean fluid piped or poured in can round a hot input's load away (#2822). Kept by the tank's block entity (Brewin' and Chewin's keg,
 * {@code KegLoadsMixin}) and saved with it; vessel-neutral, so another tank can hold one.
 */
public final class TankLoads {
    /** A serving when the drink has no {@link Beverages} row: a mug's quarter of a bucket. */
    public static final int DEFAULT_MB = 250;
    private static final String TAG = "exile_tank_loads";

    @Nullable
    private ResourceLocation fluid;
    private int servingMb = DEFAULT_MB;
    private Toxins.Load toxins = Toxins.Load.NONE;
    private double contamination;

    /** A batch fermented into the tank, replacing what it held: its inputs' loads in all, over its servings. */
    public void brewed(FluidStack tank, Toxins.Load total, double totalContamination) {
        reset();
        if (tank.isEmpty()) return;
        fluid = BuiltInRegistries.FLUID.getKey(tank.getFluid());
        servingMb = servingMb(fluid);
        int servings = Math.max(1, tank.getAmount() / servingMb);
        toxins = Toxins.Load.dish(List.of(total), servings);
        contamination = Contamination.batchShare(totalContamination, servings);   // a hot input keeps the floor (#2822)
    }

    /** One serving's loads onto {@code drink} as it is poured from {@code tank} (a copy; the drink itself when clean). */
    public ItemStack stamp(ItemStack drink, FluidStack tank) {
        if (drink.isEmpty() || clean() || !holds(tank)) return drink;
        ItemStack s = drink.copy();
        GrownWhere.carry(s, toxins, 1);
        LandContamination.carryBatch(s, contamination * s.getCount(), s.getCount());
        return s;
    }

    /**
     * {@code count} of {@code poured} went into {@code tank}, which held {@code before} of it: they pool with its
     * servings (one poured item a serving). A tank of another drink, or an empty one, starts over from them.
     */
    public void filled(FluidStack tank, int before, ItemStack poured, int count) {
        if (tank.isEmpty() || count <= 0) return;
        Toxins.Load in = GrownWhere.load(poured);
        double inC = LandContamination.load(poured);
        if (!holds(tank)) {
            reset();
            fluid = BuiltInRegistries.FLUID.getKey(tank.getFluid());
            servingMb = servingMb(fluid);
            before = 0;
        }
        int kept = Math.max(0, before / servingMb);
        toxins = Toxins.Load.pooled(toxins, kept, new Toxins.Load(in.mercury() * count, in.arsenic() * count), count);
        contamination = Contamination.batchShare(contamination * kept + inC * count, kept + count);
    }

    /**
     * Fluid moved through the tank's capability outside a pour or a ferment (a pipe, a bucket by {@code FluidUtil},
     * #2820): the tank held {@code before} mB and now holds {@code tank}. Fluid carries no load we know, so what came in
     * pools with the servings as clean ones; what went out took its servings' share and leaves the rest as they were. A
     * tank run dry, or now holding another fluid, forgets its loads.
     */
    public void piped(FluidStack tank, int before) {
        if (fluid == null) return;
        if (!holds(tank)) {
            reset();
            return;
        }
        int added = tank.getAmount() - before;
        if (added <= 0) return;
        int kept = before > 0 ? Math.max(1, before / servingMb) : 0, in = Math.max(1, added / servingMb);
        toxins = Toxins.Load.pooled(toxins, kept, Toxins.Load.NONE, in);
        contamination = Contamination.batchShare(contamination * kept, kept + in);   // piped water never dilutes it away
    }

    /** The tank ran dry: nothing waits in it. */
    public void reset() {
        fluid = null;
        servingMb = DEFAULT_MB;
        toxins = Toxins.Load.NONE;
        contamination = 0;
    }

    public boolean clean() {
        return toxins.clean() && contamination <= 0;
    }

    /** Whether the loads are this tank's drink's (it still holds the batch they were set for). */
    private boolean holds(FluidStack tank) {
        return fluid != null && !tank.isEmpty() && fluid.equals(BuiltInRegistries.FLUID.getKey(tank.getFluid()));
    }

    public void save(CompoundTag tag) {
        if (fluid == null || clean()) return;
        CompoundTag t = new CompoundTag();
        t.putString("fluid", fluid.toString());
        t.putInt("mb", servingMb);
        t.putInt("mercury", toxins.mercury());
        t.putInt("arsenic", toxins.arsenic());
        t.putDouble("load", contamination);
        tag.put(TAG, t);
    }

    public void load(CompoundTag tag) {
        reset();
        if (!tag.contains(TAG, 10)) return;
        CompoundTag t = tag.getCompound(TAG);
        fluid = ResourceLocation.tryParse(t.getString("fluid"));
        servingMb = Math.max(1, t.getInt("mb"));
        toxins = new Toxins.Load(t.getInt("mercury"), t.getInt("arsenic"));
        contamination = Math.max(0, t.getDouble("load"));
    }

    /** The tank's contents through its fluid capability (empty without one). */
    public static FluidStack tank(Level level, BlockPos pos) {
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        return h == null || h.getTanks() == 0 ? FluidStack.EMPTY : h.getFluidInTank(0);
    }

    private static int servingMb(@Nullable ResourceLocation fluid) {
        return Beverages.INSTANCE.rows().stream().filter(r -> r.fluid().equals(fluid)).mapToInt(Beverages.Row::mb)
                .filter(mb -> mb > 0).findFirst().orElse(DEFAULT_MB);
    }
}
