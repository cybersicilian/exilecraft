package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The six invented elements of the Chemist's Chart's row 8 (#34): one canonical dust each, tagged {@code c:dusts/<name>}.
 * Isolating means first obtaining the dust (chart.json "canonical"). Where each drops is each Reach's own content.
 *
 * <p>Also Starglass (#948), the fallen crystal that carries the first of them, Resonium: the {@link #STARGLASS} block
 * fills a Starfall crater's core ({@code #exile_frontier:starfall_core}) and mines to {@link #STARGLASS_SHARD}s
 * ({@code c:gems/starglass}); a millstone or crushing wheels grind a shard to Resonium dust (create:milling).
 */
public final class FantasyElements {
    /** Symbol to name, in chart order. */
    public static final Map<String, String> ELEMENTS = new LinkedHashMap<>();
    static {
        ELEMENTS.put("Rs", "resonium");
        ELEMENTS.put("Tn", "tensium");
        ELEMENTS.put("Py", "pyrrhium");
        ELEMENTS.put("Fg", "fulgurium");
        ELEMENTS.put("Px", "prismium");
        ELEMENTS.put("Nl", "nullium");
    }

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final Map<String, DeferredItem<Item>> DUSTS = new LinkedHashMap<>();
    static {
        ELEMENTS.values().forEach(n -> DUSTS.put(n, ITEMS.registerSimpleItem(n + "_dust")));
    }

    /** Starglass as it fell: a crater core cell, glowing faintly; a pickaxe breaks it to shards, silk touch keeps it whole. */
    public static final DeferredBlock<Block> STARGLASS = BLOCKS.registerSimpleBlock("starglass",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f).requiresCorrectToolForDrops()
                    .sound(SoundType.AMETHYST).lightLevel(state -> 5));
    public static final DeferredItem<BlockItem> STARGLASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(STARGLASS);
    /** The Act 1 gem ({@code c:gems/starglass}): Tinkers' focus crystal, and milled, Resonium dust. */
    public static final DeferredItem<Item> STARGLASS_SHARD = ITEMS.registerSimpleItem("starglass_shard");

    private FantasyElements() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
