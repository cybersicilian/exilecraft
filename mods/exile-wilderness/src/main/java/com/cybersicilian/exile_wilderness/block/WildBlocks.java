package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The redwood set: every vanilla wood block has a redwood variant (logical completion). Other mods' wood families
 * (Quark, Supplementaries, Macaw's, Handcrafted, Farmer's Delight, Create and the rest) come from Every Compat, which
 * builds them from these blocks and textures, so a new wood here gets its full set with no per-mod work.
 */
public final class WildBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileWilderness.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileWilderness.MODID);

    /** Redwood's own block set and wood type: sounds as wood, and the sign and boat textures under its name. */
    public static final BlockSetType REDWOOD_SET = BlockSetType.register(new BlockSetType("exile_wilderness:redwood"));
    public static final WoodType REDWOOD_TYPE = WoodType.register(new WoodType("exile_wilderness:redwood", REDWOOD_SET));

    private static BlockBehaviour.Properties copy(Block b) {
        return BlockBehaviour.Properties.ofFullCopy(b);
    }

    public static final DeferredBlock<StrippableLogBlock> STRIPPED_REDWOOD_LOG = block("stripped_redwood_log",
            () -> new StrippableLogBlock(copy(Blocks.STRIPPED_SPRUCE_LOG), null));
    public static final DeferredBlock<StrippableLogBlock> REDWOOD_LOG = block("redwood_log",
            () -> new StrippableLogBlock(copy(Blocks.SPRUCE_LOG), STRIPPED_REDWOOD_LOG));
    public static final DeferredBlock<StrippableLogBlock> STRIPPED_REDWOOD_WOOD = block("stripped_redwood_wood",
            () -> new StrippableLogBlock(copy(Blocks.STRIPPED_SPRUCE_WOOD), null));
    public static final DeferredBlock<StrippableLogBlock> REDWOOD_WOOD = block("redwood_wood",
            () -> new StrippableLogBlock(copy(Blocks.SPRUCE_WOOD), STRIPPED_REDWOOD_WOOD));
    /** The dense core of an elder redwood: a reward for felling one (a Tinkers material later). */
    public static final DeferredBlock<StrippableLogBlock> REDWOOD_HEARTWOOD = block("redwood_heartwood",
            () -> new StrippableLogBlock(copy(Blocks.STRIPPED_DARK_OAK_LOG).strength(4.0F), null));
    public static final DeferredBlock<Block> REDWOOD_PLANKS = block("redwood_planks",
            () -> new Block(copy(Blocks.SPRUCE_PLANKS)));
    public static final DeferredBlock<StairBlock> REDWOOD_STAIRS = block("redwood_stairs",
            () -> new StairBlock(REDWOOD_PLANKS.get().defaultBlockState(), copy(Blocks.SPRUCE_STAIRS)));
    public static final DeferredBlock<SlabBlock> REDWOOD_SLAB = block("redwood_slab",
            () -> new SlabBlock(copy(Blocks.SPRUCE_SLAB)));
    public static final DeferredBlock<FenceBlock> REDWOOD_FENCE = block("redwood_fence",
            () -> new FenceBlock(copy(Blocks.SPRUCE_FENCE)));
    public static final DeferredBlock<FenceGateBlock> REDWOOD_FENCE_GATE = block("redwood_fence_gate",
            () -> new FenceGateBlock(REDWOOD_TYPE, copy(Blocks.SPRUCE_FENCE_GATE)));
    public static final DeferredBlock<DoorBlock> REDWOOD_DOOR = BLOCKS.register("redwood_door",
            () -> new DoorBlock(REDWOOD_SET, copy(Blocks.SPRUCE_DOOR)));
    public static final DeferredItem<DoubleHighBlockItem> REDWOOD_DOOR_ITEM = ITEMS.register("redwood_door",
            () -> new DoubleHighBlockItem(REDWOOD_DOOR.get(), new Item.Properties()));
    public static final DeferredBlock<TrapDoorBlock> REDWOOD_TRAPDOOR = block("redwood_trapdoor",
            () -> new TrapDoorBlock(REDWOOD_SET, copy(Blocks.SPRUCE_TRAPDOOR)));
    public static final DeferredBlock<PressurePlateBlock> REDWOOD_PRESSURE_PLATE = block("redwood_pressure_plate",
            () -> new PressurePlateBlock(REDWOOD_SET, copy(Blocks.SPRUCE_PRESSURE_PLATE)));
    public static final DeferredBlock<ButtonBlock> REDWOOD_BUTTON = block("redwood_button",
            () -> new ButtonBlock(REDWOOD_SET, 30, copy(Blocks.SPRUCE_BUTTON)));

    public static final DeferredBlock<StandingSignBlock> REDWOOD_SIGN = BLOCKS.register("redwood_sign",
            () -> new StandingSignBlock(REDWOOD_TYPE, copy(Blocks.SPRUCE_SIGN)));
    public static final DeferredBlock<WallSignBlock> REDWOOD_WALL_SIGN = BLOCKS.register("redwood_wall_sign",
            () -> new WallSignBlock(REDWOOD_TYPE, copy(Blocks.SPRUCE_WALL_SIGN)));
    public static final DeferredItem<SignItem> REDWOOD_SIGN_ITEM = ITEMS.register("redwood_sign",
            () -> new SignItem(new Item.Properties().stacksTo(16), REDWOOD_SIGN.get(), REDWOOD_WALL_SIGN.get()));
    public static final DeferredBlock<CeilingHangingSignBlock> REDWOOD_HANGING_SIGN = BLOCKS.register("redwood_hanging_sign",
            () -> new CeilingHangingSignBlock(REDWOOD_TYPE, copy(Blocks.SPRUCE_HANGING_SIGN)));
    public static final DeferredBlock<WallHangingSignBlock> REDWOOD_WALL_HANGING_SIGN = BLOCKS.register("redwood_wall_hanging_sign",
            () -> new WallHangingSignBlock(REDWOOD_TYPE, copy(Blocks.SPRUCE_WALL_HANGING_SIGN)));
    public static final DeferredItem<HangingSignItem> REDWOOD_HANGING_SIGN_ITEM = ITEMS.register("redwood_hanging_sign",
            () -> new HangingSignItem(REDWOOD_HANGING_SIGN.get(), REDWOOD_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));

    public static final DeferredItem<BoatItem> REDWOOD_BOAT = ITEMS.register("redwood_boat",
            () -> new BoatItem(false, WildBoats.REDWOOD.getValue(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BoatItem> REDWOOD_CHEST_BOAT = ITEMS.register("redwood_chest_boat",
            () -> new BoatItem(true, WildBoats.REDWOOD.getValue(), new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<LeavesBlock> REDWOOD_LEAVES = block("redwood_leaves",
            () -> new LeavesBlock(copy(Blocks.SPRUCE_LEAVES)));
    public static final DeferredBlock<RedwoodSaplingBlock> REDWOOD_SAPLING = block("redwood_sapling",
            () -> new RedwoodSaplingBlock(copy(Blocks.SPRUCE_SAPLING)));

    /** Cords lashed over a woodpile; stands in for the rails structures lay on logs as straps (LogStrapBlock). */
    public static final DeferredBlock<LogStrapBlock> LOG_STRAP = block("log_strap",
            () -> new LogStrapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).noCollission().strength(0.2F)
                    .sound(SoundType.WOOL).ignitedByLava().pushReaction(PushReaction.DESTROY)));

    private static <B extends Block> DeferredBlock<B> block(String name, Supplier<B> factory) {
        DeferredBlock<B> b = BLOCKS.register(name, factory);
        ITEMS.registerSimpleBlockItem(b);
        return b;
    }

    /** Lets the vanilla sign and hanging sign block entities (and so their renderers) accept the redwood signs. */
    public static void addSignBlocks() {
        BlockEntityType.SIGN.validBlocks = with(BlockEntityType.SIGN.validBlocks, REDWOOD_SIGN.get(), REDWOOD_WALL_SIGN.get());
        BlockEntityType.HANGING_SIGN.validBlocks = with(BlockEntityType.HANGING_SIGN.validBlocks,
                REDWOOD_HANGING_SIGN.get(), REDWOOD_WALL_HANGING_SIGN.get());
    }

    private static Set<Block> with(Set<Block> blocks, Block... more) {
        Set<Block> out = new HashSet<>(blocks);
        out.addAll(List.of(more));
        return Set.copyOf(out);
    }

    private WildBlocks() {
    }
}
