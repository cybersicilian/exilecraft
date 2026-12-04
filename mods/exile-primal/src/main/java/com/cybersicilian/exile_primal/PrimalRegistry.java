package com.cybersicilian.exile_primal;

import com.cybersicilian.exile_primal.carve.CarveBlock;
import com.cybersicilian.exile_primal.carve.CarveBlockEntity;
import com.cybersicilian.exile_primal.forge.AnvilBlock;
import com.cybersicilian.exile_primal.forge.AnvilBlockEntity;
import com.cybersicilian.exile_primal.forge.ForgedData;
import com.cybersicilian.exile_primal.forge.TongsItem;
import com.cybersicilian.exile_primal.forge.WorkpieceData;
import com.cybersicilian.exile_primal.forge.WorkpieceItem;
import com.cybersicilian.exile_primal.heat.HearthBlock;
import com.cybersicilian.exile_primal.heat.HearthBlockEntity;
import com.cybersicilian.exile_primal.heat.HeatData;
import com.cybersicilian.exile_primal.sculpt.SculptBlock;
import com.cybersicilian.exile_primal.sculpt.SculptBlockEntity;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything Exile Primal registers. */
public final class PrimalRegistry {
    private PrimalRegistry() {
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExilePrimal.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExilePrimal.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExilePrimal.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExilePrimal.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExilePrimal.MODID);

    // ---- data components -------------------------------------------------------------------------------------

    /** An item's heat ({@link HeatData}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HeatData>> HEAT =
            COMPONENTS.registerComponentType("heat", b -> b.persistent(HeatData.CODEC).networkSynchronized(HeatData.STREAM));
    /** A forged part's record ({@link ForgedData}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ForgedData>> FORGED =
            COMPONENTS.registerComponentType("forged", b -> b.persistent(ForgedData.CODEC).networkSynchronized(ForgedData.STREAM));
    /** Unfinished forging, on the workpiece item and on an anvil's block item ({@link WorkpieceData}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WorkpieceData>> WORKPIECE =
            COMPONENTS.registerComponentType("workpiece", b -> b.persistent(WorkpieceData.CODEC).networkSynchronized(WorkpieceData.STREAM));
    /** Burn energy left in a hearth, kept on its item when it is broken. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FUEL =
            COMPONENTS.registerComponentType("fuel", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** Strokes a stackable tool (a hammerstone) has taken, once it is split off its stack. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WEAR =
            COMPONENTS.registerComponentType("wear", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    // ---- worksites (no items: they come from what is laid down) ----------------------------------------------

    /** A piece being carved: knapped, whittled or chiselled. */
    public static final DeferredBlock<CarveBlock> CARVING = BLOCKS.registerBlock("carving", CarveBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.6F).sound(SoundType.STONE)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY).dynamicShape());
    /** A piece being sculpted: clay formed by hand. */
    public static final DeferredBlock<SculptBlock> SCULPTING = BLOCKS.registerBlock("sculpting", SculptBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.CLAY).strength(0.3F).sound(SoundType.GRAVEL)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY).dynamicShape());

    // ---- stations ----------------------------------------------------------------------------------------------

    /** A hearth: a bed of fuel that heats what is laid on it. */
    public static final DeferredBlock<HearthBlock> HEARTH = BLOCKS.registerBlock("hearth", HearthBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5F).sound(SoundType.STONE)
                    .noOcclusion().lightLevel(s -> s.getValue(HearthBlock.LIT) ? 12 : 0).requiresCorrectToolForDrops());
    /** The Act 0 anvil: a flat stone. Soft metals only. */
    public static final DeferredBlock<AnvilBlock> STONE_ANVIL = BLOCKS.registerBlock("stone_anvil",
            p -> new AnvilBlock(p, 1), BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F)
                    .sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops());
    /** The iron anvil: every metal, and the anvil's own repair and rename menu. */
    public static final DeferredBlock<AnvilBlock> ANVIL = BLOCKS.registerBlock("anvil",
            p -> new AnvilBlock(p, 2), BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 1200.0F)
                    .sound(SoundType.ANVIL).noOcclusion().requiresCorrectToolForDrops());

    public static final DeferredItem<BlockItem> HEARTH_ITEM = ITEMS.registerSimpleBlockItem(HEARTH);
    public static final DeferredItem<BlockItem> STONE_ANVIL_ITEM = ITEMS.registerSimpleBlockItem(STONE_ANVIL);
    public static final DeferredItem<BlockItem> ANVIL_ITEM = ITEMS.registerSimpleBlockItem(ANVIL);

    // ---- items --------------------------------------------------------------------------------------------------

    /** Green-wood tongs: the first way to hold hot metal; they scorch and wear out. */
    public static final DeferredItem<TongsItem> WOODEN_TONGS = ITEMS.register("wooden_tongs",
            () -> new TongsItem(new Item.Properties().durability(96)));
    /** Iron tongs, forged. */
    public static final DeferredItem<TongsItem> IRON_TONGS = ITEMS.register("iron_tongs",
            () -> new TongsItem(new Item.Properties().durability(900)));
    /** Metal half-way through forging, taken off the anvil to reheat. Never crafted. */
    public static final DeferredItem<WorkpieceItem> WORKPIECE_ITEM = ITEMS.register("workpiece",
            () -> new WorkpieceItem(new Item.Properties().stacksTo(1)));

    // ---- block entities ---------------------------------------------------------------------------------------

    public static final Supplier<BlockEntityType<CarveBlockEntity>> CARVING_BE = BLOCK_ENTITIES.register("carving",
            () -> BlockEntityType.Builder.of(CarveBlockEntity::new, CARVING.get()).build(null));
    public static final Supplier<BlockEntityType<SculptBlockEntity>> SCULPTING_BE = BLOCK_ENTITIES.register("sculpting",
            () -> BlockEntityType.Builder.of(SculptBlockEntity::new, SCULPTING.get()).build(null));
    public static final Supplier<BlockEntityType<HearthBlockEntity>> HEARTH_BE = BLOCK_ENTITIES.register("hearth",
            () -> BlockEntityType.Builder.of(HearthBlockEntity::new, HEARTH.get()).build(null));
    public static final Supplier<BlockEntityType<AnvilBlockEntity>> ANVIL_BE = BLOCK_ENTITIES.register("anvil",
            () -> BlockEntityType.Builder.of(AnvilBlockEntity::new, STONE_ANVIL.get(), ANVIL.get()).build(null));

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.exile_primal"))
            .icon(() -> new ItemStack(STONE_ANVIL_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(HEARTH_ITEM.get());
                out.accept(STONE_ANVIL_ITEM.get());
                out.accept(ANVIL_ITEM.get());
                out.accept(WOODEN_TONGS.get());
                out.accept(IRON_TONGS.get());
            })
            .build());

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
    }
}
