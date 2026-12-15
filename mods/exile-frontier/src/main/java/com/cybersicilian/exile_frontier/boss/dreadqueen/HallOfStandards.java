package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

/**
 * The Hall of Standards (docs/bosses/29-dread-queen.md § Summon and arena; #3113): the Dread Queen's ruined keep, as
 * blocks. One pure rule, {@link #at}, says what stands at each place about the <b>seat</b> (the chiselled stone in the
 * middle of the dais, where the Seal of the Seneschal is pressed), so the world's structure piece, a test and an
 * operator's build all lay the same hall, a chunk at a time or whole:
 * <ul>
 *   <li>an oval {@value #HALF_X} by {@value #HALF_Z} blocks either way of the seat (56 by 36), walled two thick in
 *   dread-dark brick and {@value #HEIGHT} high under a roof that has fallen in places;</li>
 *   <li>a flagstone floor, with the riders' track worn round the dais, {@value #TRACK_IN} to {@value #TRACK_OUT} out;</li>
 *   <li>the dais, one step up, the empty throne on it (a back and two arms the Queen's own throne takes the place of
 *   when she is called: {@link #THRONE}), candles round its edge;</li>
 *   <li>six pillars, three by three, in the inner field: the cover from the Charge;</li>
 *   <li>four stable doors on the riders' bearings ({@link DreadCourts#DOORS}), each with its court's colours hung over
 *   it and a stable behind;</li>
 *   <li>the main door at the east end and the treasury behind the throne at the west, where the Seal lies
 *   ({@link #TREASURY}).</li>
 * </ul>
 * Vanilla blocks throughout, so the structure rewrites and the decor motifs see it as they see any template.
 */
public final class HallOfStandards {
    private HallOfStandards() {
    }

    static final int HALF_X = 28, HALF_Z = 18, HEIGHT = 14, WALL = 2;
    static final int TRACK_IN = 11, TRACK_OUT = 17;
    /** How far a stable runs out behind its door, and its half width. */
    static final double STABLE_DEEP = 9.0, STABLE_HALF = 2.0, STABLE_SHELL = 3.3;
    /** The hall's reach about the seat: east-west, north-south, down and up. */
    public static final int REACH_X = HALF_X + 12, REACH_Z = HALF_Z + 12, DOWN = 2, UP = HEIGHT + 1;
    /** The six pillars' middles, about the seat. */
    static final int[][] PILLARS = {{7, 5}, {7, -5}, {-7, 5}, {-7, -5}, {0, 8}, {0, -8}};
    public static final ResourceKey<LootTable> TREASURY = ResourceKey.create(Registries.LOOT_TABLE,
            ExileFrontier.id("chests/hall_of_standards"));
    /** The treasury's chest, about the seat. */
    static final BlockPos CHEST = new BlockPos(-34, 0, 0);

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BRICK = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState CRACKED = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState FLAG = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState TILE = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState WORN = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    private static final BlockState[] COLOURS = {Blocks.RED_WOOL.defaultBlockState(), Blocks.BLUE_WOOL.defaultBlockState(),
            Blocks.YELLOW_WOOL.defaultBlockState(), Blocks.GREEN_WOOL.defaultBlockState()};

    /** The hall's box about {@code seat}. */
    public static BoundingBox box(BlockPos seat) {
        return new BoundingBox(seat.getX() - REACH_X, seat.getY() - DOWN, seat.getZ() - REACH_Z,
                seat.getX() + REACH_X, seat.getY() + UP, seat.getZ() + REACH_Z);
    }

    /** The empty throne's box about {@code seat}: what the Queen's own throne stands in the place of. */
    public static BoundingBox throne(BlockPos seat) {
        return new BoundingBox(seat.getX() - 1, seat.getY() + 1, seat.getZ() - 1, seat.getX(), seat.getY() + 4, seat.getZ() + 1);
    }

    /** Whether {@code pos} is a hall's seat: chiselled stone with the dais's flagstones on its four sides. */
    public static boolean isSeat(BlockGetter level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.CHISELED_DEEPSLATE)) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!level.getBlockState(pos.relative(d)).is(Blocks.POLISHED_DEEPSLATE)) return false;
        }
        return true;
    }

    /**
     * Lays the hall about {@code seat}, whole or, with {@code clip}, only the part of it inside that box (a chunk's
     * share). The treasury's chest takes its loot table when it is laid.
     */
    public static void build(LevelAccessor level, BlockPos seat, @Nullable BoundingBox clip, RandomSource random) {
        BoundingBox box = box(seat);
        int x0 = box.minX(), x1 = box.maxX(), y0 = box.minY(), y1 = box.maxY(), z0 = box.minZ(), z1 = box.maxZ();
        if (clip != null) {
            x0 = Math.max(x0, clip.minX());
            x1 = Math.min(x1, clip.maxX());
            y0 = Math.max(y0, clip.minY());
            y1 = Math.min(y1, clip.maxY());
            z0 = Math.max(z0, clip.minZ());
            z1 = Math.min(z1, clip.maxZ());
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockState state = at(x - seat.getX(), y - seat.getY(), z - seat.getZ());
                    if (state == null) continue;
                    at.set(x, y, z);
                    level.setBlock(at, state, Block.UPDATE_CLIENTS);
                    if (state.is(Blocks.CHEST)) RandomizableContainer.setBlockEntityLootTable(level, random, at, TREASURY);
                }
            }
        }
    }

    /** What stands {@code dx dy dz} from the seat, or null where the hall leaves the world as it is. */
    static @Nullable BlockState at(int dx, int dy, int dz) {
        if (dy < -DOWN || dy > UP) return null;
        boolean inside = oval(dx, dz, HALF_X, HALF_Z) <= 1.0;
        boolean ring = !inside && oval(dx, dz, HALF_X + WALL, HALF_Z + WALL) <= 1.0;
        BlockState room = rooms(dx, dy, dz, inside, ring);
        if (room != null) return room;
        if (inside) return hall(dx, dy, dz);
        if (ring) return wall(dx, dy, dz);
        return null;
    }

    private static double oval(int dx, int dz, double a, double b) {
        return (dx / a) * (dx / a) + (dz / b) * (dz / b);
    }

    /** A steady coin toss for a block: true one time in {@code n}. */
    private static boolean one(int dx, int dy, int dz, int n) {
        return Math.floorMod(Mth.getSeed(dx, dy, dz), n) == 0;
    }

    private static BlockState brick(int dx, int dy, int dz) {
        return one(dx, dy, dz, 4) ? CRACKED : BRICK;
    }

    /** The oval's own wall: brick to the roof, broken down by chance in its top courses; solid below the floor. */
    private static @Nullable BlockState wall(int dx, int dy, int dz) {
        if (dy <= -1) return Blocks.DEEPSLATE.defaultBlockState();
        if (dy >= HEIGHT - 2 && one(dx, dy - HEIGHT, dz, HEIGHT + 3 - dy)) return AIR; // ruined at the top
        return brick(dx, dy, dz);
    }

    /** Inside the oval: foundation, floor, the dais and its throne, the pillars, the roof, and air between. */
    private static BlockState hall(int dx, int dy, int dz) {
        double r = Math.sqrt(dx * dx + dz * dz);
        if (dy == -2) return Blocks.DEEPSLATE.defaultBlockState();
        if (dy == -1) {
            if (r >= TRACK_IN && r <= TRACK_OUT) return one(dx, dy, dz, 6) ? Blocks.GRAVEL.defaultBlockState() : WORN;
            return one(dx, dy, dz, 5) ? TILE : FLAG;
        }
        for (int[] p : PILLARS) {
            int px = dx - p[0], pz = dz - p[1];
            if (Math.abs(px) > 1 || Math.abs(pz) > 1) continue;
            if (dy >= HEIGHT) break;
            boolean face = (Math.abs(px) == 1) != (Math.abs(pz) == 1);
            if (dy == 5 && face) return Blocks.SOUL_LANTERN.defaultBlockState(); // a niche in each face
            return dy == 0 || dy == HEIGHT - 1 ? FLAG : brick(dx, dy, dz);
        }
        if (dy == HEIGHT) { // the roof, fallen in over the east end and in odd tiles elsewhere
            boolean fallen = oval(dx - 14, dz - 3, 9.0, 6.0) <= 1.0 || one(dx, dy, dz, 7);
            return fallen ? AIR : TILE;
        }
        if (dy > HEIGHT) return AIR;
        if (dy == 0) {
            if (dx == 0 && dz == 0) return Blocks.CHISELED_DEEPSLATE.defaultBlockState();
            if (r <= 3.5) return FLAG;
            if (r <= 4.6) return Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState();
        }
        if (dy >= 1 && dy <= 4 && dx >= -1 && dx <= 0 && Math.abs(dz) <= 1) { // the empty throne, facing east
            if (dx == -1) return dy == 4 && dz != 0 ? AIR : brick(dx, dy, dz);    // its back, the middle a course higher
            if (dz != 0 && dy == 1) return Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState(); // its arms
            return AIR;
        }
        if (dy == 1 && r > 2.5 && r <= 3.5 && (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz)) && dx >= 0) {
            return Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
        }
        return AIR;
    }

    /**
     * The rooms cut through and built on to the wall: the four stables and their doors (with the courts' colours hung
     * over them inside), the main door, the treasury. Null where none of them reaches.
     */
    private static @Nullable BlockState rooms(int dx, int dy, int dz, boolean inside, boolean ring) {
        // The main door, east: three wide, five high, through the wall.
        if (!inside && dx >= HALF_X - 1 && dx <= HALF_X + WALL + 1 && Math.abs(dz) <= 1) {
            if (dy == -1) return FLAG;
            if (dy >= 0 && dy <= 4) return AIR;
        }
        // The treasury, west, behind the throne: a low passage through the wall into a small vault.
        if (!inside && dx <= -(HALF_X - 1) && Math.abs(dz) <= 3 && dx >= -36) {
            boolean vault = dx <= -30 && dx >= -35 && Math.abs(dz) <= 2;
            boolean passage = dx > -30 && dz == 0;
            if (dy == -1 || dy == 4) return vault || passage || dx <= -29 ? brick(dx, dy, dz) : null;
            if (dy >= 0 && dy <= 3) {
                if (dx == CHEST.getX() && dz == CHEST.getZ() && dy == CHEST.getY()) {
                    return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST);
                }
                if (vault) return AIR;
                if (passage) return dy <= 1 ? AIR : brick(dx, dy, dz);
                if (dx <= -29) return brick(dx, dy, dz);
            }
        }
        // The stables: each runs out from the oval along its court's bearing.
        for (int i = 0; i < DreadCourts.COURTS; i++) {
            double a = DreadCourts.DOORS[i], cos = Math.cos(a), sin = Math.sin(a);
            double along = dx * cos + dz * sin, across = Math.abs(dz * cos - dx * sin);
            double edge = 1.0 / Math.sqrt((cos / HALF_X) * (cos / HALF_X) + (sin / HALF_Z) * (sin / HALF_Z));
            if (inside) continue; // the hall's own floor and air run up to the door
            // the court's colours, hung in the wall over its door
            if (ring && across <= 1.0 && dy >= 5 && dy <= 7 && along >= edge - 1.0) return COLOURS[i];
            if (along < edge - 1.5 || along > edge + STABLE_DEEP + 1.5 || across > STABLE_SHELL) continue;
            boolean room = across <= STABLE_HALF && along <= edge + STABLE_DEEP;
            if (room) {
                if (dy == -1) return one(dx, dy, dz, 3) ? Blocks.COARSE_DIRT.defaultBlockState() : WORN;
                if (dy >= 0 && dy <= 3) return AIR;
                if (dy == 4) return ring ? null : TILE;
            } else if (!ring && dy >= -1 && dy <= 4) {
                return brick(dx, dy, dz);
            }
        }
        return null;
    }
}
