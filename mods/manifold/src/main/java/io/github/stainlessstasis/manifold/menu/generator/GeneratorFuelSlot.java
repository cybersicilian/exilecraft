package io.github.stainlessstasis.manifold.menu.generator;

import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.generator.Generator;
import io.github.stainlessstasis.manifold.recipe.ManifoldGeneratorFuels;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class GeneratorFuelSlot extends Slot {
    private final Generator generator;

    public GeneratorFuelSlot(Generator generator, int x, int y) {
        super(new SimpleContainer(1), 0, x, y);
        this.generator = generator;
    }

    @Override
    public @NotNull ItemStack safeInsert(@NotNull ItemStack stack, int amount) {
        if (!mayPlace(stack)) return stack;
        ResourceLocation stackItemId = ItemUtils.idOf(stack.getItem());

        int toInsert = Math.min(amount, stack.getCount());
        int room = generator.getRoomFor(stackItemId);
        int actualInsert = Math.min(toInsert, room);
        if (actualInsert <= 0) return stack;

        generator.accept(new Payload(stackItemId, actualInsert));

        ItemStack remainder = stack.copy();
        remainder.shrink(actualInsert);
        return remainder;
    }

    @Override
    public @NotNull ItemStack getItem() {
        ResourceLocation itemId = generator.getHeldItemId();
        int count = generator.getHeldCount();
        if (itemId == null || count <= 0) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.get(itemId), count);
    }

    @Override
    public boolean mayPlace(@NotNull ItemStack stack) {
        // The saved buffer holds only a registry ID and count. Match the automation port.
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty()
                && ManifoldGeneratorFuels.isValidFuel(generator.getGeneratorType(), ItemUtils.idOf(stack.getItem()));
    }

    @Override
    public @NotNull ItemStack remove(int amount) {
        ResourceLocation itemId = generator.getHeldItemId();
        int taken = generator.tryExtractHeld(amount);
        if (taken <= 0 || itemId == null) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.get(itemId), taken);
    }

    @Override
    public void set(@NotNull ItemStack stack) {
        ResourceLocation itemId = stack.isEmpty() ? null : ItemUtils.idOf(stack.getItem());
        generator.setHeldClientSide(itemId, stack.getCount());
    }

    @Override
    public void setChanged() {}

    @Override
    public int getMaxStackSize() {
        return generator.getCapacity();
    }

    @Override
    public boolean hasItem() {
        return generator.getHeldCount() > 0;
    }
}