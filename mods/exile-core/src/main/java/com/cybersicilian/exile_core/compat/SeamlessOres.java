package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Seamless Ores is look only (#2878, #3066): a variant ({@code seamlessores:tuff_diamond_ore}) is our own ore restyled
 * to the stone around it, so everything keyed on the base ore must see the base. Resolved once, on first ask after the
 * registries are frozen, from the mod's own {@code SeamlessOresContent.variantOf(Block).sourceBlock()} by reflection
 * (no compile dependency; without the mod every block is its own base).
 *
 * <ul>
 *   <li>Drops: whatever a variant drops as its own block item (silk touch, a machine's pick) becomes the base block's,
 *       so the variant never reaches a player. Its other loot already is the base's (the variant's table references
 *       the base table).</li>
 *   <li>{@link #base(Block)} and {@link #base(Item)}: mining XP ({@code data.SkillXpTable}) and the element makeup
 *       line ({@code chemistry.client.MakeupTooltips}) read the base ore's row.</li>
 *   <li>Names: the variants read as the base ore through the one_name pack's {@code seamlessores} lang file
 *       ({@code tools/lang/seamless_ore_names.py}).</li>
 * </ul>
 * The act and Mining level stand in the ledger ({@code docs/progression/ledger/seamless-ores.csv}), each variant
 * row on its base ore's act; the tool tier comes with the variant's own tags.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class SeamlessOres {
    static final String MODID = "seamlessores";
    private static volatile Map<Block, Block> bases;
    /** Host variants of our own ores Seamless doesn't cover (#3129), registered by their mod at setup. */
    private static final Map<Block, Block> HOSTED = new java.util.concurrent.ConcurrentHashMap<>();

    private SeamlessOres() {}

    /** The base ore a Seamless Ores variant stands for; any other block is its own base. */
    public static Block base(Block block) {
        Block hosted = HOSTED.get(block);
        if (hosted != null) return hosted;
        Map<Block, Block> m = bases;
        if (m == null) m = resolve();
        return m.getOrDefault(block, block);
    }

    /** Reads {@code variant} as {@code base}, as a Seamless variant is: a mod's own host-rock ore (#3129). */
    public static void hosted(Block variant, Block base) {
        HOSTED.put(variant, base);
    }

    /** As {@link #base(Block)} for a block item: the base ore's item; any other item is its own. */
    public static Item base(Item item) {
        if (!(item instanceof BlockItem bi)) return item;
        Block b = base(bi.getBlock());
        Item out = b == bi.getBlock() ? item : b.asItem();
        return out == Items.AIR ? item : out;
    }

    private static synchronized Map<Block, Block> resolve() {
        if (bases != null) return bases;
        Map<Block, Block> out = new HashMap<>();
        if (ModList.get() != null && ModList.get().isLoaded(MODID)) {
            try {
                Class<?> content = Class.forName("com.chillpavz.seamlessores.content.SeamlessOresContent");
                Method variantOf = content.getMethod("variantOf", Block.class);
                Method sourceBlock = Class.forName("com.chillpavz.seamlessores.content.OreVariant").getMethod("sourceBlock");
                for (Block b : BuiltInRegistries.BLOCK) {
                    if (!MODID.equals(BuiltInRegistries.BLOCK.getKey(b).getNamespace())) continue;
                    Object variant = variantOf.invoke(null, b);
                    Object src = variant == null ? null : sourceBlock.invoke(variant);
                    if (src instanceof Block base && base != b && !base.defaultBlockState().isAir()) out.put(b, base);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                ExileCore.LOGGER.warn("Seamless Ores: could not read its variants' base ores ({}); variants keep their own ids", ex.toString());
            }
            ExileCore.LOGGER.info("Seamless Ores: {} variants read as their base ore", out.size());
        }
        bases = Map.copyOf(out);
        return bases;
    }

    /** A variant's own block item, dropped by silk touch or a machine, becomes the base ore's. Late, after the perks. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(BlockDropsEvent e) {
        if (!MODID.equals(BuiltInRegistries.BLOCK.getKey(e.getState().getBlock()).getNamespace())) return;
        for (ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            Item base = base(stack.getItem());
            if (base != stack.getItem()) drop.setItem(new ItemStack(base, stack.getCount()));
        }
    }
}
