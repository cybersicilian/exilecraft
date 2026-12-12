package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What lines the Dissonance's chasms (Ian, 2026-12-12): the sour land does not stop at its rifts. Deep chasms open
 * under it and run on as artery tunnels that join the biters' world, and the stone colours as it goes down. Lilac at
 * the surface ({@link SourGround}'s sour stone, {@link SourWilds#SOUR_SHARDGLASS}, the shardglass clusters), blood
 * ruby in the chasms and arteries ({@link #SOUR_VEIN}, lit by {@link #VEIN_BULB}), and the biters' own palette where
 * the arteries end ({@link #HIVE_CRUST}: umber chitin, dried resin and bone over packed mud, the hive mounds'
 * materials in exile-wilderness's Burrows).
 *
 * <p>Verbs, not numbers: <b>follow</b> the colour down (lilac means the surface, ruby means an artery, umber means a
 * hive is close), and <b>carry a light home</b>: a vein bulb breaks by hand and drops itself, so a player who went
 * down without torches harvests the arteries' own light, and sets it in their walls.
 *
 * <p>Palette (tools/textures/dissonance.py): blood ruby #6b0f1a to #a3192e shot with near-black veins; the bulbs'
 * ruby-to-rose flesh round a bright core; umber chitin and ochre resin. On registers of its own, as
 * {@link SourWilds} is, so the Frontier's main registry does not grow. The chasm structure places these blocks.
 */
public final class SourVeins {
    private SourVeins() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** Blood-ruby stone shot with dark veins: the chasm and artery lining. Hard as deepslate; gives no light. */
    public static final DeferredBlock<Block> SOUR_VEIN = BLOCKS.registerSimpleBlock("sour_vein",
            BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(3.0F, 6.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops());
    /**
     * A glowing swelling of the vein: the arteries' light. Soft, breaks by hand and drops itself, so it is the light
     * a player carries home from below.
     */
    public static final DeferredBlock<Block> VEIN_BULB = BLOCKS.registerSimpleBlock("vein_bulb",
            BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_STEM).strength(0.6F).sound(SoundType.FROGLIGHT)
                    .lightLevel(s -> 10));
    /** The biters' palette where the arteries end: umber chitin crust over packed mud. Shovel or pickaxe. */
    public static final DeferredBlock<Block> HIVE_CRUST = BLOCKS.registerSimpleBlock("hive_crust",
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(1.5F, 3.0F)
                    .sound(SoundType.PACKED_MUD));

    public static final DeferredItem<BlockItem> SOUR_VEIN_ITEM = ITEMS.registerSimpleBlockItem(SOUR_VEIN);
    public static final DeferredItem<BlockItem> VEIN_BULB_ITEM = ITEMS.registerSimpleBlockItem(VEIN_BULB);
    public static final DeferredItem<BlockItem> HIVE_CRUST_ITEM = ITEMS.registerSimpleBlockItem(HIVE_CRUST);

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(SourVeins::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(SOUR_VEIN_ITEM.get());
        event.accept(VEIN_BULB_ITEM.get());
        event.accept(HIVE_CRUST_ITEM.get());
    }
}
