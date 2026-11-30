package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FluidState;

/**
 * Warm springs warm the air round them (#786): a spot within {@link #REACH} blocks of still water lying on a
 * {@link #BED} block (the calcite pools of Exile Wilderness's warm spring microbiome, #503) reads at least
 * {@link #FLOOR_C} outdoors, so a camp or a crop beside one gets through the winter. Only cold spots look, the answer
 * is kept per 4-block cell for {@link RoomClimates#REFRESH_TICKS}, and unloaded chunks are never read.
 */
public final class WarmSprings {
    /** What a warm spring's pool lies on. */
    public static final TagKey<Block> BED = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "warm_spring_bed"));
    /** The warmest a spring makes the air: the middle of the warm band ({@code RoomClimate.Warmth.WARM}). */
    public static final double FLOOR_C = 15.0;
    /** How far the warmth reaches, sideways; up and down it reaches {@link #REACH_Y}. */
    public static final int REACH = 6, REACH_Y = 3;

    private static final int CACHE_CELLS = 1024;
    private record Cell(ResourceKey<Level> dim, long cell) {}
    private record Seen(boolean warm, long at) {}
    private static final Map<Cell, Seen> SEEN = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Cell, Seen> eldest) { return size() > CACHE_CELLS; }
    };

    private WarmSprings() {}

    /** The outdoor temperature at {@code pos} with any warm spring's warmth: {@code celsius}, raised to the floor. */
    public static double warm(Level level, BlockPos pos, double celsius) {
        return celsius < FLOOR_C && near(level, pos) ? FLOOR_C : celsius;
    }

    /** Whether a warm spring's pool lies within reach of {@code pos} (cached per 4-block cell). */
    public static synchronized boolean near(Level level, BlockPos pos) {
        Cell cell = new Cell(level.dimension(), BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2));
        long now = level.getGameTime();
        Seen s = SEEN.get(cell);
        if (s == null || now - s.at() >= RoomClimates.REFRESH_TICKS || now < s.at()) {
            s = new Seen(scan(level, pos), now);
            SEEN.put(cell, s);
        }
        return s.warm();
    }

    /** Forgets every cached answer (a GameTest builds and removes springs within one refresh). */
    static synchronized void forget() { SEEN.clear(); }

    private static boolean scan(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = pos.getX() - REACH; x <= pos.getX() + REACH; x++) {
            for (int z = pos.getZ() - REACH; z <= pos.getZ() + REACH; z++) {
                if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) continue;
                for (int y = pos.getY() - REACH_Y; y <= pos.getY() + REACH_Y; y++) {
                    FluidState fluid = level.getFluidState(p.set(x, y, z));
                    if (fluid.is(FluidTags.WATER) && fluid.isSource() && level.getBlockState(p.move(0, -1, 0)).is(BED)) return true;
                }
            }
        }
        return false;
    }
}
