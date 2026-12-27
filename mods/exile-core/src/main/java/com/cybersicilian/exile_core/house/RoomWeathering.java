package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.DampExposure.Material;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.Paints;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Only material touching room air. Never dig behind a wall, replace a container, or drain a waterlogged block. */
public final class RoomWeathering {
    private static final TagKey<Block> RESISTANT = tag("damp_resistant");
    private static final TagKey<Block> ROTTEN = tag("rotten");
    private static final TagKey<Block> BED = tag("mushroom_beds");
    private static final int MAX_CHANGES = 8;

    private RoomWeathering() {}

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "room/" + name));
    }

    static boolean timber(BlockState s) {
        return !s.hasBlockEntity() && !s.is(RESISTANT) && (s.is(ROTTEN) || s.is(BlockTags.LOGS_THAT_BURN)
                || s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS));
    }

    /** The pack's existing rotten family. In a Core-only world without Spawn, leave sound timber intact. */
    static Block rotten(BlockState s) {
        String shape = s.is(BlockTags.WOODEN_STAIRS) ? "stairs" : s.is(BlockTags.WOODEN_SLABS) ? "slab"
                : s.is(BlockTags.PLANKS) ? "planks"
                : BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("_wood") ? "wood" : "log";
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("spawn", "rotten_" + shape));
    }

    /** Also called from the chunk write hook. Rebuilding in the same place starts with fresh material. */
    public static void clear(LevelChunk chunk, BlockPos pos) {
        var ages = chunk.getExistingDataOrNull(ExileAttachments.DAMP_EXPOSURE.get());
        if (ages != null && ages.remove(pos.asLong()) != 0) chunk.setUnsaved(true);
    }

    static void apply(ServerLevel level, RoomScan.Room room, Set<BlockPos> shell, long now) {
        int changed = 0;
        for (BlockPos at : shell) {
            if (weather(level, at, now) && ++changed >= MAX_CHANGES) break;
        }
        spread(level, room.interior());
    }

    static boolean weather(ServerLevel level, BlockPos at, long now) {
        BlockState s = level.getBlockState(at);
        if (s.hasBlockEntity() || !s.getFluidState().isEmpty()) return false;
        Material material;
        if (s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT)) material = Material.DIRT;
        else if (s.is(Blocks.GRAVEL)) material = Material.GRAVEL;
        else if (timber(s) && !Paint.sealed(Paints.get(level, at))) material = s.is(ROTTEN) ? Material.ROT : Material.TIMBER;
        else return false;

        LevelChunk chunk = level.getChunkAt(at);
        var ages = chunk.getData(ExileAttachments.DAMP_EXPOSURE.get());
        long key = at.asLong();
        long previous = ages.get(key);
        long next = DampExposure.sample(previous, now);
        if (next == previous) return false;
        ages.put(key, next);
        chunk.setUnsaved(true);
        if (DampExposure.minutes(next) < material.minutes(key)) return false;
        Block target = switch (material) {
            case DIRT -> Blocks.MUD;
            case GRAVEL -> Blocks.CLAY;
            case TIMBER -> rotten(s);
            case ROT -> Blocks.AIR;
        };
        if (material == Material.TIMBER && target == Blocks.AIR) return false;
        return level.setBlockAndUpdate(at, target.withPropertiesOf(s));
    }

    /** Reservoir-sample one legal neighbour per room. A harvest leaves the original red or brown cap as seed. */
    static boolean spread(ServerLevel level, Set<Pos> interior) {
        BlockPos target = null;
        BlockState cap = null;
        int choices = 0;
        for (Pos p : interior) {
            BlockPos at = new BlockPos(p.x(), p.y(), p.z());
            BlockState s = level.getBlockState(at);
            if (!s.is(Blocks.RED_MUSHROOM) && !s.is(Blocks.BROWN_MUSHROOM)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = at.relative(d);
                if (!interior.contains(new Pos(n.getX(), n.getY(), n.getZ())) || !level.isEmptyBlock(n)
                        || !level.getBlockState(n.below()).is(BED) || !s.canSurvive(level, n)) continue;
                if (level.random.nextInt(++choices) == 0) {
                    target = n;
                    cap = s;
                }
            }
        }
        return target != null && level.setBlockAndUpdate(target, cap);
    }
}
