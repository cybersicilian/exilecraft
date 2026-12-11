package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Angler branch's own tackle (Fishing, #1061):
 * <ul>
 *   <li>Lure ({@code exile_core:lure}, Lure Making, Fishing 30, #1151): a tied fly that sits in a rod's bait slot and
 *       needs no bait. Tide's fork wears damageable bait instead of eating it (FORK.md, change 8), so a lure lasts
 *       {@value #LURE_WEAR} fish; its bait stats are Tide data ({@code data/tide/bait/exile_core/lure.json}). It clips
 *       onto a rod only for an angler with the node ({@code exile/perk_uses/tide.json}); tied and mended at the
 *       workbench ({@code recipe/lure.json}, {@code recipe/lure_mend.json}).</li>
 *   <li>Rod holder ({@code exile_core:rod_holder}, Night Lines, Fishing 70, #1152): a baited rod set in it fishes
 *       overnight ({@link NightLines}). Anyone sets one, an Act 0 fixture (the Tackle Room's, #3314); only a setter
 *       with the node gets the catch.</li>
 * </ul>
 */
public final class Tackle {
    /** Fish a lure brings in before it is worn out (Ian, 30 Nov: "about 64 casts"). */
    public static final int LURE_WEAR = 64;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredItem<Item> LURE = ITEMS.registerSimpleItem("lure", new Item.Properties().durability(LURE_WEAR));
    public static final DeferredBlock<RodHolderBlock> ROD_HOLDER = BLOCKS.registerBlock("rod_holder", RodHolderBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5f).sound(SoundType.WOOD).noOcclusion()
                    .noCollission().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> ROD_HOLDER_ITEM = ITEMS.registerSimpleBlockItem(ROD_HOLDER);
    public static final Supplier<BlockEntityType<RodHolderBlockEntity>> ROD_HOLDER_BE = BLOCK_ENTITIES.register("rod_holder",
            () -> BlockEntityType.Builder.of(RodHolderBlockEntity::new, ROD_HOLDER.get()).build(null));

    private Tackle() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(LURE);
                e.accept(ROD_HOLDER_ITEM);
            }
        });
    }
}
