package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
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
 * The Weighing Hall's own registers (docs/bosses/27-anu.md § Summon and arena, #3099): the altar that holds the great
 * scales, the Assessors that line the walls, and the Canopic Heart in its three states. Kept here, as the Harrier's
 * are, so the Frontier's main registry does not grow (Anu himself and his egg are in {@link FrontierRegistries});
 * {@code ExileFrontier} calls {@link #register}.
 */
public final class AnuRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The hall's own blocks: neither breaks, burns nor drops. */
    public static final DeferredBlock<WeighingAltarBlock> WEIGHING_ALTAR = BLOCKS.registerBlock("weighing_altar",
            WeighingAltarBlock::new, hall().noOcclusion().lightLevel(WeighingAltarBlock::light));
    public static final DeferredBlock<AssessorBlock> ASSESSOR = BLOCKS.registerBlock("assessor",
            AssessorBlock::new, hall().noOcclusion().lightLevel(AssessorBlock::light));
    public static final DeferredItem<BlockItem> WEIGHING_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(WEIGHING_ALTAR);
    public static final DeferredItem<BlockItem> ASSESSOR_ITEM = ITEMS.registerSimpleBlockItem(ASSESSOR);

    private static BlockBehaviour.Properties hall() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F)
                .sound(SoundType.GILDED_BLACKSTONE).noLootTable();
    }

    /** A mummified scrap of his heart, out of the sarcophagus in the hall's outer tomb: the culture vat's feed. */
    public static final DeferredItem<Item> HEART_FRAGMENT = ITEMS.registerItem("canopic_heart_fragment", LoreItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** The heart grown whole again from the fragment: set in the altar's left pan, it calls him. Spent on his death only. */
    public static final DeferredItem<Item> CANOPIC_HEART = ITEMS.registerItem("canopic_heart", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** The heart at rest, dropped on his death: his bestiary page's proof and the Recurrence's. */
    public static final DeferredItem<Item> STILLED_HEART = ITEMS.registerItem("stilled_canopic_heart", LoreItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC));

    private AnuRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        modBus.addListener(AnuRegistry::tab);
        AnuGuard.listen();
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(HEART_FRAGMENT.get());
        event.accept(CANOPIC_HEART.get());
        event.accept(STILLED_HEART.get());
        event.accept(WEIGHING_ALTAR_ITEM.get());
        event.accept(ASSESSOR_ITEM.get());
    }
}
