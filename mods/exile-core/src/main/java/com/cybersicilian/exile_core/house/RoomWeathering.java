package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.DampExposure;
import com.cybersicilian.exile.rules.DampExposure.Material;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomExposure;
import com.cybersicilian.exile.rules.ThermalExposure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.Paints;
import com.google.common.collect.BiMap;
import com.google.common.collect.ImmutableBiMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
import net.neoforged.neoforge.attachment.AttachmentType;

/** Only material touching room air. Never dig behind a wall, replace a container, or drain a waterlogged block. */
public final class RoomWeathering {
    private static final TagKey<Block> RESISTANT = tag("damp_resistant");
    private static final TagKey<Block> ROTTEN = tag("rotten");
    private static final TagKey<Block> BED = tag("mushroom_beds");
    static final int MAX_CHANGES = 8;
    private static final TagKey<Block> BALES = tag("compostable_bales");
    private static final TagKey<Block> GATES = tag("timber_gates");
    private static final ResourceLocation COMPOST = ResourceLocation.parse("farmersdelight:organic_compost");
    private static BiFunction<Material, Block, Block> ageing = (material, block) -> null;

    /** Optional integrations supply their own shape-preserving families, including new stages. */
    public static void installWeathering(BiFunction<Material, Block, Block> stages) { ageing = stages; }

    private static final BiMap<Block, Block> MOSS =
            ImmutableBiMap.<Block, Block>builder()
                    .put(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE)
                    .put(Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS)
                    .put(Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB)
                    .put(Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL)
                    .put(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS)
                    .put(Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS)
                    .put(Blocks.STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_SLAB)
                    .put(Blocks.STONE_BRICK_WALL, Blocks.MOSSY_STONE_BRICK_WALL)
                    .build();

    static Block stage(Material material, Block block) {
        Block modded = ageing.apply(material, block);
        if (modded != null) return modded;
        return switch (material) {
            case MASONRY -> MOSS.get(block);
            case MOSS -> MOSS.inverse().get(block);
            default -> null;
        };
    }

    private RoomWeathering() {}

    static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "room/" + name));
    }

    static boolean timber(BlockState s) {
        return !s.hasBlockEntity() && !s.is(RESISTANT) && (s.is(ROTTEN) || s.is(BlockTags.LOGS_THAT_BURN)
                || s.is(BlockTags.WOODEN_FENCES) || s.is(GATES) || s.is(BlockTags.WOODEN_TRAPDOORS)
                || s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS));
    }

    /** The pack's existing rotten family. In a Core-only world without Spawn, leave sound timber intact. */
    static Block rotten(BlockState s) {
        String shape = s.is(BlockTags.WOODEN_STAIRS) ? "stairs" : s.is(BlockTags.WOODEN_SLABS) ? "slab"
                : s.is(BlockTags.WOODEN_FENCES) ? "fence" : s.is(GATES) ? "fence_gate"
                : s.is(BlockTags.WOODEN_TRAPDOORS) ? "trapdoor" : s.is(BlockTags.PLANKS) ? "planks"
                : BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("_wood") ? "wood" : "log";
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("spawn", "rotten_" + shape));
    }

    /** Also called from the chunk write hook. Rebuilding in the same place starts with fresh material. */
    public static void clear(LevelChunk chunk, BlockPos pos) {
        clearDamp(chunk, pos);
        var dry = chunk.getExistingDataOrNull(ExileAttachments.DRY_EXPOSURE.get());
        if (dry != null && dry.remove(pos.asLong()) != 0) chunk.setUnsaved(true);
        var fuel = chunk.getExistingDataOrNull(ExileAttachments.DRY_FUEL.get());
        if (fuel != null) fuel.remove(pos.asLong());
        var thermal = chunk.getExistingDataOrNull(ExileAttachments.THERMAL_EXPOSURE.get());
        if (thermal != null) thermal.remove(pos.asLong());
    }

    static void clearDamp(LevelChunk chunk, BlockPos pos) {
        var ages = chunk.getExistingDataOrNull(ExileAttachments.DAMP_EXPOSURE.get());
        if (ages != null && ages.remove(pos.asLong()) != 0) chunk.setUnsaved(true);
    }

    static void apply(ServerLevel level, RoomScan.Room room, Set<BlockPos> shell, long now, RoomExposure exposure) {
        if (exposure.frozen()) return;
        int changed = 0;
        for (BlockPos at : shell) {
            if (weather(level, at, now, exposure) && ++changed >= MAX_CHANGES) break;
        }
        if (exposure.mushroomGrowth()) spread(level, room.interior());
    }

    static boolean weather(ServerLevel level, BlockPos at, long now) {
        return weather(level, at, now, new RoomExposure(ThermalExposure.NONE, RoomExposure.Moisture.DAMP));
    }

    static boolean weather(ServerLevel level, BlockPos at, long now, RoomExposure exposure) {
        BlockState s = level.getBlockState(at);
        if (s.isAir() || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || s.is(RESISTANT)) return false;
        Material material;
        Block target;
        if (s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT)) {
            material = Material.DIRT;
            target = Blocks.MUD;
        } else if (s.is(Blocks.GRAVEL)) {
            material = Material.GRAVEL;
            target = Blocks.CLAY;
        } else if (timber(s)) {
            if (Paint.sealed(Paints.get(level, at)) || com.cybersicilian.exile_core.skills.LoggingPerks.shelteredByWindbreak(level, at)) return false;
            material = s.is(ROTTEN) ? Material.ROT : Material.TIMBER;
            target = material == Material.ROT ? Blocks.AIR : rotten(s);
        } else if (s.is(BALES)) {
            material = Material.STRAW;
            target = BuiltInRegistries.BLOCK.get(COMPOST);
        } else if (s.getBlock() instanceof WeatheringCopper copper) {
            material = Material.COPPER;
            target = copper.getNext(s).map(BlockState::getBlock).orElse(null);
        } else if ((target = stage(Material.MASONRY, s.getBlock())) != null) {
            material = Material.MASONRY;
        } else if ((target = ageing.apply(Material.IRON, s.getBlock())) != null) {
            material = Material.IRON;
        } else if ((target = ageing.apply(Material.THATCH, s.getBlock())) != null) {
            material = Material.THATCH;
        } else return false;
        return advance(level, at, s, material, target, now, exposure, ExileAttachments.DAMP_EXPOSURE.get());
    }

    static boolean advance(ServerLevel level, BlockPos at, BlockState s, Material material, Block target, long now,
            RoomExposure exposure, AttachmentType<Long2LongOpenHashMap> clock) {
        if (target == null || target == s.getBlock() || target == Blocks.AIR && material != Material.ROT) return false;

        int progress = exposure.progress(material);
        if (progress == 0) return false;
        LevelChunk chunk = level.getChunkAt(at);
        var ages = chunk.getData(clock);
        long key = at.asLong();
        long previous = ages.get(key);
        long next = DampExposure.sample(previous, now, progress);
        if (next == previous) return false;
        ages.put(key, next);
        chunk.setUnsaved(true);
        if (DampExposure.minutes(next) < material.minutes(key)) return false;
        BlockState result = target.withPropertiesOf(s);
        if (result.hasBlockEntity() || !result.canSurvive(level, at)) return false;
        return level.setBlockAndUpdate(at, result);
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
