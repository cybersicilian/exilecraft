package com.cybersicilian.exile_wilderness.world.island;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.material.Fluids;

/**
 * A floating island's one piece. Every chunk it touches draws its own columns of the island from the saved plan
 * ({@link IslandShape} decides every block): the top block, the soil, the rock in its bands down to the underside;
 * a lake's water and bed and its stream, whose lip gets a fluid tick so the water pours over the rim once the chunk is
 * live; on an overgrown island, vines down the rim, hanging roots under the soil and glow berries under the rock;
 * starmoss in clumps under the rock and updrafts off the windward rim on every island (docs/sky-life.md). Then
 * the islets and the aerie. The biome's own decoration runs afterwards, so the island's plants and trees are those of
 * the biome it floats in (the overworld's, or the Welkin's sky isle).
 */
public final class SkyIslandPiece extends StructurePiece implements com.cybersicilian.exile_core.world.gen.HouseholdSite {
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState ROOTED = Blocks.ROOTED_DIRT.defaultBlockState();
    private static final BlockState ROOTS = Blocks.HANGING_ROOTS.defaultBlockState();
    private static final Direction[] SIDES = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};
    private static final java.util.function.Supplier<BlockState> STARMOSS =
            () -> com.cybersicilian.exile_wilderness.block.sky.SkyBlocks.STARMOSS.get().defaultBlockState();
    private static final java.util.function.Supplier<BlockState> UPDRAFT =
            () -> com.cybersicilian.exile_wilderness.block.sky.SkyBlocks.UPDRAFT.get().defaultBlockState();

    final IslandPlan plan;

    SkyIslandPiece(IslandPlan plan) {
        super(SkyIslands.PIECE.get(), 0, plan.box());
        this.plan = plan;
    }

    public SkyIslandPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SkyIslands.PIECE.get(), tag);
        this.plan = IslandPlan.load(tag.getCompound("plan"));
    }

    /** An Aviari loft is lived in (#3623): a pair of Aviari, standing on its nest floor beside the chest. */
    @Override
    public java.util.Optional<Household> household() {
        if (plan.hut() == null || plan.hut().kind() != IslandBuilding.AVIARI_LOFT) return java.util.Optional.empty();
        BlockPos floor = plan.origin().offset(plan.hut().dx(), plan.shape().padTop() + AviariBuildings.LOFT_FLOOR + 1, plan.hut().dz());
        return java.util.Optional.of(new Household(floor.east(), "aerieborn", 2));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.put("plan", plan.save());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        IslandShape shape = plan.shape();
        draw(level, chunkBox, shape, plan.origin());
        for (IslandPlan.Islet islet : plan.islets()) {
            draw(level, chunkBox, plan.isletShape(islet), plan.origin().offset(islet.dx(), islet.dy(), islet.dz()));
            if (islet.bridge()) {
                IsletBridge.draw(level, chunkBox, plan, shape, islet);
            }
        }
        if (plan.hut() != null) {
            IslandBuilding.place(level, generator, chunkBox, plan, shape);
        }
    }

    /** One island's (or islet's) columns that fall in this chunk, and the vines on the open columns round it. */
    private void draw(WorldGenLevel level, BoundingBox box, IslandShape shape, BlockPos c) {
        int e = shape.extent();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), c.getX() - e); x <= Math.min(box.maxX(), c.getX() + e); x++) {
            for (int z = Math.max(box.minZ(), c.getZ() - e); z <= Math.min(box.maxZ(), c.getZ() + e); z++) {
                int dx = x - c.getX();
                int dz = z - c.getZ();
                if (shape.inside(dx, dz)) {
                    column(level, box, shape, c, dx, dz, at);
                } else {
                    if (plan.palette().overgrown()) {
                        vine(level, box, shape, c, dx, dz, at);
                    }
                    if (shape.updraft(dx, dz)) {
                        updraft(level, box, shape, c, dx, dz, at);
                    }
                }
            }
        }
    }

    private void column(WorldGenLevel level, BoundingBox box, IslandShape shape, BlockPos c, int dx, int dz,
                        BlockPos.MutableBlockPos at) {
        IslandSpec.Palette p = plan.palette();
        int water = shape.water(dx, dz);
        int top = shape.top(dx, dz);
        int below = Math.max(shape.bottom(dx, dz), water + 2);
        int rock = top - 1 - shape.soil(dx, dz); // soil above this, rock from here down
        for (int dy = -below; dy <= top; dy++) {
            BlockState s;
            if (water > 0 && dy > -water) {
                s = WATER;
            } else if (water > 0 && dy == -water) {
                s = plan.bed();
            } else if (dy == top) {
                s = p.top();
            } else if (dy > rock) {
                s = dy == -below && p.overgrown() ? ROOTED : p.filler();
            } else {
                s = p.rock(shape.stratum(dx, dy, dz));
            }
            put(level, box, at.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz), s);
        }
        if (water > 0 && shape.lip(dx, dz) && box.isInside(at.set(c.getX() + dx, c.getY(), c.getZ() + dz))) {
            level.scheduleTick(at.immutable(), Fluids.WATER, 0);
        }
        if (water == 0 && !p.wild().isEmpty()) {
            int kind = shape.wild(dx, dz, p.wild().size());
            at.set(c.getX() + dx, c.getY() + top + 1, c.getZ() + dz);
            if (kind >= 0 && box.isInside(at) && level.getBlockState(at).isAir() && p.wild().get(kind).canSurvive(level, at)) {
                BlockState plant = p.wild().get(kind);
                if (plant.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)) {
                    // A plant that leans (kitegrass) leans along the island's long axis.
                    plant = plant.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, shape.lean());
                }
                level.setBlock(at, plant, 2);
            }
        }
        int under = c.getY() - below - 1;
        boolean hasStarmoss = -below <= rock && shape.glowVine(dx, dz) == 0 && shape.starmoss(dx, dz);
        if (hasStarmoss) {
            put(level, box, at.set(c.getX() + dx, under, c.getZ() + dz), STARMOSS.get());
        }
        if (-below > rock) {
            if (shape.roots(dx, dz) && (p.overgrown() || shape.hash(dx, dz, 32) < 0.45)) {
                put(level, box, at.set(c.getX() + dx, under, c.getZ() + dz), ROOTS);
            }
            return;
        }
        if (!p.overgrown()) {
            return;
        }
        int length = shape.glowVine(dx, dz);
        if (length > 0) {
            for (int i = 0; i < length; i++) {
                boolean berries = shape.hash(dx * 31 + i, dz, 22) < 0.35;
                BlockState s = i == length - 1
                        ? Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.AGE_25, 25)
                                .setValue(BlockStateProperties.BERRIES, berries)
                        : Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(BlockStateProperties.BERRIES, berries);
                put(level, box, at.set(c.getX() + dx, under - i, c.getZ() + dz), s);
            }
            return;
        }
        if (!hasStarmoss) {
            int tendril = shape.rootTendril(dx, dz);
            for (int i = 0; i < tendril; i++) {
                BlockState s = i == tendril - 1 ? ROOTS : Blocks.MANGROVE_ROOTS.defaultBlockState();
                put(level, box, at.set(c.getX() + dx, under - i, c.getZ() + dz), s);
            }
        }
    }

    /**
     * A vine down the rim from an open column beside it, clinging to every side of the island that stands at its
     * height; it starts at the lowest top beside it and stops where no side is left to hold it.
     */
    private void vine(WorldGenLevel level, BoundingBox box, IslandShape shape, BlockPos c, int dx, int dz,
                      BlockPos.MutableBlockPos at) {
        int length = shape.vine(dx, dz);
        if (length == 0) {
            return;
        }
        int start = Integer.MAX_VALUE;
        for (Direction d : SIDES) {
            int nx = dx + d.getStepX();
            int nz = dz + d.getStepZ();
            if (shape.inside(nx, nz) && shape.water(nx, nz) == 0) {
                start = Math.min(start, shape.top(nx, nz));
            }
        }
        if (start == Integer.MAX_VALUE) {
            return;
        }
        for (int dy = start; dy > start - length; dy--) {
            BlockState vine = Blocks.VINE.defaultBlockState();
            boolean held = false;
            for (Direction d : SIDES) {
                int nx = dx + d.getStepX();
                int nz = dz + d.getStepZ();
                if (shape.inside(nx, nz) && shape.water(nx, nz) == 0 && dy <= shape.top(nx, nz)
                        && dy >= -shape.bottom(nx, nz)) {
                    vine = vine.setValue(VineBlock.getPropertyForFace(d), true);
                    held = true;
                }
            }
            if (!held) {
                return;
            }
            at.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
            if (box.isInside(at) && level.getBlockState(at).isAir()) {
                level.setBlock(at, vine, 2);
            }
        }
    }

    /**
     * Rising air off the windward rim (docs/sky-life.md): an updraft at the underside's level beside the rim and one
     * at the top's, where the air is open, so a glider under the island or over it is lifted.
     */
    private void updraft(WorldGenLevel level, BoundingBox box, IslandShape shape, BlockPos c, int dx, int dz,
                         BlockPos.MutableBlockPos at) {
        int top = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        for (Direction d : SIDES) {
            int nx = dx + d.getStepX();
            int nz = dz + d.getStepZ();
            if (shape.inside(nx, nz)) {
                top = Math.max(top, shape.top(nx, nz));
                bottom = Math.max(bottom, -shape.bottom(nx, nz));
            }
        }
        if (top == Integer.MIN_VALUE) {
            return;
        }
        BlockState air = UPDRAFT.get();
        for (int dy : new int[] {bottom, top}) {
            at.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
            if (box.isInside(at) && level.getBlockState(at).isAir()) {
                level.setBlock(at, air, 2);
            }
        }
    }

    private static void put(WorldGenLevel level, BoundingBox box, BlockPos at, BlockState s) {
        if (box.isInside(at)) {
            level.setBlock(at, s, 2);
        }
    }
}
