package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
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
 * The Arc Tyrant's placed things (docs/bosses/18-arc-tyrant.md): Fulgurium wire, laid between two breaker stands
 * before the call (§ Wiring; #3453), and its call, the Master Switch and the Fulgurium fuse plate that closes it
 * (§ Summon and arena; #3459). The Tyrant itself is in {@link FrontierRegistries}. {@code ExileFrontier} calls
 * {@link #register}.
 */
public final class TyrantRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    public static final DeferredBlock<FulguriumWireBlock> FULGURIUM_WIRE = BLOCKS.registerBlock("fulgurium_wire",
            FulguriumWireBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission()
                    .instabreak().sound(SoundType.COPPER).pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> FULGURIUM_WIRE_ITEM = ITEMS.registerSimpleBlockItem(FULGURIUM_WIRE);

    /** The Master Switch: the Ring Main's own gear, it never breaks or burns. Closed with a fuse plate, it calls the Tyrant. */
    public static final DeferredBlock<MasterSwitchBlock> MASTER_SWITCH = BLOCKS.registerBlock("master_switch",
            MasterSwitchBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE)
                    .strength(-1.0F, 3600000.0F).sound(SoundType.COPPER).noLootTable());
    public static final DeferredItem<BlockItem> MASTER_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(MASTER_SWITCH);

    /** Two Fulgurium ingots on two of copper: held in the Master Switch, it closes it. One is spent a call. */
    public static final DeferredItem<FusePlateItem> FUSE_PLATE = ITEMS.registerItem("fulgurium_fuse_plate",
            FusePlateItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    private TyrantRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        modBus.addListener(TyrantRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(FULGURIUM_WIRE_ITEM.get());
        event.accept(FUSE_PLATE.get());
        event.accept(MASTER_SWITCH_ITEM.get());
    }
}
