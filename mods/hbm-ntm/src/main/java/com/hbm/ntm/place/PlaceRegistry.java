package com.hbm.ntm.place;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slice 7 (#2529): what the found places hold. The crashed bomb and trinitite are built; the missile silo and the
 * atomic test range themselves are structure templates from the structures-from-models pipeline, still to come.
 */
public final class PlaceRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HbmNtm.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    public static final DeferredBlock<CrashedBomb> CRASHED_BOMB = BLOCKS.registerBlock("crashed_bomb", CrashedBomb::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6f, 6f).sound(SoundType.METAL).noOcclusion().noLootTable());
    public static final DeferredBlock<Trinitite> TRINITITE = BLOCKS.registerBlock("trinitite", Trinitite::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(1.5f, 6f).sound(SoundType.GLASS)
                    .requiresCorrectToolForDrops());

    static {
        TAB_ITEMS.add(ITEMS.registerSimpleBlockItem("crashed_bomb", CRASHED_BOMB));
        TAB_ITEMS.add(ITEMS.registerSimpleBlockItem("trinitite", TRINITITE));
    }

    private PlaceRegistry() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(PlaceRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        ResourceKey<CreativeModeTab> nuclear = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HbmNtm.id("nuclear"));
        if (e.getTabKey().equals(nuclear)) TAB_ITEMS.forEach(i -> e.accept(i.get()));
    }
}
