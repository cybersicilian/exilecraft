package com.cybersicilian.exile_core.lumber;

import static com.cybersicilian.exile_core.lumber.LumberRegistry.BLOCKS;
import static com.cybersicilian.exile_core.lumber.LumberRegistry.ITEMS;

import java.util.List;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/** First shelter uses the same door physics, room scan and two-block placement as later joinery. */
public final class Shelter {
    private Shelter() {}

    public static final DeferredBlock<DoorBlock> DOOR = BLOCKS.register("wattle_door",
            () -> new DoorBlock(BlockSetType.OAK, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR).strength(1.0F)) { });

    static void init(IEventBus bus) {
        var door = ITEMS.register("wattle_door", () -> new DoubleHighBlockItem(DOOR.get(), new Item.Properties()));
        var parts = List.of("wooden_peg", "wooden_frame", "woven_panel", "rope_hinge", "straw_stuffing", "straw_mattress")
                .stream().map(ITEMS::registerSimpleItem).toList();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) parts.forEach(part -> e.accept(part.get()));
            if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) e.accept(door.get());
        });
    }
}
