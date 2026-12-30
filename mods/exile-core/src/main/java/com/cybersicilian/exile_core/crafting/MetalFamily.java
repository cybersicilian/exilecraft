package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WaterloggedTransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The metal family's item forms that no mod in the pack has (#1826; design rules 5 and 6, logical completion): dust,
 * rod, wire, spring, foil and gear for the pack's metals, registered from one table as {@code exile_core:<metal>_<form>}. The same
 * table drives {@code tools/textures/metal_family.py}, which writes each one's icon, model, name, {@code #c:} tag,
 * recipe, ledger row and family-manifest member, and whose {@code --check} fails when the two tables differ. Plain
 * items: what they are for is all in data.
 *
 * <p>The decor set no mod has is here too, as blocks from a second table: cut, bricks and tiles (plain cubes), pillar,
 * grate (see-through, waterloggable), bars, chain, door and trapdoor (opened by hand, as copper's are) and lantern.
 * A cut block is {@code exile_core:cut_<metal>}; the rest are {@code exile_core:<metal>_<kind>}. The generator writes
 * each one's textures, models, blockstate, loot, tags, recipe, name, ledger row and manifest member.
 *
 * <p>A {@code raw_block} is the metal's raw form pressed nine to a block, {@code exile_core:raw_<metal>_block}, for a
 * metal whose raw block no mod has: tin's, the Block of Cassiterite (the full ore set is kept; Ian, 2026-12-13, #3485).
 */
public final class MetalFamily {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    /** Every form by its path ({@code tin_rod}), in table order. */
    public static final Map<String, DeferredItem<Item>> ALL = new LinkedHashMap<>();
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    /** Every decor block by its path ({@code tin_bricks}, {@code cut_tin}), in table order. */
    public static final Map<String, DeferredBlock<Block>> DECOR = new LinkedHashMap<>();
    /** The decor blocks' items, by the same paths. */
    public static final Map<String, DeferredItem<BlockItem>> DECOR_ITEMS = new LinkedHashMap<>();

    static {
        row("copper", "gear", "spring", "foil");
        row("tin", "dust", "rod", "wire", "gear", "foil");
        row("zinc", "dust", "rod", "wire", "gear", "foil");
        row("lead", "rod", "wire", "gear", "foil");
        row("silver", "rod", "wire", "gear", "foil");
        row("gold", "gear", "foil");
        row("iron", "gear", "spring", "foil");
        row("bronze", "dust", "rod", "wire", "gear", "spring", "foil");
        row("brass", "dust", "wire", "spring", "foil");
        row("steel", "dust", "rod", "gear", "spring", "foil");
        row("cast_iron", "dust", "rod", "wire", "gear");
        row("nickel", "wire", "spring", "foil");
        row("platinum", "wire", "foil");
        row("electrum", "spring", "foil");
        row("aluminum", "spring", "foil");

        decor("copper", "bricks", "pillar", "lantern");
        decor("tin", "cut", "bricks", "tiles", "pillar", "grate", "bars", "chain", "door", "trapdoor", "lantern", "raw_block");
        decor("zinc", "cut", "tiles", "pillar", "grate", "chain", "lantern");
        decor("lead", "cut", "bricks", "tiles", "pillar", "grate", "chain", "door", "trapdoor", "lantern");
        decor("silver", "cut", "bricks", "tiles", "pillar", "grate", "bars", "chain", "door", "trapdoor", "lantern");
        decor("gold", "cut", "bricks", "tiles", "pillar", "chain", "lantern");
        decor("iron", "bricks", "tiles", "grate");
        decor("bronze", "bricks", "tiles", "grate", "bars", "chain", "door", "trapdoor", "lantern");
        decor("brass", "cut", "pillar", "grate", "chain", "lantern");
        decor("steel", "cut", "bricks", "tiles", "pillar", "grate", "chain", "lantern");
        decor("cast_iron", "cut", "bricks", "tiles", "pillar", "grate", "chain", "door", "trapdoor", "lantern");
    }

    private MetalFamily() {}

    private static void row(String metal, String... forms) {
        for (String form : forms) {
            String path = metal + "_" + form;
            ALL.put(path, ITEMS.registerSimpleItem(path));
        }
    }

    private static void decor(String metal, String... kinds) {
        for (String kind : kinds) {
            String path = kind.equals("cut") ? "cut_" + metal
                    : kind.equals("raw_block") ? "raw_" + metal + "_block" : metal + "_" + kind;
            DeferredBlock<Block> block = BLOCKS.register(path, () -> make(kind));
            DECOR.put(path, block);
            DECOR_ITEMS.put(path, ITEMS.register(path, () -> kind.equals("door")
                    ? new DoubleHighBlockItem(block.get(), new Item.Properties())
                    : new BlockItem(block.get(), new Item.Properties())));
        }
    }

    /** One decor block of a kind. Every metal is as hard as copper's own set; only the look differs. */
    private static Block make(String kind) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(SoundType.METAL);
        return switch (kind) {
            case "pillar" -> new RotatedPillarBlock(p);
            case "grate" -> new WaterloggedTransparentBlock(p.sound(SoundType.COPPER_GRATE).noOcclusion()
                    .isValidSpawn((s, l, at, e) -> false).isRedstoneConductor((s, l, at) -> false)
                    .isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false)) { };
            case "bars" -> new IronBarsBlock(p.strength(5.0F, 6.0F).noOcclusion()) { };
            case "chain" -> new ChainBlock(p.strength(5.0F, 6.0F).sound(SoundType.CHAIN).noOcclusion()) { };
            case "door" -> new DoorBlock(BlockSetType.COPPER, p.noOcclusion().pushReaction(PushReaction.DESTROY)) { };
            case "trapdoor" -> new TrapDoorBlock(BlockSetType.COPPER, p.noOcclusion()
                    .isValidSpawn((s, l, at, e) -> false)) { };
            case "lantern" -> new LanternBlock(p.strength(3.5F).sound(SoundType.LANTERN).lightLevel(s -> 15)
                    .noOcclusion().pushReaction(PushReaction.DESTROY)) { };
            case "raw_block" -> new Block(p.mapColor(MapColor.RAW_IRON).strength(5.0F, 6.0F).sound(SoundType.STONE));
            default -> new Block(p);   // cut, bricks, tiles
        };
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        com.cybersicilian.exile_core.crafting.rules.FittingEffects.init();
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) ALL.values().forEach(i -> e.accept(i.get()));
            if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) DECOR_ITEMS.values().forEach(i -> e.accept(i.get()));
        });
    }
}
