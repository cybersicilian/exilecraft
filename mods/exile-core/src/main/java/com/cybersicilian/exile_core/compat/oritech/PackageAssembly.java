package com.cybersicilian.exile_core.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.compat.create.AssemblyOrders;
import com.simibubi.create.content.logistics.box.PackageItem;
import java.lang.reflect.Constructor;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One sealed package occupies one assembler input. Keep the native redstone, power, upgrades and output checks. */
public final class PackageAssembly {
    private static final ResourceLocation TYPE = ResourceLocation.parse("oritech:assembler");
    // Same base cycle as the assembler's flux gate.
    private static final int TICKS = 144;
    private static Constructor<?> factory;
    private static boolean unavailable;
    private final ItemStack box;
    private final AssemblyOrders.Batch batch;
    private final RecipeHolder<?> processing;

    private PackageAssembly(ItemStack box, AssemblyOrders.Batch batch, RecipeHolder<?> processing) {
        this.box = box.copy();
        this.batch = batch;
        this.processing = processing;
    }

    /** Core has no Oritech dependency. Both 1.2.14 and the 1.2.15 fork expose this dry recipe constructor. */
    private static Constructor<?> constructor() throws ReflectiveOperationException {
        String root = "rearth.oritech.";
        return Class.forName(root + "init.recipes.OritechRecipe").getConstructor(int.class, List.class, List.class,
                Class.forName(root + "init.recipes.OritechRecipeType"), Class.forName(root + "util.FluidIngredient"), List.class);
    }

    @Nullable
    public static PackageAssembly resolve(ServerLevel level, ItemStack box, @Nullable PackageAssembly previous) {
        if (previous != null && ItemStack.matches(previous.box, box)
                && level.getRecipeManager().byKey(previous.batch.hand().id()).orElse(null) == previous.batch.hand())
            return previous;
        if (unavailable) return null;
        var batch = AssemblyOrders.unpack(level, box);
        if (batch == null) return null;
        try {
            // Native craftItem consumes this package. Match its components too, including when Oritech caches the recipe.
            Ingredient sealed = net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(true, box);
            if (factory == null) factory = constructor();
            var recipe = (Recipe<?>) factory.newInstance(TICKS, List.of(sealed), List.of(batch.output()),
                    BuiltInRegistries.RECIPE_TYPE.get(TYPE), null, List.of());
            return new PackageAssembly(box, batch, new RecipeHolder<>(batch.hand().id(), recipe));
        } catch (ReflectiveOperationException e) {
            unavailable = true;
            com.mojang.logging.LogUtils.getLogger().error("Unsupported Oritech package input. Leaving orders intact.", e);
            return null;
        }
    }

    public static boolean isBox(ItemStack stack) { return PackageItem.isPackage(stack); }

    @Nullable
    public RecipeHolder<?> ready(BlockEntity machine, ItemStack output) {
        if (!output.isEmpty() && !ItemStack.isSameItemSameComponents(output, batch.output())) return null;
        return MachineRuns.mayRun(machine, batch.hand()) ? processing : null;
    }

    public void completed(BlockEntity machine) {
        var pos = machine.getBlockPos();
        if (!(machine.getLevel() instanceof ServerLevel level)) return;
        for (var rest : batch.returns()) {
            if (!rest.isEmpty()) Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, rest.copy());
        }
        com.cybersicilian.exile_core.compat.MachineBuilding.firstRun(level, pos, batch.hand().id());
    }
}
