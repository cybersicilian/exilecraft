package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Station work's blocks (docs/station-work.md): the Work Crate, its capability (hoppers and Create see the lid's
 * rules through {@link SidedInvWrapper}), and the sneak-use that sets a crate's sample. ExileCore calls {@link #init}.
 */
public final class WorkRegistry {
    private WorkRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<WorkCrateBlock> WORK_CRATE = BLOCKS.registerBlock("work_crate", WorkCrateBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD));
    public static final DeferredItem<BlockItem> WORK_CRATE_ITEM = ITEMS.registerSimpleBlockItem(WORK_CRATE);

    public static final Supplier<BlockEntityType<WorkCrateBlockEntity>> WORK_CRATE_BE = BLOCK_ENTITIES.register("work_crate",
            () -> BlockEntityType.Builder.of(WorkCrateBlockEntity::new, WORK_CRATE.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                WORK_CRATE_BE.get(), (crate, side) -> new SidedInvWrapper(crate, side)));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(WORK_CRATE_ITEM);
        });
        NeoForge.EVENT_BUS.addListener(WorkRegistry::onRightClickBlock);
    }

    /** Sneak-use holding something on a Work Crate sets one of it on the lid as the sample (both sides cancel). */
    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        ItemStack held = e.getItemStack();
        if (e.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || held.isEmpty()
                || !e.getLevel().getBlockState(e.getPos()).is(WORK_CRATE.get())) {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        ItemStack previous = WorkCrateBlock.setSample(level, e.getPos(), held);
        if (!player.getAbilities().instabuild) held.shrink(1);
        if (!previous.isEmpty() && !player.getInventory().add(previous)) player.drop(previous, false);
        level.playSound(null, e.getPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6f, 1.2f);
    }
}
