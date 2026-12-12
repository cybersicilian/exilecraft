package io.github.stainlessstasis.manifold.factory_component;

import io.github.stainlessstasis.manifold.factory_component.generator.Generator;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Exilecraft fork (#2369, one belt): a factory building's port as an item handler, so Create's funnels, chutes, belt
 * ends and arms (and anything else that speaks NeoForge's item capability) take from and give to it. There is no second
 * item network: the port is the building's own buffer. A producer's port gives its output out, a generator's takes fuel
 * in, and a machine's faces take its inputs and give its outputs as its panel assigns them. Plain NBT-free items only, as the buffers hold an item id and a count.
 */
public final class PortItemHandlers {
    private PortItemHandlers() {}

    private static ItemStack stack(@Nullable ResourceLocation id, int count) {
        return id == null || count <= 0 ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id), count);
    }

    /** A producer's output buffer (a miner's ore): one slot that only gives out. */
    public static IItemHandler producer(Supplier<Producer> of) {
        return new IItemHandler() {
            @Override public int getSlots() { return 1; }

            @Override
            public @NotNull ItemStack getStackInSlot(int slot) {
                Producer p = of.get();
                return p == null ? ItemStack.EMPTY : stack(p.getItemId(), p.getBufferedCount());
            }

            @Override
            public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) { return stack; }

            @Override
            public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                Producer p = of.get();
                if (p == null || amount <= 0) return ItemStack.EMPTY;
                int n = simulate ? Math.min(amount, p.getBufferedCount()) : p.tryExtractBuffered(amount);
                return stack(p.getItemId(), n);
            }

            @Override
            public int getSlotLimit(int slot) {
                Producer p = of.get();
                return p == null ? 64 : p.getBufferCapacity();
            }

            @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return false; }
        };
    }

    /**
     * A machine's face (a constructor's): a face set as an input takes that input's item into its buffer, a face set as
     * an output gives that output's buffer out, and any other face has no handler. Faces are read at each call, so a
     * face reassigned in the machine's panel is right at once.
     */
    public static @Nullable IItemHandler machine(Supplier<Machine> of, @Nullable Direction side) {
        if (side == null) return null;
        return new IItemHandler() {
            private @Nullable Integer in(Machine m) { return m.getInputFaceAssignments().get(side); }

            @Override public int getSlots() { return 1; }

            @Override
            public @NotNull ItemStack getStackInSlot(int slot) {
                Machine m = of.get();
                if (m == null) return ItemStack.EMPTY;
                Integer out = m.outputSlotForFace(side), in = in(m);
                if (out != null) return stack(m.getRecipe().outputs().get(out).itemId(), m.getOutputAmount(out));
                if (in != null) return stack(m.getRecipe().inputs().get(in).itemId(), m.getInputAmount(in));
                return ItemStack.EMPTY;
            }

            @Override
            public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
                Machine m = of.get();
                Integer in = m == null ? null : in(m);
                if (in == null || stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (!id.equals(m.getRecipe().inputs().get(in).itemId())) return stack;
                int n;
                if (simulate) {
                    n = Math.min(stack.getCount(), Math.max(0, m.getInputCapacity(in) - m.getInputAmount(in)));
                } else {
                    Port port = m.inputPort(in);
                    Payload one = new Payload(id, 1);
                    for (n = 0; n < stack.getCount() && port.canAccept(one); n++) port.accept(one);
                }
                return stack.copyWithCount(stack.getCount() - n);
            }

            @Override
            public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                Machine m = of.get();
                Integer out = m == null ? null : m.outputSlotForFace(side);
                if (out == null || amount <= 0) return ItemStack.EMPTY;
                int n = simulate ? Math.min(amount, m.getOutputAmount(out)) : m.tryExtractOutput(out, amount);
                return stack(m.getRecipe().outputs().get(out).itemId(), n);
            }

            @Override public int getSlotLimit(int slot) { return 64; }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                Machine m = of.get();
                Integer in = m == null ? null : in(m);
                return in != null && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(m.getRecipe().inputs().get(in).itemId());
            }
        };
    }

    /** A generator's fuel store (a biomass burner's biomass): one slot that only takes in what it burns. */
    public static IItemHandler generator(Supplier<Generator> of) {
        return new IItemHandler() {
            @Override public int getSlots() { return 1; }

            @Override
            public @NotNull ItemStack getStackInSlot(int slot) {
                Generator g = of.get();
                return g == null ? ItemStack.EMPTY : stack(g.getHeldItemId(), g.getHeldCount());
            }

            @Override
            public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
                Generator g = of.get();
                if (g == null || stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                int n = Math.min(stack.getCount(), g.getRoomFor(id));
                if (n <= 0 || !g.canAccept(new Payload(id, n))) return stack;
                if (!simulate) g.accept(new Payload(id, n));
                return stack.copyWithCount(stack.getCount() - n);
            }

            @Override
            public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

            @Override
            public int getSlotLimit(int slot) {
                Generator g = of.get();
                return g == null ? 64 : g.getCapacity();
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                Generator g = of.get();
                return g != null && stack.getComponentsPatch().isEmpty()
                        && g.canAccept(new Payload(BuiltInRegistries.ITEM.getKey(stack.getItem()), 1));
            }
        };
    }
}
