package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Arc Tyrant's one placed thing (docs/bosses/18-arc-tyrant.md § Wiring; #3453): Fulgurium wire, laid between two
 * breaker stands before the call. The Tyrant itself is in {@link FrontierRegistries}. {@code ExileFrontier} calls
 * {@link #register}.
 */
public final class TyrantRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    public static final DeferredBlock<FulguriumWireBlock> FULGURIUM_WIRE = BLOCKS.registerBlock("fulgurium_wire",
            FulguriumWireBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission()
                    .instabreak().sound(SoundType.COPPER).pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> FULGURIUM_WIRE_ITEM = ITEMS.registerSimpleBlockItem(FULGURIUM_WIRE);

    private TyrantRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        modBus.addListener(TyrantRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == FrontierRegistries.TAB.get()) event.accept(FULGURIUM_WIRE_ITEM.get());
    }
}
