package com.cybersicilian.exile_core.lumber;

import static com.cybersicilian.exile_core.lumber.LumberRegistry.BLOCKS;
import static com.cybersicilian.exile_core.lumber.LumberRegistry.ITEMS;

import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.poi.ExtendPoiTypesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/** First shelter uses the same door physics, room scan and two-block placement as later joinery. */
public final class Shelter {
    private Shelter() {}

    public static final DeferredBlock<DoorBlock> DOOR = BLOCKS.register("wattle_door",
            () -> new DoorBlock(BlockSetType.OAK, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR).strength(1.0F)) { });

    static void init(IEventBus bus) {
        // Commons finds bedrooms through HOME, which normally only covers vanilla bed heads.
        bus.addListener(EventPriority.LOWEST, (ExtendPoiTypesEvent event) ->
                BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("meadow:straw_bed")).ifPresent(bed -> {
                    var heads = bed.getStateDefinition().getPossibleStates().stream()
                            .filter(s -> s.hasProperty(BedBlock.PART) && s.getValue(BedBlock.PART) == BedPart.HEAD)
                            .filter(s -> !PoiTypes.hasPoi(s)).collect(Collectors.toSet());
                    if (!heads.isEmpty()) event.addStatesToPoi(PoiTypes.HOME, heads);
                }));
        var door = ITEMS.register("wattle_door", () -> new DoubleHighBlockItem(DOOR.get(), new Item.Properties()));
        var parts = List.of("wooden_peg", "wooden_frame", "woven_panel", "rope_hinge", "straw_stuffing", "straw_mattress")
                .stream().map(ITEMS::registerSimpleItem).toList();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) parts.forEach(part -> e.accept(part.get()));
            if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) e.accept(door.get());
        });
    }
}
