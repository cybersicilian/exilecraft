package io.github.stainlessstasis.manifold.registry;

import io.github.stainlessstasis.manifold.factory_component.consumer.ConsumerBlockEntity;
import io.github.stainlessstasis.manifold.factory_component.consumer.LabBlock;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerBlock;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerBlockEntity;
import io.github.stainlessstasis.manifold.factory_power.grid_interface.GridInterfaceBlock;
import io.github.stainlessstasis.manifold.factory_power.grid_interface.GridInterfaceBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * The engine's edges to other mods: FE on the grid interface, items and fluid (#1272) on the container, kits into the
 * lab (#1145). Registered per block, not per
 * block entity type: {@code ManifoldBlockEntityType} validates blocks by class and lists none, so
 * {@code registerBlockEntity} would attach to nothing. Every block of the class gets it, other mods' subclasses too.
 */
public final class ManifoldCapabilities {
    private ManifoldCapabilities() {}

    public static void register(RegisterCapabilitiesEvent event) {
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof GridInterfaceBlock) {
                event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) ->
                        be instanceof GridInterfaceBlockEntity edge ? edge.getEnergy() : null, block);
            } else if (block instanceof ContainerBlock) {
                event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) ->
                        be instanceof ContainerBlockEntity container ? container.getItemHandler() : null, block);
                event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) ->
                        be instanceof ContainerBlockEntity container ? container.getFluidHandler() : null, block);
            } else if (block instanceof LabBlock) {
                event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) ->
                        be instanceof ConsumerBlockEntity lab ? lab.getLabItemHandler() : null, block);
            }
        }
    }
}
