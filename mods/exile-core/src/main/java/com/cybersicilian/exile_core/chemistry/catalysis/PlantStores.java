package com.cybersicilian.exile_core.chemistry.catalysis;

import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Tank;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Way;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.FormedTableFace;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Only feed and finished goods reach item handlers. The two removable samples retain their components. */
final class PlantStores {
    static final String SAMPLE = "sample", CATALYST = "catalyst", FEED = "feed", OUT = "out",
            POWER = "power", TANK = "tank", LIQUID = "carrier", PRODUCT = "product";
    private static final int SLOTS = 4;
    private PlantStores() {}

    static String id(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    static ItemStack held(FormedMachine m, String key) {
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(key));
    }

    static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), "stock", SLOTS, m.level().registryAccess());
    }

    static void save(FormedMachine m, FormedStock stock) {
        stock.write(m.data(), "stock", m.level().registryAccess());
        m.changed();
    }

    static Charge charge(FormedMachine m) { return new Charge(m, POWER, Catalysis.POWER, 32000); }

    static int carrierLimit(FormedMachine m) {
        return MachinePanels.upgrades(m).stats().scaled(Catalysis.TANK);
    }

    static IFluidHandler carrier(FormedMachine m) { return new Carrier(m); }

    /** A cached pipe sees the installed limit on every fill. A smaller tank retains its
     * original contents and refuses further intake until production makes room. */
    private record Carrier(FormedMachine machine) implements IFluidHandler {
        private Tank inlet() {
            return new Tank(machine, LIQUID, carrierLimit(machine), f -> f == LiquidResonance.fluid(), Way.IN);
        }

        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return Tank.held(machine, LIQUID); }
        @Override public int getTankCapacity(int tank) {
            return Math.max(carrierLimit(machine), getFluidInTank(tank).getAmount());
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return inlet().isFluidValid(tank, stack); }
        @Override public int fill(FluidStack stack, FluidAction action) { return inlet().fill(stack, action); }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    }

    static Tank product(FormedMachine m) {
        return new Tank(m, PRODUCT, Catalysis.TANK, f -> false, Way.OUT);
    }

    static boolean accepts(Catalysis.Route r, ItemStack s) {
        if (r == null || s.isEmpty()) return false;
        if (!r.feed().startsWith("#")) return r.feed().equals(id(s));
        return s.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(r.feed().substring(1))));
    }

    static ItemStack feedIcon(Catalysis.Route r) {
        if (!r.feed().startsWith("#")) return item(r.feed());
        var tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(r.feed().substring(1)));
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) return new ItemStack(holder.value());
        return ItemStack.EMPTY;
    }

    static FluidStack fluid(Catalysis.Route r) {
        var f = BuiltInRegistries.FLUID.get(ResourceLocation.parse(r.fluid()));
        return f == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(f, r.amount());
    }

    static boolean room(FormedMachine m, FormedStock s, Catalysis.Route r) {
        if (r.fluid() == null) {
            ItemStack output = item(r.output(id(held(m, CATALYST)))).copyWithCount(r.amount());
            return !output.isEmpty() && s.fits(List.of(output));
        }
        var made = fluid(r);
        var have = Tank.held(m, PRODUCT);
        return !made.isEmpty() && (have.isEmpty() || FluidStack.isSameFluidSameComponents(have, made))
                && have.getAmount() + made.getAmount() <= Catalysis.TANK;
    }

    static IItemHandler face(FormedMachine m, String part) {
        return switch (part) {
            case FEED -> new Inlet(m);
            case OUT -> new FormedTableFace(() -> stock(m), s -> save(m, s), SLOTS);
            default -> null;
        };
    }

    record Inlet(FormedMachine m) implements IItemHandler {
        @Override public int getSlots() { return 1; }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public ItemStack getStackInSlot(int slot) {
            FormedStock s = stock(m);
            return slot == 0 ? s.kind().copyWithCount(s.count()) : ItemStack.EMPTY;
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && accepts(CatalyticPlant.route(m), stack);
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            FormedStock s = stock(m);
            ItemStack rest = stack.copy();
            int moved = s.load(rest, Math.min(getSlotLimit(slot), stack.getMaxStackSize()));
            if (moved > 0 && !simulate) save(m, s);
            return rest;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    }
}
