package com.cybersicilian.exile_core.pollution;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The nests a radar has found in one dimension, shared by everyone in it as on a Factorio force's map, so the atlas can
 * show them (#2105). A radar pulse ({@link NestRadar}) charts every nest within its reach and drops the charted ones
 * there that are gone. Saved with the level ({@code data/exile_core_nest_chart.dat}): block position to the nest's block.
 */
public final class NestChart extends SavedData {
    private static final String NAME = "exile_core_nest_chart";
    private static final Factory<NestChart> FACTORY = new Factory<>(NestChart::new, NestChart::load);

    /** A charted nest: where it stands and what it is. */
    public record Nest(long pos, ResourceLocation block) {
    }

    private final Map<Long, ResourceLocation> nests = new HashMap<>();

    public static NestChart get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /**
     * Charts the column square {@code reach} blocks round ({@code x, z}): {@code found} are the nests standing in its
     * loaded chunks now. A charted nest in an unloaded chunk stays charted.
     */
    public void chart(ServerLevel level, double x, double z, double reach, List<BlockPos> found) {
        Set<Long> standing = new HashSet<>();
        for (BlockPos b : found) standing.add(b.asLong());
        boolean changed = nests.keySet().removeIf(p -> {
            BlockPos b = BlockPos.of(p);
            return Math.abs(b.getX() - x) <= reach && Math.abs(b.getZ() - z) <= reach && level.isLoaded(b) && !standing.contains(p);
        });
        for (BlockPos b : found) {
            if (Math.abs(b.getX() - x) > reach || Math.abs(b.getZ() - z) > reach) continue;
            ResourceLocation block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(b).getBlock());
            changed |= !block.equals(nests.put(b.asLong(), block));
        }
        if (changed) setDirty();
    }

    /** The charted nests with columns inside the block bounds. */
    public List<Nest> within(int x0, int z0, int x1, int z1) {
        List<Nest> out = new ArrayList<>();
        nests.forEach((p, block) -> {
            int x = BlockPos.getX(p), z = BlockPos.getZ(p);
            if (x >= x0 && x <= x1 && z >= z0 && z <= z1) out.add(new Nest(p, block));
        });
        return out;
    }

    private static NestChart load(CompoundTag tag, HolderLookup.Provider registries) {
        NestChart c = new NestChart();
        long[] at = tag.getLongArray("at");
        ListTag blocks = tag.getList("blocks", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(at.length, blocks.size()); i++) {
            ResourceLocation block = ResourceLocation.tryParse(blocks.getString(i));
            if (block != null) c.nests.put(at[i], block);
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] at = new long[nests.size()];
        ListTag blocks = new ListTag();
        int i = 0;
        for (Map.Entry<Long, ResourceLocation> e : nests.entrySet()) {
            at[i++] = e.getKey();
            blocks.add(StringTag.valueOf(e.getValue().toString()));
        }
        tag.putLongArray("at", at);
        tag.put("blocks", blocks);
        return tag;
    }
}
