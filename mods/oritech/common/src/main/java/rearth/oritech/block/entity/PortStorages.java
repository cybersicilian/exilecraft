package rearth.oritech.block.entity;

import dev.architectury.fluid.FluidStack;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import rearth.oritech.api.fluid.FluidApi;
import rearth.oritech.api.fluid.containers.DelegatingFluidStorage;
import rearth.oritech.api.item.ItemApi;
import rearth.oritech.api.item.containers.DelegatingInventoryStorage;

/**
 * Pack change (#449): a port core's storages go one way. An item-in port only inserts, and only what the machine
 * can use ({@code accepts}); an item-out port only extracts, and the machine's own storage already gives out only
 * its output slots. Fluid ports likewise, without the recipe check.
 */
final class PortStorages {
    private PortStorages() {}

    static ItemApi.InventoryStorage items(Supplier<ItemApi.InventoryStorage> backing, BooleanSupplier valid,
                                         boolean in, Predicate<ItemStack> accepts) {
        return new DelegatingInventoryStorage(backing, valid) {
            @Override public boolean supportsInsertion() { return in && super.supportsInsertion(); }

            @Override public int insert(ItemStack s, boolean simulate) {
                return in && accepts.test(s) ? super.insert(s, simulate) : 0;
            }

            @Override public int insertToSlot(ItemStack s, int slot, boolean simulate) {
                return in && accepts.test(s) ? super.insertToSlot(s, slot, simulate) : 0;
            }

            @Override public boolean supportsExtraction() { return !in && super.supportsExtraction(); }

            @Override public int extract(ItemStack s, boolean simulate) { return in ? 0 : super.extract(s, simulate); }

            @Override public int extractFromSlot(ItemStack s, int slot, boolean simulate) {
                return in ? 0 : super.extractFromSlot(s, slot, simulate);
            }
        };
    }

    static FluidApi.FluidStorage fluids(Supplier<FluidApi.FluidStorage> backing, BooleanSupplier valid, boolean in) {
        return new DelegatingFluidStorage(backing, valid) {
            @Override public boolean supportsInsertion() { return in && super.supportsInsertion(); }

            @Override public long insert(FluidStack s, boolean simulate) { return in ? super.insert(s, simulate) : 0; }

            @Override public boolean supportsExtraction() { return !in && super.supportsExtraction(); }

            @Override public long extract(FluidStack s, boolean simulate) { return in ? 0 : super.extract(s, simulate); }
        };
    }
}
