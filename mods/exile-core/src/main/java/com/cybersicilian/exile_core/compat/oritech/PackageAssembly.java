package com.cybersicilian.exile_core.compat.oritech;

import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.compat.create.AssemblyOrders;
import com.simibubi.create.content.logistics.box.PackageItem;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One sealed package occupies one assembler input. Keep the native redstone, power, upgrades and output checks. */
public final class PackageAssembly {
    private static final ResourceLocation TYPE = ResourceLocation.parse("oritech:assembler");
    // Same base cycle as the assembler's flux gate.
    private static final int TICKS = 144;
    private final ItemStack box;
    private final AssemblyOrders.Batch batch;
    private final RecipeHolder<?> processing;

    private PackageAssembly(ItemStack box, AssemblyOrders.Batch batch, RecipeHolder<?> processing) {
        this.box = box.copy();
        this.batch = batch;
        this.processing = processing;
    }

    @Nullable
    public static PackageAssembly resolve(ServerLevel level, ItemStack box, @Nullable PackageAssembly previous) {
        if (previous != null && ItemStack.matches(previous.box, box)
                && level.getRecipeManager().byKey(previous.batch.hand().id()).orElse(null) == previous.batch.hand())
            return previous;
        var batch = AssemblyOrders.unpack(level, box);
        if (batch == null) return null;
        var recipe=DryRecipes.single(TYPE,batch.hand().id(),TICKS,box,batch.output());
        return recipe==null?null:new PackageAssembly(box,batch,recipe);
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
