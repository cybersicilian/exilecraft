package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Exile Wilderness's woods ({@link WoodSet}: the redwood and the fruit woods) and its other blocks. Other mods' wood families
 * (Quark, Supplementaries, Macaw's, Handcrafted, Farmer's Delight, Create and the rest) come from Every Compat, which
 * builds them from these blocks and textures, so a new wood here gets its full set with no per-mod work.
 */
public final class WildBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileWilderness.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileWilderness.MODID);

    /** The redwood (the Frontier ring's old growth): its whole family, copying spruce's members. */
    public static final WoodSet REDWOOD = wood("redwood", "spruce", null, null, () -> WildBoats.REDWOOD.getValue());
    public static final DeferredBlock<StrippableLogBlock> REDWOOD_LOG = REDWOOD.log;
    public static final DeferredBlock<StrippableLogBlock> REDWOOD_WOOD = REDWOOD.wood;
    public static final DeferredBlock<Block> REDWOOD_PLANKS = REDWOOD.planks;
    public static final WoodType REDWOOD_TYPE = REDWOOD.type;
    /** The dense core of an elder redwood: a reward for felling one (a Tinkers material later). */
    public static final DeferredBlock<StrippableLogBlock> REDWOOD_HEARTWOOD = block("redwood_heartwood",
            () -> new StrippableLogBlock(copy(Blocks.STRIPPED_DARK_OAK_LOG).strength(4.0F), null));

    // The fruit woods (#1458; Ian, 1 Dec 2026: a wood for each fruit tree's rootstock where the pack has none of its
    // kin). Each grows as a Dynamic Trees family under its fruit's own leaves (Exile Core's dt_woods); rose-family
    // fruit copy cherry's members, tropical ones jungle's, the light soft woods birch's.
    public static final WoodSet PEAR = wood("pear", "cherry", MapColor.COLOR_GRAY, MapColor.TERRACOTTA_PINK, () -> WildBoats.PEAR.getValue());
    public static final WoodSet PEACH = wood("peach", "cherry", MapColor.TERRACOTTA_BROWN, MapColor.TERRACOTTA_RED, () -> WildBoats.PEACH.getValue());
    public static final WoodSet HAWTHORN = wood("hawthorn", "cherry", MapColor.TERRACOTTA_LIGHT_GRAY, MapColor.TERRACOTTA_WHITE, () -> WildBoats.HAWTHORN.getValue());
    public static final WoodSet LYCHEE = wood("lychee", "jungle", MapColor.COLOR_GRAY, MapColor.TERRACOTTA_BROWN, () -> WildBoats.LYCHEE.getValue());
    public static final WoodSet MANGO = wood("mango", "jungle", MapColor.COLOR_BROWN, MapColor.TERRACOTTA_YELLOW, () -> WildBoats.MANGO.getValue());
    public static final WoodSet MANGOSTEEN = wood("mangosteen", "jungle", MapColor.COLOR_BLACK, MapColor.TERRACOTTA_RED, () -> WildBoats.MANGOSTEEN.getValue());
    public static final WoodSet DURIAN = wood("durian", "jungle", MapColor.TERRACOTTA_RED, MapColor.TERRACOTTA_PINK, () -> WildBoats.DURIAN.getValue());
    public static final WoodSet BAYBERRY = wood("bayberry", "birch", MapColor.COLOR_LIGHT_GRAY, MapColor.SAND, () -> WildBoats.BAYBERRY.getValue());
    public static final WoodSet FIG = wood("fig", "birch", MapColor.COLOR_LIGHT_GRAY, MapColor.WOOL, () -> WildBoats.FIG.getValue());
    // HarvestCraft 2's fruit trees whose kin the pack had no wood of (#2521): the olive; the pawpaw (Annonaceae, with the
    // soursop and the nutmeg on it); the guava; the star fruit.
    public static final WoodSet OLIVE = wood("olive", "birch", MapColor.COLOR_LIGHT_GRAY, MapColor.SAND, () -> WildBoats.OLIVE.getValue());
    public static final WoodSet PAWPAW = wood("pawpaw", "jungle", MapColor.COLOR_GRAY, MapColor.TERRACOTTA_WHITE, () -> WildBoats.PAWPAW.getValue());
    public static final WoodSet GUAVA = wood("guava", "jungle", MapColor.TERRACOTTA_ORANGE, MapColor.TERRACOTTA_PINK, () -> WildBoats.GUAVA.getValue());
    public static final WoodSet STARFRUIT = wood("starfruit", "jungle", MapColor.COLOR_BROWN, MapColor.TERRACOTTA_YELLOW, () -> WildBoats.STARFRUIT.getValue());

    // The Welkin's own tree (#3393; calls dashboard, 2026-12-12: the rigging wood). A wind-flagged conifer above the cloud sea, low
    // and bent leeward; its light, springy timber goes into airship rigging. Spruce's members, pale and silvered.
    public static final WoodSet WINDSPAR = wood("windspar", "spruce", MapColor.COLOR_LIGHT_GRAY, MapColor.SAND, () -> WildBoats.WINDSPAR.getValue());
    /** The windspar's needles: Dynamic Trees grows the tree, these are its primitive leaves. */
    public static final DeferredBlock<LeavesBlock> WINDSPAR_LEAVES = block("windspar_leaves",
            () -> new LeavesBlock(copy(Blocks.SPRUCE_LEAVES)));

    public static final DeferredBlock<LeavesBlock> REDWOOD_LEAVES = block("redwood_leaves",
            () -> new LeavesBlock(copy(Blocks.SPRUCE_LEAVES)));
    public static final DeferredBlock<RedwoodSaplingBlock> REDWOOD_SAPLING = block("redwood_sapling",
            () -> new RedwoodSaplingBlock(copy(Blocks.SPRUCE_SAPLING)));

    /** Cords lashed over a woodpile; stands in for the rails structures lay on logs as straps (LogStrapBlock). */
    public static final DeferredBlock<LogStrapBlock> LOG_STRAP = block("log_strap",
            () -> new LogStrapBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).noCollission().strength(0.2F)
                    .sound(SoundType.WOOL).ignitedByLava().pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<Block> SALT_CRUST = block("salt_crust",
            () -> new Block(copy(Blocks.SAND).strength(0.5F)));

    /**
     * The Selenite Caves' standing crystal (#3383): giant gypsum, soft enough for any pickaxe. Mined for
     * {@link #GYPSUM} (Silk Touch keeps the crystal); gypsum burns to plaster in the pit kiln.
     */
    public static final DeferredBlock<Block> SELENITE_CRYSTAL = block("selenite_crystal",
            () -> new Block(copy(Blocks.CALCITE).strength(0.8F).lightLevel(s -> 3)));
    /** Gypsum, broken from selenite crystal: burned in the pit kiln to plaster (exile/kiln_firing/plaster.json). */
    public static final DeferredItem<Item> GYPSUM = ITEMS.registerSimpleItem("gypsum");

    /** Running water: plain water that keeps its stream's heading, laid by the drainage carving (no item, no drops). */
    public static final DeferredBlock<StreamWaterBlock> STREAM_WATER = BLOCKS.register("stream_water",
            () -> new StreamWaterBlock(copy(Blocks.WATER).noLootTable()));

    /** Running lava: plain lava that keeps its flow's heading, laid by the lava carving (no item, no drops). */
    public static final DeferredBlock<StreamLavaBlock> STREAM_LAVA = BLOCKS.register("stream_lava",
            () -> new StreamLavaBlock(copy(Blocks.LAVA).noLootTable()));

    public static final DeferredBlock<com.cybersicilian.exile_wilderness.block.cavern.CavernChairBlock> STOOL =
            block("lashed_stool", () -> new com.cybersicilian.exile_wilderness.block.cavern.CavernChairBlock(copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final DeferredBlock<com.cybersicilian.exile_wilderness.block.cavern.CavernChairBlock> CHAIR =
            block("upholstered_chair", () -> new com.cybersicilian.exile_wilderness.block.cavern.CavernChairBlock(copy(Blocks.SPRUCE_PLANKS).noOcclusion()));

    private static BlockBehaviour.Properties copy(Block b) {
        return BlockBehaviour.Properties.ofFullCopy(b);
    }

    private static WoodSet wood(String name, String base, MapColor bark, MapColor timber, Supplier<Boat.Type> boat) {
        return new WoodSet(BLOCKS, ITEMS, ExileWilderness.MODID, name, base, bark, timber, boat);
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Supplier<B> factory) {
        DeferredBlock<B> b = BLOCKS.register(name, factory);
        ITEMS.registerSimpleBlockItem(b);
        return b;
    }

    /** Lets the vanilla sign and hanging sign block entities (and so their renderers) accept every wood's signs. */
    public static void addSignBlocks() {
        WoodSet.addSignBlocks();
    }

    private WildBlocks() {
    }
}
