package com.cybersicilian.exile_frontier.dissonance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A sour chasm's one piece ({@link SourChasmStructure}). Every chunk it touches redraws the whole shape from the seed
 * ({@link ChasmShape}) and carves only its own columns: the slot, then the arteries and their chambers, then the lining
 * on every face that now looks into the hollow, by the colour ramp (Ian, 2026-12-12: "amethyst to blood ruby to
 * whatever we're theming for Minetorio's biters"):
 * <ul>
 *   <li>the upper third: sour stone, studded with shardglass clusters (the Dissonance's amethyst);</li>
 *   <li>down to the floor: sour vein, blood ruby, lit by vein bulbs;</li>
 *   <li>along the arteries: vein giving way to hive crust;</li>
 *   <li>the brood chambers: hive crust, packed mud and old bone, the biters' own ground.</li>
 * </ul>
 * Water and lava are never let in: a hollow block beside a fluid is lined instead of cut.
 *
 * <p><b>It goes on down</b> (Ian, 2026-12-14: the chasms "don't connect to lower levels"). The shape is drawn from the
 * seed alone, so by itself it met a cave only by luck. Once a chunk's share is carved, {@link #throats} looks at the
 * ground that is really there and bores a {@link SourThroat} to the nearest cave from five points along the chasm's
 * floor, from every thirty blocks of artery and from each brood chamber, so the chasm, its arteries and the caves
 * under and beside them are one system a player can walk.
 *
 * <p>The chambers are where the biters come from ({@link Brood}; Ian, 2026-12-12: "it is from the dissonance the
 * biters should originate"): a nest of MineTorio's biter spawners in every chamber past the Wake, so the Dissonance's
 * own chasms are the first place a player meets biters, deep underground and by choice (acts are soft gates); the
 * nests' creep and MineTorio's own spread still keep 3,000 blocks from spawn, so these broods hold their ground until
 * the Frontier. From the Outlands (7,800, Act 7) a burrow's mouth lies in the chamber floor besides, down into the
 * hive, the biter world (docs/globe.md § Burrows). Inside the Wake the chambers are sealed and empty.
 */
public final class SourChasmPiece extends StructurePiece {
    /** What waits in the brood chambers, by how far out the chasm lies. */
    enum Brood {
        SEALED, NEST, BURROW;

        static Brood at(int x, int z) {
            double r = Math.sqrt((double) x * x + (double) z * z);
            return r >= OUTLANDS ? BURROW : r >= WAKE ? NEST : SEALED;
        }
    }

    /** Ring edges from the Sunken Foundry (rings/overworld.json): past the Wake the broods have hatched; the Outlands' burrows. */
    static final int WAKE = 1200, OUTLANDS = 7800;
    private static final ResourceLocation SPAWNER = ResourceLocation.parse("minetorio:biter_spawner");
    private static final ResourceLocation BURROW_MOUTH = ResourceLocation.parse("exile_wilderness:burrow");

    private final long seed;
    private final BlockPos origin;
    private final int minY;
    private final Brood brood;
    private ChasmShape shape;

    SourChasmPiece(long seed, BlockPos origin, int minY, ChasmShape shape) {
        super(SourChasms.PIECE.get(), 0, box(shape));
        this.seed = seed;
        this.origin = origin;
        this.minY = minY;
        this.brood = Brood.at(origin.getX(), origin.getZ());
        this.shape = shape;
    }

    public SourChasmPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(SourChasms.PIECE.get(), tag);
        this.seed = tag.getLong("seed");
        this.origin = new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z"));
        this.minY = tag.getInt("min_y");
        this.brood = Brood.values()[Mth.clamp(tag.getInt("brood"), 0, Brood.values().length - 1)];
    }

    private static BoundingBox box(ChasmShape shape) {
        int[] b = shape.bounds();
        return new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    private ChasmShape shape() {
        if (shape == null) shape = new ChasmShape(seed, origin.getX(), origin.getY(), origin.getZ(), minY);
        return shape;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("seed", seed);
        tag.putInt("x", origin.getX());
        tag.putInt("y", origin.getY());
        tag.putInt("z", origin.getZ());
        tag.putInt("min_y", minY);
        tag.putInt("brood", brood.ordinal());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        ChasmShape s = shape();
        int x0 = Math.max(chunkBox.minX(), boundingBox.minX()), x1 = Math.min(chunkBox.maxX(), boundingBox.maxX());
        int z0 = Math.max(chunkBox.minZ(), boundingBox.minZ()), z1 = Math.min(chunkBox.maxZ(), boundingBox.maxZ());
        if (x0 > x1 || z0 > z1) return;
        boolean chasm = s.chasmNear(x0, z0, x1, z1);
        List<double[]> spheres = s.near(x0, z0, x1, z1);
        if (!chasm && spheres.isEmpty()) return;
        int yLow = chasm ? s.floorY - 2 : Integer.MAX_VALUE, yHigh = chasm ? s.surface + 4 : Integer.MIN_VALUE;
        for (double[] q : spheres) {
            yLow = Math.min(yLow, Mth.floor(q[1] - q[3]) - 2);
            yHigh = Math.max(yHigh, Mth.ceil(q[1] + q[3]) + 2);
        }
        yLow = Math.max(yLow, minY + 1);
        Map<Long, Integer> tops = new HashMap<>();
        Hollow in = (x, y, z) -> (chasm && s.inChasm(x, y, z, tops.computeIfAbsent(BlockPos.asLong(x, 0, z),
                k -> level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z)))) || ChasmShape.inSpheres(spheres, x, y, z);

        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        // Carve.
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = yLow; y <= yHigh; y++) {
                    if (!in.at(x, y, z)) continue;
                    p.set(x, y, z);
                    BlockState here = level.getBlockState(p);
                    if (here.is(Blocks.BEDROCK) || here.hasBlockEntity()) continue;
                    if (!here.getFluidState().isEmpty() || touchesFluid(level, p, q)) {
                        if (!here.getFluidState().isEmpty()) continue;
                        level.setBlock(p, lining(s, spheres, x, y, z), 2);
                        continue;
                    }
                    if (!here.isAir()) level.setBlock(p, air, 2);
                }
            }
        }
        // Line every face that now looks into the hollow, and dress it.
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = yLow; y <= yHigh; y++) {
                    if (in.at(x, y, z)) continue;
                    Direction open = null;
                    for (Direction d : Direction.values()) {
                        if (in.at(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ())) {
                            open = d;
                            break;
                        }
                    }
                    if (open == null) continue;
                    p.set(x, y, z);
                    BlockState here = level.getBlockState(p);
                    if (!here.isSolid() || here.hasBlockEntity() || here.is(Blocks.BEDROCK)) continue;
                    level.setBlock(p, lining(s, spheres, x, y, z), 2);
                    dress(level, s, spheres, p, open, chunkBox);
                }
            }
        }
        broods(level, s, chunkBox);
        throats(level, s, spheres, in, chunkBox);
    }

    /**
     * Joins this chunk's share of the chasm to the caves round it: from the floor of the slot, from along the
     * arteries and from the chambers. Each throat keeps to this chunk's columns.
     */
    private void throats(WorldGenLevel level, ChasmShape s, List<double[]> spheres, Hollow in, BoundingBox chunkBox) {
        BoundingBox box = new BoundingBox(chunkBox.minX(), minY + 1, chunkBox.minZ(), chunkBox.maxX(), s.surface,
                chunkBox.maxZ());
        SourThroat.Lining lin = (x, y, z, down) -> lining(s, spheres, x, y, z);
        SourThroat.Own own = in::at;
        for (int k = -2; k <= 2; k++) {
            double t = s.halfLength * 0.3 * k, side = s.sideAt(t, 1);
            int x = Mth.floor(s.cx + s.ax * t + s.nx * side), z = Mth.floor(s.cz + s.az * t + s.nz * side);
            if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) continue;
            int y = s.surface - (int) s.depthAt(t) + 1;
            SourThroat.open(level, box, x, y, z, -2, 44, seed ^ (k * 0x9E3779B97F4A7C15L), own, lin);
        }
        int a = 0;
        for (ChasmShape.Artery artery : s.arteries) {
            a++;
            double[][] nodes = artery.nodes();
            for (int i = 10; i < nodes.length; i += 20) {  // nodes are 1.5 blocks apart: one try every thirty blocks
                int x = Mth.floor(nodes[i][0]), z = Mth.floor(nodes[i][2]);
                if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) continue;
                SourThroat.open(level, box, x, Mth.floor(nodes[i][1] - nodes[i][3]) + 1, z, 5, 22,
                        seed ^ (a * 31L + i) * 0x2545F4914F6CDD1DL, own, lin);
            }
            if (brood == Brood.BURROW) continue;  // the chamber floor is the entrance to the hive
            int x = Mth.floor(artery.chamberX()), z = Mth.floor(artery.chamberZ());
            if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) continue;
            SourThroat.open(level, box, x, Mth.floor(artery.chamberY() - artery.chamberRadius() / 1.5) + 1, z, 5, 30,
                    seed ^ a * 0x632BE59BD9B4E019L, own, lin);
        }
    }

    @FunctionalInterface
    private interface Hollow {
        boolean at(int x, int y, int z);
    }

    private static boolean touchesFluid(WorldGenLevel level, BlockPos at, BlockPos.MutableBlockPos q) {
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue;
            if (!level.getFluidState(q.setWithOffset(at, d)).isEmpty()) return true;
        }
        return false;
    }

    private RandomSource rng(int x, int y, int z) {
        return RandomSource.create(Mth.getSeed(x, y, z) ^ seed);
    }

    /** The lining at this block, by its place on the ramp. */
    private BlockState lining(ChasmShape s, List<double[]> spheres, int x, int y, int z) {
        double share = s.depthShare(spheres, x, y, z);
        RandomSource r = rng(x, y, z);
        BlockState stone = SourGround.SOUR_STONE.get().defaultBlockState();
        BlockState vein = SourVeins.SOUR_VEIN.get().defaultBlockState();
        BlockState crust = SourVeins.HIVE_CRUST.get().defaultBlockState();
        if (share < 0.18) return stone;
        if (share < 0.55) return r.nextDouble() < (share - 0.18) / 0.37 ? vein : stone;  // amethyst bleeding into ruby
        if (share <= 1.0) return vein;
        if (share < ChasmShape.CHAMBER_SHARE - 0.15) {                                  // ruby giving way to the hive
            double hive = (share - 1.0) / (ChasmShape.CHAMBER_SHARE - 1.15);
            return r.nextDouble() < hive ? crust : vein;
        }
        int roll = r.nextInt(12);
        if (roll == 0) return Blocks.BONE_BLOCK.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.values()[r.nextInt(3)]);
        if (roll < 4) return Blocks.PACKED_MUD.defaultBlockState();
        return crust;
    }

    /** What grows on a fresh face: shardglass high up, vein bulbs from the blood ruby down. */
    private void dress(WorldGenLevel level, ChasmShape s, List<double[]> spheres, BlockPos.MutableBlockPos wall,
                       Direction open, BoundingBox chunkBox) {
        int x = wall.getX(), y = wall.getY(), z = wall.getZ();
        double share = s.depthShare(spheres, x, y, z);
        RandomSource r = rng(x, y + 7, z);
        if (share < 0.4) {
            if (r.nextInt(16) == 0) {
                BlockPos at = wall.relative(open);
                if (chunkBox.isInside(at)) ShardglassSpireFeature.cluster(level, at, open);
            }
        } else if (share < ChasmShape.CHAMBER_SHARE - 0.1 && r.nextInt(share > 1 ? 22 : 34) == 0) {
            level.setBlock(wall, SourVeins.VEIN_BULB.get().defaultBlockState(), 2);
        }
    }

    /** The brood chambers whose middle column is in this chunk get what their ring gives them. */
    private void broods(WorldGenLevel level, ChasmShape s, BoundingBox chunkBox) {
        if (brood == Brood.SEALED) return;
        Optional<Block> spawner = BuiltInRegistries.BLOCK.getOptional(SPAWNER);
        Optional<Block> mouth = BuiltInRegistries.BLOCK.getOptional(BURROW_MOUTH);
        for (ChasmShape.Artery a : s.arteries) {
            int cx = Mth.floor(a.chamberX()), cz = Mth.floor(a.chamberZ());
            if (cx < chunkBox.minX() || cx > chunkBox.maxX() || cz < chunkBox.minZ() || cz > chunkBox.maxZ()) continue;
            int floor = floor(level, cx, Mth.floor(a.chamberY()), cz);
            if (floor == Integer.MIN_VALUE) continue;
            RandomSource r = rng(cx, floor, cz);
            if (spawner.isPresent()) {
                int count = 2 + r.nextInt(2);
                double start = r.nextDouble() * Mth.TWO_PI;
                for (int i = 0; i < count; i++) {
                    double angle = start + i * Mth.TWO_PI / count;
                    int sx = cx + (int) Math.round(Math.cos(angle) * 3), sz = cz + (int) Math.round(Math.sin(angle) * 3);
                    if (!chunkBox.isInside(new BlockPos(sx, floor, sz))) continue;
                    int f = floor(level, sx, floor + 2, sz);
                    if (f != Integer.MIN_VALUE) level.setBlock(new BlockPos(sx, f + 1, sz), spawner.get().defaultBlockState(), 2);
                }
            }
            if (brood == Brood.BURROW && mouth.isPresent()) {
                // A 3x3 mouth in the chamber floor over packed mud: drop onto it and you come out in the hive.
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos at = new BlockPos(cx + dx, floor, cz + dz);
                        if (!chunkBox.isInside(at)) continue;
                        level.setBlock(at, mouth.get().defaultBlockState(), 2);
                        level.setBlock(at.below(), Blocks.PACKED_MUD.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    /** The highest solid block at or under {@code fromY} in this column, within twelve blocks; MIN_VALUE if none. */
    private static int floor(WorldGenLevel level, int x, int fromY, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, fromY, z);
        for (int i = 0; i < 12; i++, p.move(Direction.DOWN)) {
            if (level.getBlockState(p).isSolid()) return p.getY();
        }
        return Integer.MIN_VALUE;
    }
}
