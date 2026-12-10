package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Surface ore samples (#792, #793): one {@code loose_<ore>} block per ore whose veins come near enough the surface to
 * be read from it, the Act 0 rung of the ore-cue ladder (docs/progression/signatures.md). The list is the ore table's
 * shallow rows: {@code datapacks/tools/gen_ores.py} picks them (SAMPLE_ORES), checks this list against its own, and
 * writes each block's models, loot table and the Wilderness feature that lays them over their veins. Deep, Nether and
 * End ores get none: the scanner and the core sample answer for those.
 */
public final class OreSamples {
    private OreSamples() {}

    /** Must match gen_ores.py's SAMPLE_ORES (it fails otherwise). */
    public static final List<String> ORES = List.of("coal", "copper", "iron", "zinc", "tin", "emerald");

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final Map<String, DeferredBlock<OreSampleBlock>> SAMPLES = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> SAMPLE_ITEMS = new LinkedHashMap<>();

    static {
        for (String ore : ORES) {
            DeferredBlock<OreSampleBlock> block = BLOCKS.registerBlock("loose_" + ore, OreSampleBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instabreak().noCollission().noOcclusion()
                            .sound(SoundType.STONE).pushReaction(PushReaction.DESTROY));
            SAMPLES.put(ore, block);
            SAMPLE_ITEMS.put(ore, ITEMS.registerSimpleBlockItem(block));
        }
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) SAMPLE_ITEMS.values().forEach(i -> e.accept(i.get()));
        });
    }
}
