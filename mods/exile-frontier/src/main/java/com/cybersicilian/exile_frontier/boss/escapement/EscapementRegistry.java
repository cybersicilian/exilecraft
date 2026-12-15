package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Escapement's summon (docs/bosses/16-escapement.md § Summon; #3453): the Winding Key and the keyhole at the Great
 * Dial's arbor it is wound in. The clock itself and its tooth are in {@link FrontierRegistries}. {@code ExileFrontier}
 * calls {@link #register}.
 */
public final class EscapementRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The dial's keyhole: clockwork plate's rules, it never breaks or burns. Wound through, it opens for the clock. */
    public static final DeferredBlock<DialKeyholeBlock> DIAL_KEYHOLE = BLOCKS.registerBlock("dial_keyhole",
            DialKeyholeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD)
                    .strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noLootTable());
    public static final DeferredItem<BlockItem> DIAL_KEYHOLE_ITEM = ITEMS.registerSimpleBlockItem(DIAL_KEYHOLE);

    /** Four spring steel and two precision mechanisms at a mechanical crafter: wound in the keyhole, it calls the clock. */
    public static final DeferredItem<WindingKeyItem> WINDING_KEY = ITEMS.registerItem("winding_key",
            WindingKeyItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    private EscapementRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        modBus.addListener(EscapementRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(WINDING_KEY.get());
        event.accept(DIAL_KEYHOLE_ITEM.get());
    }
}
