package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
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
 * What the Fortress of Solitude adds for its lord, the Dread Lich (docs/places/fortress-of-solitude.md): the throne
 * that calls him, the Pale Court's blocks, and his lieutenants' three Signets. He, his graves and his drops are his
 * own ({@code boss/dreadlich}). Kept here so the Frontier's main registry does not grow.
 */
public final class LichLordRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** What the throne takes: any lieutenant's Signet, or the Sexton's Register. */
    public static final TagKey<Item> SIGNETS = TagKey.create(Registries.ITEM, ExileFrontier.id("lich_signets"));

    private static BlockBehaviour.Properties court(MapColor colour, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(-1.0F, 3_600_000.0F).noLootTable().sound(sound)
                .pushReaction(PushReaction.BLOCK);
    }

    /** The throne in the sanctum of the Fortress of Solitude: a Signet in its arm calls him. */
    public static final DeferredBlock<LichThroneBlock> LICH_THRONE = BLOCKS.registerBlock("lich_throne", LichThroneBlock::new,
            court(MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_BRICKS).noOcclusion());
    /** The Pale Court's floor. */
    public static final DeferredBlock<Block> PALE_TILE = BLOCKS.registerSimpleBlock("pale_tile", court(MapColor.QUARTZ, SoundType.CALCITE));
    /** The court's ribs: its bridges and pillars. */
    public static final DeferredBlock<Block> COURT_RIB = BLOCKS.registerSimpleBlock("court_rib", court(MapColor.SAND, SoundType.BONE_BLOCK));
    public static final DeferredItem<BlockItem> LICH_THRONE_ITEM = ITEMS.registerSimpleBlockItem(LICH_THRONE);
    public static final DeferredItem<BlockItem> PALE_TILE_ITEM = ITEMS.registerSimpleBlockItem(PALE_TILE);
    public static final DeferredItem<BlockItem> COURT_RIB_ITEM = ITEMS.registerSimpleBlockItem(COURT_RIB);

    private static DeferredItem<Item> relic(String name) {
        return ITEMS.registerItem(name, LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    /** The lieutenants' Signets: each drops his own; any one, pressed into the throne, calls the Dread Lich. */
    public static final DeferredItem<Item> CONFESSORS_SIGNET = relic("confessors_signet");
    public static final DeferredItem<Item> CUPBEARERS_SIGNET = relic("cupbearers_signet");
    public static final DeferredItem<Item> CASTELLANS_SIGNET = relic("castellans_signet");
    private LichLordRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(LichLordRegistry::tab);
        Lieutenant.init();
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        List.of(CONFESSORS_SIGNET, CUPBEARERS_SIGNET, CASTELLANS_SIGNET).forEach(i -> event.accept(i.get()));
        List.of(LICH_THRONE_ITEM, PALE_TILE_ITEM, COURT_RIB_ITEM).forEach(i -> event.accept(i.get()));
    }
}
