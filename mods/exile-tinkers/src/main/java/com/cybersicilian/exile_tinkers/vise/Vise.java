package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The gunsmith's vise: where an item is modified by hand instead of in a menu (docs/guns-and-brewing.md). Use an item
 * some {@link ItemFitter} handles on the vise to clamp it; use a fitting on it to lay that in place; strike with a
 * hammer to seat it (XP in the fitter's {@link ItemFitter#skill}). Sneak-use with an empty hand to take the last fitting out; use with an empty hand to
 * unclamp. The clamped item lies in the jaws ({@code vise/client/ViseRenderer}). One call, {@link #register}.
 */
public final class Vise {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileTinkers.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileTinkers.MODID);
    private static final List<ItemFitter> FITTERS = new CopyOnWriteArrayList<>();
    private static final ResourceKey<CreativeModeTab> TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ExileTinkers.id("main"));

    public static final DeferredBlock<ViseBlock> VISE = BLOCKS.registerBlock("gunsmith_vise", ViseBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(3.5F, 6.0F)
                    .sound(SoundType.ANVIL).noOcclusion());
    public static final DeferredItem<BlockItem> VISE_ITEM = ITEMS.registerSimpleBlockItem(VISE);
    public static final Supplier<BlockEntityType<ViseBlockEntity>> VISE_ENTITY = BLOCK_ENTITIES.register(
            "gunsmith_vise", () -> BlockEntityType.Builder.of(ViseBlockEntity::new, VISE.get()).build(null));

    private Vise() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey().equals(TAB)) {
                e.accept(VISE_ITEM.get());
            }
        });
    }

    /** Adds a mod's way of fitting things into its items. */
    public static void register(ItemFitter fitter) {
        FITTERS.add(fitter);
    }

    /** Every fitter that works on the item, in the order they were registered (an item can take several kinds). */
    public static List<ItemFitter> fitters(ItemStack held) {
        return FITTERS.stream().filter(f -> f.handles(held)).toList();
    }

    /** The first fitter that can seat this fitting in the held item now. */
    public static Optional<ItemFitter> fitter(ItemStack held, ItemStack fitting) {
        return fitters(held).stream().filter(f -> f.fits(held, fitting)).findFirst();
    }
}
