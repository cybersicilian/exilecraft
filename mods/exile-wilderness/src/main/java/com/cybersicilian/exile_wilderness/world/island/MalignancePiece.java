package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A malignance's hold on one floating island ({@link Malignance}): the island's second piece, laid after the island
 * itself in every chunk it touches. Where the blight takes a column, the island's own top, soil and the first few
 * blocks of its rock become the source's, and the wild plant on it is gone. It only ever swaps the island's own
 * ground blocks, so a building, a chest, an ore or water in the way is left as it stands.
 */
public final class MalignancePiece extends StructurePiece {
    /**
     * Each dweller's kinds, the first whose mod is in the pack: the Blood Courts' own, Ice and Fire's dread dead, and
     * plain dead that the sun does not burn where neither is.
     */
    private static final Map<Haunt.Dweller, List<ResourceLocation>> DWELLERS = Map.of(
            Haunt.Dweller.NONE, List.of(),
            Haunt.Dweller.BATS, ids("vampirism:blinding_bat", "minecraft:bat"),
            Haunt.Dweller.CROWS, ids("alexsmobs:crow"),
            Haunt.Dweller.THRALL, ids("iceandfire:dread_thrall", "minecraft:husk"),
            Haunt.Dweller.GHOUL, ids("iceandfire:dread_ghoul", "minecraft:husk"),
            Haunt.Dweller.GHOST, ids("vampirism:ghost", "iceandfire:ghost"),
            Haunt.Dweller.VAMPIRE, ids("vampirism:vampire"),
            Haunt.Dweller.ELDER, ids("vampirism:advanced_vampire"),
            Haunt.Dweller.KNIGHT, ids("iceandfire:dread_knight", "minecraft:wither_skeleton"));

    final IslandPlan plan;
    final Malignance.Blight blight;

    private static List<ResourceLocation> ids(String... ids) {
        return java.util.Arrays.stream(ids).map(ResourceLocation::parse).toList();
    }

    MalignancePiece(IslandPlan plan, Malignance.Blight blight) {
        super(SkyIslands.MALIGNANCE.get(), 0, plan.box());
        this.plan = plan;
        this.blight = blight;
    }

    public MalignancePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SkyIslands.MALIGNANCE.get(), tag);
        this.plan = IslandPlan.load(tag.getCompound("plan"));
        this.blight = Malignance.Blight.load(tag.getCompound("blight"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.put("plan", plan.save());
        tag.put("blight", blight.save());
    }

    /** The biome a start's island is painted with because a malignance rules it, where the dimension paints it. */
    static Optional<Holder<Biome>> paints(StructureStart start, HolderSet<Biome> painted) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof MalignancePiece m) {
                return m.blight.paints(m.plan.origin(), painted);
            }
        }
        return Optional.empty();
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        boolean ruled = blight.taint().rules(plan.origin().getX(), plan.origin().getZ());
        take(level, generator, chunkBox, plan.shape(), plan.origin(), ruled);
        for (IslandPlan.Islet islet : plan.islets()) {
            take(level, generator, chunkBox, plan.isletShape(islet), plan.origin().offset(islet.dx(), islet.dy(), islet.dz()), ruled);
        }
    }

    /** One island's (or islet's) columns that fall in this chunk and that the blight takes. */
    private void take(WorldGenLevel level, ChunkGenerator generator, BoundingBox box, IslandShape shape, BlockPos c, boolean ruled) {
        Taint taint = blight.taint();
        IslandSpec.Palette own = plan.palette();
        IslandSpec.Palette to = blight.palette();
        int e = shape.extent();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), c.getX() - e); x <= Math.min(box.maxX(), c.getX() + e); x++) {
            for (int z = Math.max(box.minZ(), c.getZ() - e); z <= Math.min(box.maxZ(), c.getZ() + e); z++) {
                int dx = x - c.getX();
                int dz = z - c.getZ();
                if (taint.strength(x, z) <= 0 || !shape.inside(dx, dz) || shape.water(dx, dz) > 0) {
                    continue;
                }
                // Blotches a few blocks across with a ragged edge, the same whichever chunk draws them.
                double blot = 0.7 * shape.noise(dx, dz, 7, 41) + 0.3 * shape.hash(dx, dz, 42);
                if (!taint.takes(x, z, blot)) {
                    continue;
                }
                int top = shape.top(dx, dz);
                int rock = top - 1 - shape.soil(dx, dz);
                int lowest = Math.max(-shape.bottom(dx, dz), rock - taint.seep(x, z));
                for (int dy = top; dy >= lowest; dy--) {
                    at.set(x, c.getY() + dy, z);
                    if (!box.isInside(at)) {
                        continue;
                    }
                    BlockState here = level.getBlockState(at);
                    BlockState turned = turned(here, own, to, shape.stratum(dx, dy, dz));
                    if (turned != null) {
                        level.setBlock(at, turned, 2);
                    }
                }
                at.set(x, c.getY() + top + 1, z);
                if (box.isInside(at)) {
                    BlockState above = level.getBlockState(at);
                    for (BlockState wild : own.wild()) {
                        if (above.is(wild.getBlock())) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                            break;
                        }
                    }
                    haunt(level, generator, box, shape, at, dx, dz, taint.strength(x, z), to, ruled);
                }
            }
        }
    }

    /**
     * What the malignance grows and posts on a column it has taken ({@link Haunt}): laid once, here, from the
     * island's own hashes, so it is the same whichever chunk draws it and nothing is left to tick. Only on the
     * blight's own turf with open air over it, so a building's floor or a lake's bed gets nothing.
     */
    private void haunt(WorldGenLevel level, ChunkGenerator generator, BoundingBox box, IslandShape shape, BlockPos.MutableBlockPos at,
                       int dx, int dz, double strength, IslandSpec.Palette to, boolean ruled) {
        if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(to.top().getBlock())) {
            return;
        }
        int cx = Math.floorDiv(dx, Haunt.CELL), cz = Math.floorDiv(dz, Haunt.CELL);
        int px = cx * Haunt.CELL + (int) (shape.hash(cx, cz, 44) * Haunt.CELL), pz = cz * Haunt.CELL + (int) (shape.hash(cx, cz, 45) * Haunt.CELL);
        if (dx == px && dz == pz) {          // this cell's post
            Haunt.Dweller who = Haunt.dweller(strength, ruled, shape.hash(cx, cz, 46), shape.hash(cx, cz, 47));
            RandomSource own = RandomSource.create(plan.seed() ^ dx * 0x9E3779B97F4A7C15L ^ dz * 0xC2B2AE3D27D4EB4FL);
            Placer post = new Placer(level, generator, box, at.immutable(), Direction.SOUTH);
            for (int i = 0; i < Haunt.count(who); i++) {
                for (ResourceLocation id : DWELLERS.get(who)) {      // the first kind whose mod is in
                    if (post.spawn(id, 0, 0, 0, own) != null) {
                        break;
                    }
                }
            }
            return;
        }
        Haunt.Growth growth = Haunt.growth(strength, shape.noise(dx, dz, 6, 43), shape.hash(dx, dz, 48));
        int turn = (int) (shape.hash(dx, dz, 49) * 4);
        Direction facing = Direction.from2DDataValue(turn);
        switch (growth) {
            case ROOTS -> plant(level, at, Placer.modBlock("vampirism:cursed_roots", Blocks.DEAD_BUSH));
            case ORCHID -> plant(level, at, Placer.modBlock("vampirism:vampire_orchid", Blocks.WITHER_ROSE));
            case DEAD_BUSH -> plant(level, at, Blocks.DEAD_BUSH.defaultBlockState());
            case SNAG -> pile(level, box, at, Placer.modBlock(turn < 2 ? "vampirism:cursed_spruce_log" : "vampirism:dark_spruce_log", Blocks.SPRUCE_LOG),
                    2 + (int) (shape.hash(dx, dz, 50) * 4), null);
            case BONES -> pile(level, box, at, Blocks.BONE_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.values()[turn % 3]), 1,
                    turn < 2 ? Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, (int) (shape.hash(dx, dz, 50) * 16)) : null);
            case GRAVE -> level.setBlock(at, faced(Placer.modBlock("vampirism:tombstone" + (1 + (int) (shape.hash(dx, dz, 50) * 3)), Blocks.COBBLED_DEEPSLATE_WALL), facing), 2);
            case SHRINE -> pile(level, box, at, Placer.modBlock("vampirism:chiseled_dark_stone_bricks", Blocks.CHISELED_DEEPSLATE), 1,
                    Blocks.WITHER_SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, turn * 4));
            // A prisoner hung out on the road in: three blows on the lock and they walk with whoever freed them.
            case GIBBET -> pile(level, box, at, Blocks.DARK_OAK_FENCE.defaultBlockState(), 2, Placer.modBlock("exile_frontier:gibbet", Blocks.IRON_BARS));
            default -> { }
        }
    }

    private static void plant(WorldGenLevel level, BlockPos at, BlockState plant) {
        if (plant.canSurvive(level, at)) {
            level.setBlock(at, plant, 2);
        }
    }

    /** A column of a block with something on its head, as far up as the air and this chunk go. */
    private static void pile(WorldGenLevel level, BoundingBox box, BlockPos at, BlockState block, int high, BlockState head) {
        BlockPos.MutableBlockPos p = at.mutable();
        for (int i = 0; i <= high; i++, p.move(Direction.UP)) {
            if (!box.isInside(p) || !level.getBlockState(p).isAir()) {
                return;
            }
            if (i < high) {
                level.setBlock(p, block, 2);
            } else if (head != null) {
                level.setBlock(p, head, 2);
            }
        }
    }

    private static BlockState faced(BlockState state, Direction to) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, to) : state;
    }

    /** What one of the island's own ground blocks becomes, or null for a block that is not its ground. */
    private static BlockState turned(BlockState here, IslandSpec.Palette own, IslandSpec.Palette to, int stratum) {
        if (here.is(own.top().getBlock())) {
            return to.top();
        }
        if (here.is(own.filler().getBlock()) || here.is(Blocks.ROOTED_DIRT)) {
            return to.filler();
        }
        if (here.is(own.body().getBlock())) {
            return to.rock(stratum);
        }
        for (BlockState s : own.strata()) {
            if (here.is(s.getBlock())) {
                return to.rock(stratum);
            }
        }
        return null;
    }
}
