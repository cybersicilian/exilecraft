package com.cybersicilian.exile_frontier.foundry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The lodge: the Wake Hall's residential wing, a low side barrow against the hall's east flank, where the people you
 * rescue live until you give them a town (Ian, 2026-12-06; Exile Commons' {@code Lodgings}). A row of bunks under the
 * north wall, each with a chest-foot barrel and a lamp, a long table down the middle, and a door south onto the grass
 * beside the library's bank. Its earth is banked like the barrow's, so from outside it reads as one mound.
 *
 * <p>Lodgers stand at {@link #spots}, one before each bunk, in turn. Only new worlds get the lodge; an older world's
 * lodgers wait at the world spawn, inside the hall.
 */
public final class WakeLodge {
    static final int WEST = WakeHall.R + 4;    // west wall, clear of the hall's banked earth
    static final int EAST = WEST + 10;         // east wall
    static final int NORTH = -5;               // north wall, the bunks against it
    static final int SOUTH = 7;                // south wall, with the door
    static final int DOOR = WEST + 5;          // the door's middle column
    static final int APRON = 3;                // worn ground in front of the door
    static final int BUNKS = 5;                // one every two blocks along the north wall
    private static final int HEIGHT = 4;       // the walls' height; the ceiling is two over it, under the roof
    private static final Block[] BEDS = {Blocks.BROWN_BED, Blocks.GRAY_BED, Blocks.GREEN_BED, Blocks.BLUE_BED, Blocks.RED_BED};

    private final FoundryBuilder b;

    WakeLodge(FoundryBuilder b) {
        this.b = b;
    }

    /** Where each lodger stands: the floor before each bunk, west to east. The floor is at {@code y}. */
    static List<BlockPos> spots(int y) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < BUNKS; i++) out.add(new BlockPos(WEST + 1 + 2 * i, y + 1, NORTH + 3));
        return out;
    }

    /** The lodge's spots in this world, for Exile Commons' lodgers; the world spawn where no lodge was built. */
    public static List<BlockPos> beds(ServerLevel level) {
        java.util.OptionalInt floor = FoundryData.get(level.getServer()).lodgeFloor();
        return floor.isPresent() ? spots(floor.getAsInt()) : List.of(level.getSharedSpawnPos());
    }

    /** Whether the lodge or its apron and banks stand on (x, z), for the grading round the hall. */
    static boolean founded(int x, int z) {
        return x >= WEST - 3 && x <= EAST + 3 && z >= NORTH - 3 && z <= SOUTH + APRON;
    }

    void build(int y) {
        plot(y);
        walls(y);
        door(y);
        roof(y);
        bunks(y);
        table(y);
        banks(y);
    }

    private void plot(int y) {
        for (int x = WEST - 1; x <= EAST + 1; x++) {
            for (int z = NORTH - 1; z <= SOUTH + APRON; z++) {
                for (int dy = 1; dy <= WakeHall.CLEARED; dy++) b.set(x, y + dy, z, Blocks.AIR);
                for (int fy = y - 1; fy > b.level().getMinBuildHeight()
                        && b.level().getBlockState(new BlockPos(x, fy, z)).canBeReplaced(); fy--) {
                    b.mix(x, fy, z, FoundryPalette.RUBBLE);
                }
                boolean inside = x > WEST && x < EAST && z > NORTH && z < SOUTH;
                if (inside) b.mix(x, y, z, FoundryPalette.BARROW_FLOOR);
                else if (z > SOUTH) b.mix(x, y, z, FoundryPalette.APRON);
                else b.set(x, y, z, Blocks.DEEPSLATE_BRICKS);
            }
        }
    }

    private void walls(int y) {
        for (int x = WEST; x <= EAST; x++) {
            for (int z = NORTH; z <= SOUTH; z++) {
                boolean wall = x == WEST || x == EAST || z == NORTH || z == SOUTH;
                if (!wall) continue;
                boolean corner = (x == WEST || x == EAST) && (z == NORTH || z == SOUTH);
                for (int dy = 1; dy <= HEIGHT; dy++) {
                    if (corner) b.set(x, y + dy, z, Blocks.POLISHED_DEEPSLATE);
                    else if (dy == 1) b.set(x, y + dy, z, Blocks.DEEPSLATE_BRICKS);
                    else b.mix(x, y + dy, z, FoundryPalette.BARROW_WALL);
                }
                b.set(x, y + HEIGHT + 1, z, Blocks.DEEPSLATE_TILES);
            }
        }
        // A slit window each side of the door, barred, so the room isn't black by day.
        for (int x : new int[]{DOOR - 3, DOOR + 3}) b.set(x, y + 2, SOUTH, Blocks.IRON_BARS);
    }

    /** Two wide, under a lintel of stairs, with a lantern hung from the eave beside it. */
    private void door(int y) {
        for (int dy = 1; dy <= 2; dy++) {
            for (int x = DOOR; x <= DOOR + 1; x++) b.set(x, y + dy, SOUTH, Blocks.AIR);
        }
        b.set(DOOR, y + 3, SOUTH, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST, true));
        b.set(DOOR + 1, y + 3, SOUTH, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.WEST, true));
        b.set(DOOR - 1, y + HEIGHT, SOUTH + 1, FoundryBuilder.hanging(Blocks.LANTERN)); // from the eave
    }

    /** A hipped roof of deepslate tiles, overhanging by one, lower than the hall's. */
    private void roof(int y) {
        int cx = (WEST + EAST) / 2, cz = (NORTH + SOUTH) / 2;
        int hx = (EAST - WEST) / 2 + 1, hz = (SOUTH - NORTH) / 2 + 1;
        for (int k = 0; hx - k >= 0 && hz - k >= 0; k++) {
            int rx = hx - k, rz = hz - k, ry = y + HEIGHT + 1 + k;
            for (int x = cx - rx; x <= cx + rx; x++) {
                for (int z = cz - rz; z <= cz + rz; z++) {
                    int ax = Math.abs(x - cx), az = Math.abs(z - cz);
                    if (ax == rx || az == rz) {
                        Direction out = ax == rx && rx - ax <= rz - az
                                ? (x > cx ? Direction.WEST : Direction.EAST)
                                : (z > cz ? Direction.NORTH : Direction.SOUTH);
                        b.set(x, ry, z, rx == 0 || rz == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                : FoundryBuilder.stair(Blocks.DEEPSLATE_TILE_STAIRS, out, false));
                    } else if (k > 0) {
                        b.set(x, ry, z, Blocks.DEEPSLATE_TILES);
                    }
                }
            }
        }
    }

    /** Bunks under the north wall, heads to it, each with a barrel at its foot side and a soul lamp over it. */
    private void bunks(int y) {
        for (int i = 0; i < BUNKS; i++) {
            int x = WEST + 1 + 2 * i;
            Block bed = BEDS[i % BEDS.length];
            b.set(x, y + 1, NORTH + 1, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                    .setValue(BedBlock.PART, BedPart.HEAD));
            b.set(x, y + 1, NORTH + 2, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH)
                    .setValue(BedBlock.PART, BedPart.FOOT));
            if (x + 1 < EAST) {
                b.set(x + 1, y + 1, NORTH + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
            b.set(x, y + HEIGHT + 1, NORTH + 1, FoundryBuilder.hanging(Blocks.SOUL_LANTERN)); // from the ceiling
        }
    }

    /** A long table down the middle (spruce boards on posts) with benches of stairs either side, and a lamp over it. */
    private void table(int y) {
        int z = (NORTH + SOUTH) / 2 + 2;
        for (int x = WEST + 3; x <= EAST - 3; x++) {
            b.set(x, y + 1, z, x == WEST + 3 || x == EAST - 3 ? Blocks.SPRUCE_FENCE.defaultBlockState()
                    : Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
            b.set(x, y + 1, z - 1, FoundryBuilder.stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
            b.set(x, y + 1, z + 1, FoundryBuilder.stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
        }
        b.set((WEST + EAST) / 2, y + HEIGHT + 1, z, FoundryBuilder.hanging(Blocks.LANTERN));
    }

    /** Earth banked against the east and north walls, three high and falling away, as the barrow's is. */
    private void banks(int y) {
        for (int x = WEST - 1; x <= EAST + 3; x++) {
            for (int z = NORTH - 3; z <= SOUTH; z++) {
                boolean in = x >= WEST && x <= EAST && z >= NORTH;
                if (in) continue;
                int out = Math.max(Math.max(x - EAST, 0), Math.max(NORTH - z, 0));
                int height = 4 - out;
                for (int dy = 1; dy <= height; dy++) {
                    if (b.level().getBlockState(new BlockPos(x, y + dy, z)).canBeReplaced()) {
                        b.set(x, y + dy, z, dy == height ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                    }
                }
            }
        }
    }
}
