package com.cybersicilian.exile_frontier.boss.wyrm;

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
 * The Crucible Wyrm's summon (docs/bosses/17-crucible-wyrm.md § Summon and arena; #3459): the Starfire lure and the
 * Casting Stone at the end of the Strand's pier it is cast from. The Wyrm itself is in {@link FrontierRegistries}.
 * {@code ExileFrontier} calls {@link #register}.
 */
public final class WyrmRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** The pier's casting stone: the hall's own basalt, it never breaks or burns. A lure cast from it calls the Wyrm. */
    public static final DeferredBlock<CastingStoneBlock> CASTING_STONE = BLOCKS.registerBlock("casting_stone",
            CastingStoneBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F).sound(SoundType.BASALT).noLootTable());
    public static final DeferredItem<BlockItem> CASTING_STONE_ITEM = ITEMS.registerSimpleBlockItem(CASTING_STONE);

    /** A bead of glass on a Pyrrhium hook: cast from the stone, it calls the Wyrm. A repeat kill drops the next one. */
    public static final DeferredItem<StarfireLureItem> STARFIRE_LURE = ITEMS.registerItem("starfire_lure",
            StarfireLureItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());

    private WyrmRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        modBus.addListener(WyrmRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(STARFIRE_LURE.get());
        event.accept(CASTING_STONE_ITEM.get());
    }
}
