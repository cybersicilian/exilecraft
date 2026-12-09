package com.cybersicilian.exile_wilderness.block.orchard;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * HarvestCraft 2's fruit plants grown the pack's way (#2521; DESIGN-CALLS "HC2 fruit trees"). Shares {@link WildBlocks}'
 * registers. The data (models, loot, the Dynamic Trees species, grafts) is written by
 * tools/progression/generators/food/fit_harvestcraft.py from harvestcraft_table.py, whose GRAFTED and VINE_ID these
 * lists follow.
 * <ul>
 *   <li><b>Leaves</b>: each kept HC2 tree's own leaves. They are the primitive of its Dynamic Trees leaves, so a leaf
 *   cut with shears is that tree's scion: grafted at the workbench on its stock's seed it makes the tree's seed. Verb:
 *   graft.</li>
 *   <li><b>Trellis vines</b> (pepper, vanilla, passion fruit): crops that climb a fence, wall or rope and fruit again
 *   after picking ({@link TrellisCropBlock}). Planted from a cutting. Verb: train.</li>
 * </ul>
 */
public final class OrchardBlocks {
    /** harvestcraft_table.GRAFTED: one leaves block a tree. */
    public static final List<String> LEAVES_IDS = List.of("apricot_leaves", "breadfruit_leaves", "candlenut_leaves",
            "gooseberry_leaves", "grapefruit_leaves", "guava_leaves", "jackfruit_leaves", "lime_leaves", "nutmeg_leaves",
            "olive_leaves", "papaya_leaves", "pawpaw_leaves", "plum_leaves", "rambutan_leaves", "soursop_leaves",
            "starfruit_leaves", "tamarind_leaves");
    public static final Map<String, DeferredBlock<LeavesBlock>> LEAVES;

    static {
        Map<String, DeferredBlock<LeavesBlock>> leaves = new LinkedHashMap<>();
        for (String id : LEAVES_IDS) {
            DeferredBlock<LeavesBlock> b = WildBlocks.BLOCKS.register(id,
                    () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)));
            WildBlocks.ITEMS.registerSimpleBlockItem(b);
            leaves.put(id, b);
        }
        LEAVES = Collections.unmodifiableMap(leaves);
    }

    public static final DeferredItem<Item> PEPPER_CUTTING = cutting("pepper", () -> OrchardBlocks.PEPPER_VINE.get());
    public static final DeferredBlock<TrellisCropBlock> PEPPER_VINE = vine("pepper_vine", PEPPER_CUTTING);
    public static final DeferredItem<Item> VANILLA_CUTTING = cutting("vanilla", () -> OrchardBlocks.VANILLA_VINE.get());
    public static final DeferredBlock<TrellisCropBlock> VANILLA_VINE = vine("vanilla_vine", VANILLA_CUTTING);
    public static final DeferredItem<Item> PASSION_FRUIT_CUTTING =
            cutting("passion_fruit", () -> OrchardBlocks.PASSION_FRUIT_VINE.get());
    public static final DeferredBlock<TrellisCropBlock> PASSION_FRUIT_VINE = vine("passion_fruit_vine", PASSION_FRUIT_CUTTING);

    private static DeferredItem<Item> cutting(String name, java.util.function.Supplier<TrellisCropBlock> vine) {
        return WildBlocks.ITEMS.register(name + "_cutting", () -> new ItemNameBlockItem(vine.get(), new Item.Properties()));
    }

    private static DeferredBlock<TrellisCropBlock> vine(String id, DeferredItem<Item> cutting) {
        return WildBlocks.BLOCKS.register(id, () -> new TrellisCropBlock(cutting, id,
                BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                        .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY)));
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    private OrchardBlocks() {
    }
}
