package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern.Cell;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Remember actual frame parts across unloads. A brace lasts only for the raid it was fitted in. */
final class FrameRepairs {
    private static final TagKey<Item> COPPER = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:nuggets/copper"));
    private static final TagKey<Item> IRON = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:nuggets/iron"));
    private final Map<Long, Block> frame = new HashMap<>();
    private final Set<Long> braces = new HashSet<>();
    private int raid;
    private boolean dirty;

    private static long key(Cell cell) {
        return BlockPos.asLong(cell.dx(), cell.dy(), cell.dz());
    }

    private static boolean iron(Block b) {
        return b == Blocks.IRON_BLOCK || b == Blocks.IRON_BARS;
    }

    private static boolean copper(Block b) {
        var id = BuiltInRegistries.BLOCK.getKey(b);
        return id.getNamespace().equals("minecraft") && (b == Blocks.COPPER_BLOCK
                || id.getPath().endsWith("_copper") || b == Blocks.WAXED_COPPER_BLOCK)
                && b != Blocks.RAW_COPPER_BLOCK;
    }

    void observe(Cell cell, Block block) {
        long id = key(cell);
        if (braces.remove(id)) dirty = true;
        if (iron(block) || copper(block)) {
            if (frame.put(id, block) != block) dirty = true;
        } else if (frame.remove(id) != null) dirty = true;
    }

    boolean fitsPlan(Cell cell, List<BlockMatcher> options) {
        Block original = frame.get(key(cell));
        return original != null && BlockMatcher.anyMatches(options, MultiblockService.info(original.defaultBlockState()));
    }

    boolean fit(Cell cell, ItemStack scrap, int raidId) {
        long id = key(cell);
        Block original = frame.get(id);
        if (original == null || braces.contains(id) || scrap.isEmpty()) return false;
        if (iron(original) ? !scrap.is(Items.IRON_NUGGET) && !scrap.is(IRON) :
                !scrap.is(COPPER) && !BuiltInRegistries.ITEM.getKey(scrap.getItem()).getPath().equals("copper_nugget"))
            return false;
        raid = raidId;
        braces.add(id);
        dirty = true;
        return true;
    }

    BlockState effective(Cell cell, BlockState state) {
        return state.isAir() && !braces.isEmpty() && braces.contains(key(cell))
                ? frame.get(key(cell)).defaultBlockState() : state;
    }

    boolean braced() { return !braces.isEmpty(); }
    void checkRaid(int active) {
        if (raid != active && braced()) {
            braces.clear();
            dirty = true;
        }
    }
    boolean changed() {
        boolean result = dirty;
        dirty = false;
        return result;
    }

    void save(CompoundTag site) {
        var parts = new CompoundTag();
        frame.forEach((pos, block) -> parts.putString(pos.toString(), BuiltInRegistries.BLOCK.getKey(block).toString()));
        site.put("frame", parts);
        if (braced()) {
            site.putInt("braceRaid", raid);
            site.putLongArray("braces", braces.stream().mapToLong(Long::longValue).toArray());
        }
    }

    void load(CompoundTag site) {
        frame.clear();
        braces.clear();
        dirty = false;
        var parts = site.getCompound("frame");
        for (String pos : parts.getAllKeys()) {
            var id = ResourceLocation.tryParse(parts.getString(pos));
            if (id == null) continue;
            Block block = BuiltInRegistries.BLOCK.get(id);
            if (iron(block) || copper(block)) {
                try { frame.put(Long.parseLong(pos), block); }
                catch (NumberFormatException ignored) { /* Skip damaged offsets. */ }
            }
        }
        raid = site.getInt("braceRaid");
        for (long pos : site.getLongArray("braces")) if (frame.containsKey(pos)) braces.add(pos);
    }
}
