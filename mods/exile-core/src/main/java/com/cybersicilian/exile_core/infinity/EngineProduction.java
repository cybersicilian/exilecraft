package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.FormedTableFace;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/** One feed and one delivery port per workshop. No alternate recipe can skip the working machine.
 * Infinite Coupling's product is made aboard a train instead of at a stationary feed. */
final class EngineProduction {
    private static final String STOCK = "engineStock";
    private static final int COST = 16_000;
    private static final int SLOTS = 4;
    private record Order(String feed, int amount, EnginePart product) {}

    private static final Map<String, Order> ORDERS = Map.of(
            "winterheart", new Order("minecraft:blue_ice", 2, EnginePart.CRYOGENIC_COOLANT),
            "atmospheric_engine", new Order("minecraft:glass_bottle", 1, EnginePart.CONDENSED_ATMOSPHERE),
            "eternal_hearth", new Order("exile_tinkers:starsteel_ingot", 1, EnginePart.STARFIRE_TEMPERED_ALLOY),
            "deep_silence", new Order("avaritia:crystal_matrix", 1, EnginePart.RESONANCE_INSULATOR),
            "world_seam", new Order("minecraft:ender_pearl", 2, EnginePart.FOLDED_SPACE),
            "iteration_engine", new Order("minecraft:paper", 4, EnginePart.RECORDED_MATTER_PATTERN));

    private EngineProduction() {}

    private static FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, SLOTS, m.level().registryAccess());
    }

    private static void save(FormedMachine m, FormedStock store) {
        store.write(m.data(), STOCK, m.level().registryAccess());
        m.changed();
    }

    private static boolean accepts(Order order, ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty()
                && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(order.feed()));
    }

    static IItemHandler face(FormedMachine m, String part) {
        var order = ORDERS.get(m.definition().getPath());
        if (order == null) return null;
        return switch (part) {
            case "feed" -> new Feed(m, order);
            case "delivery" -> new FormedTableFace(() -> stock(m), store -> save(m, store), SLOTS);
            default -> null;
        };
    }

    private record Feed(FormedMachine machine, Order order) implements IItemHandler {
        @Override public int getSlots() { return 1; }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public ItemStack getStackInSlot(int slot) {
            var s = stock(machine);
            return slot == 0 ? s.kind().copyWithCount(s.count()) : ItemStack.EMPTY;
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && accepts(order, stack);
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            var s = stock(machine);
            var rest = stack.copy();
            if (s.load(rest, Math.min(64, stack.getMaxStackSize())) > 0 && !simulate) save(machine, s);
            return rest;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    }

    static void run(FormedMachine m) {
        Order order = ORDERS.get(m.definition().getPath());
        if (order == null || !m.data().contains(STOCK) || !InfinityField.poweredAt(m)) return;
        if (m.definition().equals(InfinityField.id("world_seam")) && !WorldSeam.connected(m)) return;
        if (m.definition().equals(InfinityField.id("iteration_engine")) && !m.data().contains("Structure")) return;
        var s = stock(m);
        if (!accepts(order, s.kind()) || s.count() < order.amount()) return;
        var product = order.product().stack();
        if (product.isEmpty() || !s.fits(List.of(product)) || !Charge.spend(m, SupplyNetwork.POWER, COST)) return;
        s.use(order.amount());
        s.lay(product);
        save(m, s);
    }

    static void release(FormedMachine m) {
        if (!m.data().contains(STOCK)) return;
        var store = stock(m);
        var stacks = store.clearBed();
        stacks.addAll(store.lift(-1));
        m.data().remove(STOCK);
        for (var stack : stacks) Block.popResource(m.level(), m.controllerPos().above(), stack);
    }
}
