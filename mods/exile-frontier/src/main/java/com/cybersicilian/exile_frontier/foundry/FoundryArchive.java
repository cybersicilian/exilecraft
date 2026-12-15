package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;

/**
 * The Archive, the first hall under the Wake Hall: a vaulted crypt of the order's books. A nave runs north to the
 * cell block, where the Archivist is locked in, chained to his ledgers, between two cells whose prisoners never
 * left; arcades of round arches on columns open on low aisles packed with shelf stacks, each bay a carrel (a
 * reading desk, a chest, a heap where the shelves came down, a reader who died at their books). Light is candles and
 * two lamps on chains, in pools, with dark between; the stone is cracked and damp and the corners full of webs. Its
 * furniture comes from the {@code foundry_archive} decor palette ({@link FoundryFurnish}). Seeing him the first time
 * plays his scene ({@link ArchivistSighting}). The Wake Hall's ledger lies open on a lectern at the head of the nave,
 * beside the walk to his cell ({@link ElevenNames}).
 *
 * <p>The footprint is the old one (23 by 23, 8 high, two-thick walls) and the Archivist still stands at
 * (0, f + 1, -9), so the Keeper's summons and its GameTests are unchanged.
 */
final class FoundryArchive {
    static final int R = 11;       // interior half-width
    static final int H = 8;        // interior height
    private static final int ARCADE = 7;   // the arcades stand at x = ±7; the aisles run outside them
    private static final int CELLS = -7;   // the cell block's bars; the cells run north of it to the wall
    private static final ResourceLocation STYLE = FoundrySuite.ARCHIVE.palette;
    private static final int[] COLUMNS = {-10, -6, -2, 2, 6, 10};

    private final FoundryBuilder b;
    private final int f;
    private final Block bricks;
    private final FoundryFurnish furnish;

    private FoundryArchive(FoundryBuilder b, int f) {
        this.b = b;
        this.f = f;
        this.bricks = FoundryPalette.shape("foundry_brick_stairs");
        this.furnish = new FoundryFurnish(b);
    }

    static FoundryBuilder.Hall build(FoundryBuilder b, int f) {
        FoundryArchive a = new FoundryArchive(b, f);
        a.shell();
        for (int sx : new int[]{-1, 1}) {
            a.arcade(sx);
            a.aisle(sx);
        }
        a.nave();
        a.cells();
        a.fittings();
        a.decay();
        FoundryBuilder.Hall hall = new FoundryBuilder.Hall(-R, f + 1, -R, R, f + H, R);
        b.addHall(hall);
        return hall;
    }

    private void shell() {
        for (int x = -R - 2; x <= R + 2; x++) {
            for (int z = -R - 2; z <= R + 2; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                b.mix(x, f - 1, z, FoundryPalette.RUBBLE);
                if (edge > R) {
                    b.mix(x, f, z, FoundryPalette.CRYPT_WALL);
                } else if (Math.abs(x) <= 1 && Math.abs(z) >= 4 && z > CELLS) {
                    // A dressed walk down the nave, from the cells to the stair and on to the south wall: a runner of
                    // cobalt glazed tile between cut-stone kerbs.
                    b.set(x, f, z, x == 0 ? FrontierRegistries.FOUNDRY_TILES.get()
                            : FrontierRegistries.CUT_FOUNDRY_STONE.get());
                } else if (z <= CELLS) {
                    b.set(x, f, z, b.chance(x, f, z, 3) ? FrontierRegistries.CRACKED_FOUNDRY_TILES.get()
                            : FrontierRegistries.COBBLED_FOUNDRY_STONE.get());
                } else {
                    b.mix(x, f, z, FoundryPalette.CRYPT_FLOOR);
                }
                for (int y = f + 1; y <= f + H; y++) {
                    if (edge > R) {
                        b.mix(x, y, z, FoundryPalette.CRYPT_WALL);
                    } else {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
                if (Math.abs(x) < ARCADE && edge <= R) {
                    b.set(x, f + H + 1, z, FrontierRegistries.FOUNDRY_SHINGLES.get());
                } else {
                    b.mix(x, f + H + 1, z, FoundryPalette.CRYPT_WALL);
                }
                b.mix(x, f + H + 2, z, FoundryPalette.CRYPT_WALL);
            }
        }
    }

    /** Columns with round arches between them; solid along the cell block and above the arches. */
    private void arcade(int sx) {
        int x = sx * ARCADE;
        for (int z = -R; z <= R; z++) {
            if (z <= CELLS || Math.abs(z) == R) {
                for (int y = f + 1; y <= f + H; y++) {
                    b.mix(x, y, z, FoundryPalette.CRYPT_WALL);
                }
            } else if (isColumn(z)) {
                b.set(x, f + 1, z, FrontierRegistries.CHISELED_FOUNDRY_STONE.get());
                for (int y = f + 2; y <= f + 4; y++) {
                    b.set(x, y, z, FrontierRegistries.FOUNDRY_PILLAR.get().defaultBlockState()
                            .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                }
                b.set(x, f + 5, z, FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
            }
            for (int y = f + 7; y <= f + H; y++) {
                b.mix(x, y, z, FoundryPalette.CRYPT_WALL);
            }
        }
        for (int c : COLUMNS) {
            if (c + 4 <= R && c + 1 > CELLS) {
                FoundryDecor.arch(b, x, c, Direction.SOUTH, f + 5, bricks, FrontierRegistries.CUT_FOUNDRY_STONE.get());
            }
        }
        for (int c : COLUMNS) {
            if (c > CELLS && c < R) {
                b.set(x, f + 6, c, FrontierRegistries.CUT_FOUNDRY_STONE.get());
            }
        }
    }

    private static boolean isColumn(int z) {
        for (int c : COLUMNS) {
            if (c == z) {
                return true;
            }
        }
        return false;
    }

    /**
     * A low aisle behind the arcade: a vaulted ceiling, shelf stacks running out from the wall in line with the
     * columns, and a carrel in each bay between them.
     */
    private void aisle(int sx) {
        Direction outward = sx > 0 ? Direction.EAST : Direction.WEST;
        for (int z = -R; z <= R; z++) {
            for (int a = ARCADE + 1; a <= R; a++) {
                int x = sx * a;
                b.mix(x, f + 7, z, FoundryPalette.CRYPT_WALL);
                b.mix(x, f + 8, z, FoundryPalette.CRYPT_WALL);
                if (a == ARCADE + 1) {
                    b.set(x, f + 6, z, FoundryBuilder.stair(bricks, outward.getOpposite(), true));
                } else if (a == R) {
                    b.set(x, f + 6, z, FoundryBuilder.stair(bricks, outward, true));
                }
            }
            if (!isColumn(z)) {
                shelf(sx * R, z); // the back wall of every bay is shelves
            }
        }
        for (int c : COLUMNS) {
            shelf(sx * R, c);
            shelf(sx * (R - 1), c);
            if (b.chance(sx, f + 4, c, 2)) {
                FoundryDecor.candleCluster(b, sx * (R - 1), f + 4, c);
            }
        }
        for (int i = 0; i + 1 < COLUMNS.length; i++) {
            carrel(sx, COLUMNS[i] + 2, Math.floorMod(i + (sx > 0 ? 2 : 0), 5));
        }
    }

    private void shelf(int x, int z) {
        for (int y = f + 1; y <= f + 3; y++) {
            b.set(x, y, z, Blocks.AIR); // furnish only fills open space, and the arcade may have walled it
            furnish.put(STYLE, "bookcase", x, y, z, x > 0 ? Direction.WEST : Direction.EAST);
        }
    }

    /** What is in one bay, its middle at z: a chest, a reading desk, fallen shelves, a dead reader, or nothing. */
    private void carrel(int sx, int z, int kind) {
        int x = sx * (R - 1);
        Direction in = sx > 0 ? Direction.WEST : Direction.EAST;
        switch (kind) {
            case 0 -> {
                b.chest(x, f + 1, z, FoundryBuilder.UPPER_LOOT);
                FoundryDecor.candleCluster(b, sx * R, f + 4, z);
            }
            case 1 -> {
                b.set(x, f + 1, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, in));
                FoundryDecor.candleCluster(b, x, f + 1, z - 1);
                desk(x, z + 1, in);
            }
            case 2 -> { // the shelves came down
                for (int dz = -1; dz <= 1; dz++) {
                    b.set(sx * R, f + 3, z + dz, Blocks.AIR);
                    b.set(sx * R, f + 2, z + dz, FrontierRegistries.COBBLED_FOUNDRY_STONE.get());
                    if (dz != 1) {
                        b.set(x, f + 1, z + dz, FrontierRegistries.COBBLED_FOUNDRY_STONE.get());
                    }
                }
                b.set(x, f + 2, z, Blocks.BOOKSHELF);
                b.set(x - sx, f + 1, z + 1, Blocks.COBWEB);
            }
            case 3 -> { // a reader who never got up
                furnish.put(STYLE, "chair", x - sx, f + 1, z, in.getOpposite()); // his chair, turned to the desk
                FoundryDecor.bones(b, x, f + 1, z, Direction.Axis.Z);
                FoundryDecor.skull(b, x, f + 2, z);
                b.set(x, f + 1, z + 1, Blocks.CANDLE.defaultBlockState());
            }
            default -> { // a keeper's corner: a desk, a cupboard of stores, something kept on it
                desk(x, z, in);
                furnish.stocked(STYLE, "cabinet", x, f + 1, z + 1, in, FoundryLoot.ARCHIVE_STORE);
                furnish.put(STYLE, "instrument", x, f + 2, z + 1, in);
                if (b.chance(x, f + 5, z, 2)) {
                    b.set(x - sx, f + 5, z, Blocks.COBWEB);
                }
            }
        }
    }

    /** A desk facing into the aisle with a light or papers on it. */
    private void desk(int x, int z, Direction in) {
        furnish.put(STYLE, "desk", x, f + 1, z, in);
        furnish.put(STYLE, b.chance(x, f + 2, z, 2) ? "lamp_table" : "papers", x, f + 2, z, in);
    }

    /** The nave's cornice and ribs, two lamps on long chains, and the reading tables at the south end. */
    private void nave() {
        Block cut = FrontierRegistries.CUT_FOUNDRY_STONE.get();
        for (int z = CELLS + 1; z <= R; z++) {
            b.set(-ARCADE + 1, f + H, z, FoundryBuilder.stair(bricks, Direction.WEST, true));
            b.set(ARCADE - 1, f + H, z, FoundryBuilder.stair(bricks, Direction.EAST, true));
        }
        for (int x = -ARCADE + 2; x <= ARCADE - 2; x++) {
            b.set(x, f + H, CELLS + 1, FoundryBuilder.stair(bricks, Direction.NORTH, true));
            b.set(x, f + H, R, FoundryBuilder.stair(bricks, Direction.SOUTH, true));
            for (int z : new int[]{-2, 2, 6, 10}) { // ribs in line with the columns
                if (Math.abs(x) > FoundryBuilder.SHAFT + 1 || Math.abs(z) > FoundryBuilder.SHAFT + 1) {
                    b.set(x, f + H, z, cut);
                }
            }
        }
        FoundryDecor.chainDown(b, 0, f + H + 1, -4, 3, Blocks.LANTERN);
        FoundryDecor.chainDown(b, 0, f + H, 6, 2, null);
        furnish.put(STYLE, "chandelier", 0, f + H - 3, 6, Direction.NORTH);
        // Two long reading tables from the palette, joined up, with a chair at each end of the outer side and candles.
        for (int sx : new int[]{-1, 1}) {
            int x = sx * 4;
            Direction toTable = sx > 0 ? Direction.WEST : Direction.EAST;
            for (int z = 6; z <= 9; z++) {
                furnish.put(STYLE, "table", x, f + 1, z, null);
                if (z == 6 || z == 9) {
                    furnish.put(STYLE, "chair", x + sx, f + 1, z, toTable);
                }
            }
            for (int z = 6; z <= 9; z++) {
                furnish.join(x, f + 1, z);
            }
            FoundryDecor.candleCluster(b, x, f + 2, 7);
            b.set(x, f + 2, 8, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, toTable.getOpposite()));
            furnish.put(STYLE, "books", x, f + 2, 6, toTable.getOpposite());
            furnish.put(STYLE, "papers", x, f + 2, 9, toTable.getOpposite());
        }
    }

    /**
     * What the order kept: a light on every other column, the founders' statues and pots along the south wall, stores
     * in its corners, and charts between.
     */
    private void fittings() {
        for (int sx : new int[]{-1, 1}) {
            Direction in = sx > 0 ? Direction.WEST : Direction.EAST;
            for (int z : new int[]{-6, 2, 10}) {
                furnish.put(STYLE, "lamp_wall", sx * (ARCADE - 1), f + 4, z, in);
            }
            furnish.put(STYLE, "statue", sx * 2, f + 1, R, Direction.NORTH);
            furnish.stocked(STYLE, "pot", sx * 3, f + 1, R, Direction.NORTH, null);
            furnish.stocked(STYLE, "barrel", sx * 5, f + 1, R, Direction.NORTH, FoundryLoot.ARCHIVE_STORE);
            furnish.stocked(STYLE, "pot", sx * 5, f + 1, CELLS + 1, Direction.SOUTH, null);
            furnish.put(STYLE, "banner_wall", sx * 3, f + 3, R, Direction.NORTH);
        }
        furnish.put(STYLE, "banner_wall", 0, f + 3, R, Direction.NORTH);
        // The Wake Hall's ledger, open at the head of the nave beside the walk to the cells, facing whoever comes up
        // it; a candle either side. Reading it is S1 Eleven Names (ElevenNames finds it by where it stands).
        b.set(ElevenNames.LEDGER_X, f + 1, ElevenNames.LEDGER_Z, Blocks.LECTERN.defaultBlockState()
                .setValue(LecternBlock.FACING, Direction.SOUTH).setValue(LecternBlock.HAS_BOOK, true));
        FoundryDecor.candleCluster(b, ElevenNames.LEDGER_X + 1, f + 1, ElevenNames.LEDGER_Z);
        b.jack(0, f + 5, R, Direction.NORTH); // the order's clock over the south door's banner
    }

    /**
     * The cell block across the north end: the Archivist's cell in the middle, chained to his ledgers behind
     * bars and a locked door you can only speak through, and a cell either side whose prisoners never left.
     */
    private void cells() {
        Block lintel = FrontierRegistries.CUT_FOUNDRY_STONE.get();
        for (int x = -ARCADE + 1; x <= ARCADE - 1; x++) {
            for (int z = -R; z <= CELLS; z++) {
                for (int y = f + 4; y <= f + H; y++) {
                    if (z == CELLS && y == f + 4) {
                        b.set(x, y, z, lintel);
                    } else {
                        b.mix(x, y, z, FoundryPalette.CRYPT_WALL);
                    }
                }
            }
            boolean divider = Math.abs(x) == 3;
            for (int y = f + 1; y <= f + 3; y++) {
                if (divider) {
                    for (int z = -R; z < CELLS; z++) {
                        b.set(x, y, z, FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
                    }
                    b.set(x, y, CELLS, FrontierRegistries.FOUNDRY_PILLAR.get().defaultBlockState()
                            .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                } else {
                    b.set(x, y, CELLS, Blocks.IRON_BARS);
                }
            }
        }
        // The Archivist's cell: shut. Its door is bars like the rest, with the warders' hatch at head height hung
        // open on its hinge, so you can see him and speak to him through it but he can't get out; a chain runs
        // from a staple in the cell's wall to his ankle, and his lectern and ledgers stand behind him.
        b.set(0, f + 2, CELLS, Blocks.IRON_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.OPEN, true));
        for (int x = -2; x <= -1; x++) {
            b.set(x, f + 1, -9, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.X));
        }
        b.set(0, f + 1, -10, Blocks.LECTERN);
        for (int x = -2; x <= 2; x++) {
            shelf(x, -R);
        }
        b.set(-1, f + 1, -10, Blocks.CHISELED_BOOKSHELF);
        b.set(1, f + 1, -10, Blocks.CHISELED_BOOKSHELF);
        b.set(-1, f + 2, -10, FoundryBuilder.candles(3));
        b.set(1, f + 2, -10, FoundryBuilder.candles(2));
        b.set(-2, f + 3, -9, Blocks.COBWEB);
        // The cells either side.
        for (int sx : new int[]{-1, 1}) {
            int x = sx * 5;
            FoundryDecor.remains(b, x, f + 1, -10);
            b.set(x + sx, f + 3, -R, Blocks.CHAIN);
            b.set(x + sx, f + 2, -R, Blocks.CHAIN);
            b.set(x - sx, f + 3, -R, Blocks.CHAIN);
            furnish.put(FoundrySuite.IRONS.palette, "cell_floor", x + sx, f + 1, CELLS - 1, Direction.NORTH);
            furnish.put(FoundrySuite.IRONS.palette, "cell_wall", x - sx, f + 2, -R, Direction.SOUTH);
            b.set(x - sx, f + 3, CELLS - 1, Blocks.COBWEB);
        }
        b.set(5, f + 1, CELLS, Blocks.AIR); // a bar long since worked loose
    }

    /** Webs in the arches and corners, rubble at the columns' feet, moss come down from the surface. */
    private void decay() {
        for (int sx : new int[]{-1, 1}) {
            for (int c : COLUMNS) {
                int x = sx * ARCADE;
                if (c + 4 <= R && c + 1 > CELLS && b.chance(x, f + 5, c, 3)) {
                    b.set(x, f + 5, c + 2, Blocks.COBWEB);
                }
                if (c > CELLS && c < R && b.chance(x, f + 1, c, 3)) {
                    b.set(x - sx, f + 1, c, FrontierRegistries.COBBLED_FOUNDRY_STONE.get());
                    if (b.chance(x, f + 2, c, 2)) {
                        FoundryDecor.candleCluster(b, x - sx, f + 2, c);
                    }
                }
            }
            b.set(sx * (ARCADE - 1), f + H - 1, R, Blocks.COBWEB);
            b.set(sx * (ARCADE - 1), f + H - 1, CELLS + 1, Blocks.COBWEB);
            b.set(sx * (ARCADE + 2), f + 5, R, Blocks.COBWEB);
            b.set(sx * (ARCADE + 2), f + 5, -R, Blocks.COBWEB);
        }
        FoundryDecor.skull(b, -2, f + 1, 10);
        for (int x = -R + 1; x <= R - 1; x++) {
            for (int z = CELLS + 1; z <= R; z++) {
                if (Math.abs(x) > 1 && b.chance(x, f, z, 19)
                        && b.level().getBlockState(new BlockPos(x, f + 1, z)).isAir()) {
                    b.set(x, f + 1, z, Blocks.MOSS_CARPET);
                }
            }
        }
    }
}
