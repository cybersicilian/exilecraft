package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Reaches' items (#2284; docs/progression/acts/act-10-reaches.md § Prismium and the Starlit Lens): Prismium, the
 * Long Noon's exotic (its ore, raw and alloyed), and the Starlit Lens, Act 10's signature (synthesis). Registered on
 * {@link RegisterEvent} so {@code ExileFrontier} needs no line for them.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ReachRegistry {
    public static final DeferredHolder<Block, Block> PRISMIUM_ORE = DeferredHolder.create(Registries.BLOCK, id("prismium_ore"));
    public static final DeferredHolder<Item, Item> RAW_PRISMIUM = DeferredHolder.create(Registries.ITEM, id("raw_prismium"));
    public static final DeferredHolder<Item, Item> PRISMIUM_INGOT = DeferredHolder.create(Registries.ITEM, id("prismium_ingot"));
    public static final DeferredHolder<Item, Item> STARLIT_LENS = DeferredHolder.create(Registries.ITEM, id("starlit_lens"));

    private ReachRegistry() {}

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, path); }

    @SubscribeEvent
    public static void register(RegisterEvent e) {
        e.register(Registries.BLOCK, h -> h.register(id("prismium_ore"), new Block(BlockBehaviour.Properties.of()
                .mapColor(MapColor.QUARTZ).strength(5.0F, 9.0F).requiresCorrectToolForDrops()
                .sound(SoundType.AMETHYST).lightLevel(s -> 3))));
        e.register(Registries.ITEM, h -> {
            h.register(id("prismium_ore"), new BlockItem(PRISMIUM_ORE.get(), new Item.Properties()));
            h.register(id("raw_prismium"), new Item(new Item.Properties()));
            h.register(id("prismium_ingot"), new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
            h.register(id("starlit_lens"), new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        });
    }
}
