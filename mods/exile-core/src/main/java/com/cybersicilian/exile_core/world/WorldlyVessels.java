package com.cybersicilian.exile_core.world;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

/**
 * Item handlers for other mods' vessels that are vanilla {@link WorldlyContainer}s but register no NeoForge
 * capability (Let's Do's Architectury mods), so {@link HandFed}, pipes and funnels find them (#993). Each face is the
 * mod's own sided rules ({@link SidedInvWrapper}); the null side is the whole inventory. Named by block entity id, so
 * there is no compile dependency and a missing mod is skipped.
 */
public final class WorldlyVessels {
    /** HerbalBrews' tea kettle (both looks), Vinery's fermentation barrel and Farm & Charm's stove (#2561). */
    static final List<ResourceLocation> VESSELS = List.of(
            ResourceLocation.fromNamespaceAndPath("herbalbrews", "tea_kettle"),
            ResourceLocation.fromNamespaceAndPath("vinery", "fermentation_barrel"),
            ResourceLocation.fromNamespaceAndPath("farm_and_charm", "stove_block"));

    private WorldlyVessels() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(WorldlyVessels::register);
    }

    private static void register(RegisterCapabilitiesEvent event) {
        for (ResourceLocation id : VESSELS) {
            BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(id);
            if (type != null) registerType(event, type);
        }
    }

    private static <B extends BlockEntity> void registerType(RegisterCapabilitiesEvent event, BlockEntityType<B> type) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (be, side) -> !(be instanceof WorldlyContainer c)
                ? null : side == null ? new InvWrapper(c) : new SidedInvWrapper(c, side));
    }
}
