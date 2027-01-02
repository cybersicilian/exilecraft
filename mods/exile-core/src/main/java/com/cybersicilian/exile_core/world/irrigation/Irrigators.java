package com.cybersicilian.exile_core.world.irrigation;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.soil.SoilTable;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The three ways to water a dry field (#475 steps 3 and 4, docs/irrigation-and-water.md):
 * <ul>
 *   <li><b>Ditch</b>: a shovel on dirt beside a water store, or beside a ditch, digs one (no recipe, no item). While
 *   its run reaches a store holding water it is wet, keeps farmland within 4 moist, and each stage those crops grow
 *   draws from the store ({@link Ditches}).</li>
 *   <li><b>Olla</b>: a buried clay pot holding 1,000 mB, filled by bucket. It keeps the 8 farmland blocks round it
 *   moist, and their stages draw 40% of a ditch's draw from it.</li>
 *   <li><b>Drip line</b>: bronze, fed by pipes; waters the same 3 by 3 at the full draw, and carries a dissolved soil
 *   amendment to the soil of each crop it waters, over 16 stages (fertigation).</li>
 * </ul>
 * The numbers are exile-rules {@link Irrigation}'s; {@code FieldWater.drawStage} asks {@link #payBeside} and
 * {@link Ditches#draw} before the capture blocks in reach and the still-water ledger.
 */
public final class Irrigators {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<DitchBlock> DITCH = BLOCKS.registerBlock("ditch", DitchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.6f).sound(SoundType.GRAVEL).randomTicks());
    public static final DeferredBlock<WatererBlock> OLLA = BLOCKS.registerBlock("olla",
            p -> new WatererBlock(p, WatererBlock.Kind.OLLA, Block.box(2, 0, 2, 14, 16, 14)),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.0f).sound(SoundType.DECORATED_POT).noOcclusion());
    public static final DeferredBlock<WatererBlock> DRIP_LINE = BLOCKS.registerBlock("drip_line",
            p -> new WatererBlock(p, WatererBlock.Kind.DRIP_LINE, Block.box(0, 0, 0, 16, 16, 16)),
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(2.0f, 6.0f).sound(SoundType.COPPER).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> OLLA_ITEM = ITEMS.registerSimpleBlockItem(OLLA);
    public static final DeferredItem<BlockItem> DRIP_LINE_ITEM = ITEMS.registerSimpleBlockItem(DRIP_LINE);

    public static final Supplier<BlockEntityType<WatererBlockEntity>> BE = BLOCK_ENTITIES.register("waterer",
            () -> BlockEntityType.Builder.of(WatererBlockEntity::new, OLLA.get(), DRIP_LINE.get()).build(null));

    private Irrigators() {}

    /** Called once from {@code FiniteWorld.init}. */
    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BE.get(),
                (be, side) -> be.handler()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.FARMING) {
                e.accept(OLLA_ITEM);
                e.accept(DRIP_LINE_ITEM);
            }
        });
        NeoForge.EVENT_BUS.addListener(Irrigators::onShovel);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Irrigators::onDissolve);
    }

    /** A shovel on dirt, a path or farmland beside a ditch or a water store digs a ditch instead of a path. */
    private static void onShovel(BlockEvent.BlockToolModificationEvent e) {
        if (e.getItemAbility() != ItemAbilities.SHOVEL_FLATTEN || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = e.getState();
        if (!state.is(BlockTags.DIRT) && !state.is(Blocks.DIRT_PATH) && !(state.getBlock() instanceof FarmBlock)) return;
        if (!Ditches.joins(level, e.getPos())) return;
        e.setFinalState(DITCH.get().defaultBlockState());
    }

    /**
     * A soil amendment used on a drip line holding water dissolves into it (before {@code SoilFertility.onUse} would
     * spread it on the ground under the line).
     */
    private static void onDissolve(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (!(level.getBlockEntity(e.getPos()) instanceof WatererBlockEntity be) || be.kind() != WatererBlock.Kind.DRIP_LINE) return;
        ItemStack held = e.getItemStack();
        Optional<SoilTable.Amendment> a = SoilTable.INSTANCE.amendment(held);
        if (a.isEmpty()) return;
        e.setCanceled(true);
        if (!be.dissolve(a.get())) {
            e.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (!e.getEntity().getAbilities().instabuild) held.shrink(1);
        level.playSound(null, e.getPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6f, 1.2f);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /**
     * The ollas and drip lines beside the crop's farmland pay what they can of one stage's draw; returns the mB still
     * to be found (a ditch, a cistern in reach, the still-water ledger).
     */
    public static int payBeside(ServerLevel level, BlockPos crop, int drawMb) {
        BlockPos farmland = crop.below();
        int left = drawMb;
        for (BlockPos p : BlockPos.betweenClosed(farmland.offset(-1, 0, -1), farmland.offset(1, 0, 1))) {
            if (left <= 0) break;
            if (level.getBlockEntity(p) instanceof WatererBlockEntity be) left = be.pay(level, crop, left);
        }
        return left;
    }

    /** The four sides a ditch runs along. */
    static Iterable<Direction> sides() { return Direction.Plane.HORIZONTAL; }
}
