package com.cybersicilian.exile_core.compat.oritech;

import com.cybersicilian.exile.rules.matter.SpecimenProcesses.*;
import com.cybersicilian.exile_core.matter.SpecimenMachines;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Dry slots only. A foundry is a hot rung, below the refractory threshold.
 * Never send a closed specimen to the fluid-only cooler or issue a grid pattern. */
public final class SpecimenOrders {
    private SpecimenOrders() {}
    private record Device(ResourceLocation type,Station station,Conditions env,int ticks) {}
    private static final String ROOT="rearth.oritech.block.entity.processing.";
    private static final Map<String,Device> DEVICES=Map.of(
            ROOT+"PulverizerBlockEntity",new Device(ResourceLocation.parse("oritech:pulverizer"),Station.MILL,Conditions.COLD,120),
            ROOT+"FragmentForgeBlockEntity",new Device(ResourceLocation.parse("oritech:grinder"),Station.MILL,Conditions.COLD,120),
            ROOT+"FoundryBlockEntity",new Device(ResourceLocation.parse("oritech:foundry"),Station.FOUNDRY,new Conditions(1400,false,false),160));

    public static Optional<RecipeHolder<?>> match(BlockEntity be,ItemStack stack) {
        var device=DEVICES.get(be.getClass().getName());
        if (device==null || !(be.getLevel() instanceof ServerLevel level)) return Optional.empty();
        var quote=SpecimenMachines.quote(level,stack,device.station,device.env);
        if (quote.isEmpty()) return Optional.empty();
        var id=ResourceLocation.fromNamespaceAndPath("exile_core","specimen/"+device.type.getPath());
        return Optional.ofNullable(DryRecipes.single(device.type,id,device.ticks,stack,quote.get().result()));
    }
}
