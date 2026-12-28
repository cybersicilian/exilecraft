package com.cybersicilian.exile_core.pollution;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * A block entity whose smoke follows the fuel it burns (#2640): a kiln fired on coal smokes like coal, and one fired on
 * wood smokes like its block's own row. {@link AirMixes#smoke} blends the {@code inputs} rows of what it burns, each by
 * the heat it gives ({@code FuelTable.energy} times the count). A fuel with no row counts as the block's own mix.
 * Anything that burns more than one fuel can implement it; the pollution scan reads it with no further hook.
 */
public interface Burner {
    /** What is burning now, one stack per kind with its count; empty when cold or unknown (the block's mix stands). */
    List<ItemStack> burning();

    /** Displace the release point only. Fuel, heat, amount and mix still come from this burner. */
    default net.minecraft.core.BlockPos exhaust(net.minecraft.core.BlockPos source) { return source; }
}
