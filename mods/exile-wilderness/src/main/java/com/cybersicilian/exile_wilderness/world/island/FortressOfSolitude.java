package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Fortress of Solitude (docs/places/fortress-of-solitude.md; Ian, 2026-12-17: "a dark, ominous floating fortress
 * where the Lich Lord and his vampire lieutenants reign"). It stands on the crown of its own island over the
 * Hardlands, in the Blood Courts' dark stone (Vampirism's, with deepslate where that mod is absent).
 *
 * <p>Local frame: y 0 is the floor (the pad's top), the gate faces south (+z). From the outside in:
 * <ul>
 *   <li><b>The approach</b>: a causeway to the south gate between two soul fires.</li>
 *   <li><b>The outer works</b>: a curtain wall with a wall-walk, a gatehouse with its portcullis half down, a tower
 *       at each corner with a ladder to the walk, and a bailey of graves and stakes.</li>
 *   <li><b>The three halls</b>, one to a lieutenant, each opening off the keep: the Confessor's chapel to the west,
 *       the Cupbearer's cellar to the east, the Castellan's gaol to the north.</li>
 *   <li><b>The keep</b>: the great hall, a stair in its south-east corner up to the sanctum (the throne on its dais,
 *       the treasury beside it), and a ladder on to the belfry, where the phylactery burns under the spire.</li>
 * </ul>
 * The layout never asks the random source (a hash of the island's seed and the block decides the masonry), so every
 * chunk lays the same fortress; the source is only handed to the garrison and the chests.
 */
final class FortressOfSolitude {
    /** Half the outer works' width: the corner towers' outer faces. */
    static final int HALF = 20;
    /** From the floor to the spire's finial. */
    static final int HEIGHT = 54;

    /**
     * The treasury's lesser chests, one in each lieutenant's hall, in the wings' order: each holds its lieutenant's own
     * book and then the halls' common stores ({@code chests/fortress_hall}).
     */
    static final List<ResourceKey<LootTable>> HALLS = Stream.of("fortress_chapel", "fortress_feast_hall", "fortress_gaol")
            .map(name -> ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/" + name))).toList();

    private static final ResourceLocation VAMPIRE = ResourceLocation.parse("vampirism:vampire");
    private static final ResourceLocation ADVANCED = ResourceLocation.parse("vampirism:advanced_vampire");
    private static final ResourceLocation BARON = ResourceLocation.parse("vampirism:vampire_baron");

    private static final BlockState BRICK = Placer.modBlock("vampirism:dark_stone_bricks", Blocks.DEEPSLATE_BRICKS);
    private static final BlockState CRACKED = Placer.modBlock("vampirism:cracked_dark_stone_bricks", Blocks.CRACKED_DEEPSLATE_BRICKS);
    private static final BlockState BLOODY = Placer.modBlock("vampirism:bloody_dark_stone_bricks", Blocks.CRACKED_DEEPSLATE_BRICKS);
    private static final BlockState COBBLE = Placer.modBlock("vampirism:cobbled_dark_stone", Blocks.COBBLED_DEEPSLATE);
    private static final BlockState TILE = Placer.modBlock("vampirism:dark_stone_tiles", Blocks.DEEPSLATE_TILES);
    private static final BlockState PURPLE = Placer.modBlock("vampirism:purple_stone_bricks", Blocks.POLISHED_BLACKSTONE_BRICKS);
    private static final BlockState PURPLE_TILE = Placer.modBlock("vampirism:purple_stone_tiles", Blocks.POLISHED_BLACKSTONE);
    private static final BlockState CHISEL = Placer.modBlock("vampirism:chiseled_dark_stone_bricks", Blocks.CHISELED_DEEPSLATE);
    private static final BlockState EARTH = Placer.modBlock("vampirism:cursed_earth", Blocks.SOUL_SOIL);
    private static final BlockState ROOF = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    private static final Block STAIRS = Placer.modBlock("vampirism:dark_stone_brick_stairs", Blocks.DEEPSLATE_BRICK_STAIRS).getBlock();
    private static final Block[] TOMBS = {
            Placer.modBlock("vampirism:tombstone1", Blocks.COBBLED_DEEPSLATE_WALL).getBlock(),
            Placer.modBlock("vampirism:tombstone2", Blocks.COBBLED_DEEPSLATE_WALL).getBlock(),
            Placer.modBlock("vampirism:tombstone3", Blocks.COBBLED_DEEPSLATE_WALL).getBlock()};

    /** The wall-walk's block (stand on it at 7) and the curtain's top course. */
    private static final int WALK = 6;
    /** The keep's half width (its walls), the sanctum's floor, the belfry's floor and the keep's top course. */
    private static final int KEEP = 7;
    private static final int SANCTUM = 7;
    private static final int BELFRY = 16;
    private static final int KEEP_TOP = 22;

    private FortressOfSolitude() {
    }

    /**
     * A hall off the keep, in its own frame: {@code a} blocks out from the keep's centre (8 to 16), {@code b} across
     * (-4 to 4).
     */
    private enum Wing {
        WEST(Direction.WEST), EAST(Direction.EAST), NORTH(Direction.NORTH);

        final Direction out;

        Wing(Direction out) {
            this.out = out;
        }

        int x(int a, int b) {
            return this == NORTH ? b : this == WEST ? -a : a;
        }

        int z(int a, int b) {
            return this == NORTH ? -a : b;
        }

        boolean holds(int x, int z) {
            int a = this == NORTH ? -z : this == WEST ? -x : x;
            int b = this == NORTH ? x : z;
            return a > KEEP && a <= 16 && Math.abs(b) <= 4;
        }
    }

    static void build(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        // The gate's causeway and the tower roofs reach a little past the pad.
        if (!pl.touches(-HALF - 2, -HALF - 2, HALF + 2, HALF + 5)) {
            return;
        }
        long seed = site.plan().seed();
        bailey(pl, seed);
        curtain(pl, seed);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                tower(pl, seed, sx, sz);
            }
        }
        gatehouse(pl, seed);
        keep(pl, seed);
        for (Wing wing : Wing.values()) {
            hall(pl, seed, wing);
        }
        furnish(pl, rnd, site);
    }

    // ------------------------------------------------------------------------------------------------ masonry

    /** A value in [0, 1) fixed by the island's seed and a block. */
    private static double hash(long seed, int x, int y, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0x165667B19E3779F9L ^ z * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** The wall's stone at a block: dark brick, cracked here and there, cobbled where it was mended, bloody near the ground. */
    private static BlockState stone(long seed, int x, int y, int z) {
        double h = hash(seed, x, y, z);
        return h < 0.12 ? CRACKED : h < 0.16 && y <= 3 ? BLOODY : h < 0.2 ? COBBLE : BRICK;
    }

    private static void wall(Placer pl, long seed, int x, int y, int z) {
        pl.set(x, y, z, stone(seed, x, y, z));
    }

    private static void fill(Placer pl, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    pl.set(x, y, z, s);
                }
            }
        }
    }

    private static BlockState stair(Placer pl, Direction localFacing) {
        return STAIRS.defaultBlockState().setValue(StairBlock.FACING, pl.turn(localFacing));
    }

    /** A steep stepped roof: square courses from {@code base} in to a point, each {@code rise} high, and a finial. */
    private static void spire(Placer pl, int cx, int cz, int base, int y0, int rise) {
        for (int r = base; r >= 0; r--) {
            int y = y0 + (base - r) * rise;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == r) {
                        fill(pl, cx + x, y, cz + z, cx + x, y + rise - 1, cz + z, ROOF);
                    }
                }
            }
        }
        int top = y0 + (base + 1) * rise;
        fill(pl, cx, top, cz, cx, top + 1, cz, BARS);
    }

    // ------------------------------------------------------------------------------------------------ outer works

    private static boolean built(int x, int z) {
        if (Math.max(Math.abs(x), Math.abs(z)) <= KEEP) {
            return true;
        }
        for (Wing w : Wing.values()) {
            if (w.holds(x, z)) {
                return true;
            }
        }
        return false;
    }

    /** The yard inside the wall: cursed earth and broken paving, a paved way from the gate, graves and stakes. */
    private static void bailey(Placer pl, long seed) {
        for (int x = -17; x <= 17; x++) {
            for (int z = -17; z <= 17; z++) {
                boolean way = Math.abs(x) <= 1 && z > KEEP;
                double h = hash(seed, x, 0, z);
                pl.set(x, 0, z, way ? TILE : h < 0.6 ? EARTH : h < 0.85 ? COBBLE : TILE);
                if (way || built(x, z) || Math.max(Math.abs(x), Math.abs(z)) >= 16) {
                    continue; // the towers' doors and the halls' walls stay clear
                }
                double d = hash(seed, x, 1, z);
                if (d < 0.035) {
                    pl.set(x, 1, z, TOMBS[(int) (d / 0.035 * TOMBS.length)].defaultBlockState());
                } else if (d < 0.055) {
                    // A stake, and what was left on it.
                    int tall = 2 + (int) (hash(seed, x, 2, z) * 2);
                    fill(pl, x, 1, z, x, tall, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                    pl.set(x, tall + 1, z, Blocks.SKELETON_SKULL.defaultBlockState()
                            .setValue(SkullBlock.ROTATION, (int) (hash(seed, x, 3, z) * 16)));
                }
            }
        }
    }

    /** The curtain: two blocks thick, the inner course the wall-walk, the outer a parapet with merlons. */
    private static void curtain(Placer pl, long seed) {
        for (int x = -19; x <= 19; x++) {
            for (int z = -19; z <= 19; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring < 18) {
                    continue;
                }
                for (int y = 0; y <= WALK; y++) {
                    wall(pl, seed, x, y, z);
                }
                if (ring == 19) {
                    wall(pl, seed, x, WALK + 1, z);
                    if (((x + z) & 1) == 0) {
                        wall(pl, seed, x, WALK + 2, z);
                    }
                }
            }
        }
    }

    /** A corner tower: a door to the bailey, a ladder up its outer corner to the wall-walk, a witch's-hat roof. */
    private static void tower(Placer pl, long seed, int sx, int sz) {
        int cx = sx * 18;
        int cz = sz * 18;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean shell = Math.max(Math.abs(x), Math.abs(z)) == 2;
                for (int y = 0; y <= 12; y++) {
                    boolean floor = y == 0 || y == WALK;
                    if (shell || floor) {
                        wall(pl, seed, cx + x, y, cz + z);
                    } else {
                        pl.set(cx + x, y, cz + z, Placer.air());
                    }
                }
            }
        }
        // The ladder in the outer corner, on the tower's outer wall, through the walk's floor.
        BlockState ladder = Blocks.LADDER.defaultBlockState()
                .setValue(LadderBlock.FACING, pl.turn(sx > 0 ? Direction.WEST : Direction.EAST));
        fill(pl, sx * 19, 1, sz * 19, sx * 19, WALK, sz * 19, ladder);
        // Doors: to the bailey at the ground, and onto both stretches of the wall-walk.
        fill(pl, sx * 16, 1, sz * 17, sx * 16, 2, sz * 17, Placer.air());
        fill(pl, sx * 16, WALK + 1, sz * 18, sx * 16, WALK + 2, sz * 18, Placer.air());
        fill(pl, sx * 18, WALK + 1, sz * 16, sx * 18, WALK + 2, sz * 16, Placer.air());
        // An arrow slit in each outer face.
        fill(pl, sx * 20, 9, sz * 18, sx * 20, 10, sz * 18, Placer.air());
        fill(pl, sx * 18, 9, sz * 20, sx * 18, 10, sz * 20, Placer.air());
        spire(pl, cx, cz, 3, 13, 2);
    }

    /** The south gate: a passage three wide through a block of wall taller than the curtain, the portcullis half down. */
    private static void gatehouse(Placer pl, long seed) {
        for (int x = -4; x <= 4; x++) {
            for (int z = 17; z <= HALF; z++) {
                for (int y = 0; y <= 10; y++) {
                    boolean passage = Math.abs(x) <= 1 && y >= 1 && y <= 4;
                    if (passage) {
                        pl.set(x, y, z, Placer.air());
                    } else {
                        wall(pl, seed, x, y, z);
                    }
                }
                if (((x + z) & 1) == 0 && (Math.abs(x) == 4 || z == 17 || z == HALF)) {
                    wall(pl, seed, x, 11, z);
                }
            }
        }
        pl.set(-1, 4, HALF, stair(pl, Direction.WEST).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        pl.set(1, 4, HALF, stair(pl, Direction.EAST).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        for (int x = -1; x <= 1; x++) {
            fill(pl, x, 3, 19, x, 4, 19, SkyBuildings.fence(pl, Blocks.IRON_BARS, Direction.EAST, Direction.WEST));
            fill(pl, x, 0, 17, x, 0, HALF, TILE);
        }
        // The approach: a causeway out from the gate, footed on the island, a soul fire either side of its end.
        for (int z = HALF + 1; z <= HALF + 4; z++) {
            for (int x = -1; x <= 1; x++) {
                pl.set(x, 0, z, TILE);
                pl.footing(x, 0, z, COBBLE, 8);
                fill(pl, x, 1, z, x, 4, z, Placer.air()); // a cut, where the ground stands over the pad
            }
        }
        for (int x = -2; x <= 2; x += 4) {
            pl.footing(x, 1, HALF + 4, COBBLE, 9);
            pl.set(x, 1, HALF + 4, CHISEL);
            pl.set(x, 2, HALF + 4, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------------------------------------ the keep

    private static void keep(Placer pl, long seed) {
        for (int x = -KEEP; x <= KEEP; x++) {
            for (int z = -KEEP; z <= KEEP; z++) {
                boolean shell = Math.max(Math.abs(x), Math.abs(z)) == KEEP;
                for (int y = 0; y <= KEEP_TOP; y++) {
                    if (shell) {
                        wall(pl, seed, x, y, z);
                    } else if (y == 0) {
                        pl.set(x, y, z, (x + z & 1) == 0 ? TILE : PURPLE_TILE);
                    } else if (y == SANCTUM) {
                        pl.set(x, y, z, PURPLE_TILE);
                    } else if (y == BELFRY) {
                        pl.set(x, y, z, BRICK);
                    } else {
                        pl.set(x, y, z, Placer.air());
                    }
                }
            }
        }
        // Four doors at the ground, three wide: the bailey's to the south, a hall's on each other side.
        for (int t = -1; t <= 1; t++) {
            fill(pl, t, 1, KEEP, t, 3, KEEP, Placer.air());
            fill(pl, t, 1, -KEEP, t, 3, -KEEP, Placer.air());
            fill(pl, -KEEP, 1, t, -KEEP, 3, t, Placer.air());
            fill(pl, KEEP, 1, t, KEEP, 3, t, Placer.air());
        }
        // The stair in the south-east corner: east along the south wall, then north up the east wall to the sanctum.
        for (int i = 0; i < 5; i++) {
            step(pl, 2 + i, 1 + i, 6, Direction.EAST);
        }
        step(pl, 6, 6, 5, Direction.NORTH);
        step(pl, 6, 7, 4, Direction.NORTH);
        fill(pl, 2, SANCTUM, 6, 6, SANCTUM, 6, Placer.air());
        pl.set(6, SANCTUM, 5, Placer.air());
        // The sanctum's slits and the belfry's open arches, on every face.
        for (int t = -3; t <= 3; t += 3) {
            slit(pl, t, 9, KEEP, Direction.EAST);
            slit(pl, -KEEP, 9, t, Direction.NORTH);
            slit(pl, KEEP, 9, t, Direction.NORTH);
        }
        slit(pl, -4, 9, -KEEP, Direction.EAST);
        slit(pl, 4, 9, -KEEP, Direction.EAST);
        for (int t = -2; t <= 2; t++) {
            fill(pl, t, BELFRY + 2, KEEP, t, BELFRY + 4, KEEP, Placer.air());
            fill(pl, t, BELFRY + 2, -KEEP, t, BELFRY + 4, -KEEP, Placer.air());
            fill(pl, KEEP, BELFRY + 2, t, KEEP, BELFRY + 4, t, Placer.air());
            fill(pl, -KEEP, BELFRY + 2, t, -KEEP, BELFRY + 4, t, Placer.air());
        }
        // The ladder from the sanctum's north-west corner to the belfry.
        fill(pl, -6, SANCTUM + 1, -6, -6, BELFRY, -6,
                Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.EAST)));
        // An overhanging course under the roof, then the spire.
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) == 8) {
                    wall(pl, seed, x, KEEP_TOP - 1, z);
                    wall(pl, seed, x, KEEP_TOP, z);
                }
            }
        }
        spire(pl, 0, 0, 8, KEEP_TOP + 1, 3);
    }

    /** One step of the keep's stair, solid under it. */
    private static void step(Placer pl, int x, int y, int z, Direction up) {
        fill(pl, x, 1, z, x, y - 1, z, BRICK);
        pl.set(x, y, z, stair(pl, up));
    }

    /** A barred slit four blocks tall in a wall that runs along {@code along}. */
    private static void slit(Placer pl, int x, int y, int z, Direction along) {
        fill(pl, x, y, z, x, y + 3, z, SkyBuildings.fence(pl, Blocks.IRON_BARS, along, along.getOpposite()));
    }

    // ------------------------------------------------------------------------------------------------ the halls

    /** A lieutenant's hall: stone walls, a steep slate gable, a strip of purple tile to its far end, barred slits. */
    private static void hall(Placer pl, long seed, Wing w) {
        for (int a = KEEP + 1; a <= 16; a++) {
            for (int b = -4; b <= 4; b++) {
                int x = w.x(a, b);
                int z = w.z(a, b);
                boolean shell = a == 16 || Math.abs(b) == 4;
                pl.set(x, 0, z, b == 0 ? PURPLE_TILE : TILE);
                for (int y = 1; y <= WALK; y++) {
                    if (shell) {
                        wall(pl, seed, x, y, z);
                    } else {
                        pl.set(x, y, z, Placer.air());
                    }
                }
                // The gable: a course in from each side per block up, its end wall filled under it.
                int rise = 4 - Math.abs(b);
                for (int y = WALK + 1; y <= WALK + 1 + rise; y++) {
                    boolean roof = y == WALK + 1 + rise;
                    pl.set(x, y, z, roof ? ROOF : a == 16 ? stone(seed, x, y, z) : Placer.air());
                }
            }
            if (a == 10 || a == 13) {
                for (int side = -4; side <= 4; side += 8) {
                    fill(pl, w.x(a, side), 2, w.z(a, side), w.x(a, side), 4, w.z(a, side),
                            SkyBuildings.fence(pl, Blocks.IRON_BARS, w.out, w.out.getOpposite()));
                }
            }
        }
        // A lantern on a plinth each side of the middle.
        for (int side = -3; side <= 3; side += 6) {
            pl.set(w.x(11, side), 1, w.z(11, side), CHISEL);
            pl.set(w.x(11, side), 2, w.z(11, side), Blocks.SOUL_LANTERN.defaultBlockState());
        }
        switch (w) {
            case WEST -> chapel(pl, w);
            case EAST -> cellar(pl, w);
            case NORTH -> gaol(pl, w);
        }
    }

    /** The Confessor's chapel: pews facing an altar under a skull. */
    private static void chapel(Placer pl, Wing w) {
        for (int a = 9; a <= 12; a++) {
            for (int b = -2; b <= 2; b++) {
                if (b != 0 && a != 11) {
                    pl.set(w.x(a, b), 1, w.z(a, b), stair(pl, w.out.getOpposite()));
                }
            }
        }
        for (int b = -1; b <= 1; b++) {
            pl.set(w.x(15, b), 1, w.z(15, b), b == 0 ? CHISEL : PURPLE);
        }
        pl.set(w.x(15, 0), 2, w.z(15, 0), Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
    }

    /** The Cupbearer's cellar: vats along both walls, chains over them. */
    private static void cellar(Placer pl, Wing w) {
        for (int a = 9; a <= 13; a += 2) {
            for (int side = -3; side <= 3; side += 6) {
                if (a == 11) {
                    continue; // the lantern's plinth
                }
                pl.set(w.x(a, side), 1, w.z(a, side), Blocks.CAULDRON.defaultBlockState());
                fill(pl, w.x(a, side), 4, w.z(a, side), w.x(a, side), WALK, w.z(a, side), Blocks.CHAIN.defaultBlockState());
            }
        }
    }

    /** The Castellan's gaol: barred cells down both sides, bones in them. */
    private static void gaol(Placer pl, Wing w) {
        for (int a = 9; a <= 15; a++) {
            for (int side = -2; side <= 2; side += 4) {
                boolean door = a == 10 || a == 14;
                fill(pl, w.x(a, side), door ? 3 : 1, w.z(a, side), w.x(a, side), 3, w.z(a, side),
                        SkyBuildings.fence(pl, Blocks.IRON_BARS, w.out, w.out.getOpposite()));
            }
        }
        for (int side = -3; side <= 3; side += 6) {
            fill(pl, w.x(12, side), 1, w.z(12, side), w.x(12, side), 3, w.z(12, side), BRICK);
            pl.set(w.x(9, side), 1, w.z(9, side), Blocks.SKELETON_SKULL.defaultBlockState()
                    .setValue(SkullBlock.ROTATION, side > 0 ? 3 : 11));
            pl.set(w.x(14, side), 1, w.z(14, side), Blocks.BONE_BLOCK.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------------------------------------ who is home

    /** The throne and its treasury, the phylactery, the hall chests and the garrison. */
    private static void furnish(Placer pl, RandomSource rnd, IslandBuilding.Site site) {
        // The sanctum: a dais across the north end, steps up to it, the throne against the wall.
        fill(pl, -3, SANCTUM + 1, -6, 3, SANCTUM + 1, -4, PURPLE);
        for (int x = -3; x <= 3; x++) {
            pl.set(x, SANCTUM + 1, -3, stair(pl, Direction.NORTH));
        }
        fill(pl, 0, SANCTUM + 2, -6, 0, SANCTUM + 5, -6, CHISEL);
        // The seat is the throne itself where Exile Frontier is loaded: a lieutenant's Signet pressed into it calls
        // the Lich Lord, who is the Dread Lich (docs/bosses/28-dread-lich.md). It faces down the hall; the Pale Court rises behind it.
        BlockState seat = Placer.modBlock("exile_frontier:lich_throne", STAIRS);
        pl.set(0, SANCTUM + 2, -5, seat.getBlock() instanceof StairBlock ? stair(pl, Direction.NORTH)
                : seat.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                        ? seat.setValue(BlockStateProperties.HORIZONTAL_FACING, pl.turn(Direction.SOUTH)) : seat);
        fill(pl, -1, SANCTUM + 2, -6, -1, SANCTUM + 3, -6, PURPLE);
        fill(pl, 1, SANCTUM + 2, -6, 1, SANCTUM + 3, -6, PURPLE);
        pl.set(0, SANCTUM + 6, -6, Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
        for (int x = -6; x <= 6; x += 12) {
            pl.set(x, SANCTUM + 1, 0, CHISEL);
            pl.set(x, SANCTUM + 2, 0, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(Direction.SOUTH));
        pl.loot(-3, SANCTUM + 2, -6, chest, site.loot(), rnd);
        pl.loot(3, SANCTUM + 2, -6, chest, site.loot(), rnd);

        // The belfry: the phylactery on its plinth, a soul fire in each corner, seen through the arches from afar.
        pl.set(0, BELFRY + 1, 0, CHISEL);
        pl.set(0, BELFRY + 2, 0, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        for (int x = -4; x <= 4; x += 8) {
            for (int z = -4; z <= 4; z += 8) {
                pl.set(x, BELFRY + 1, z, Blocks.SOUL_SOIL.defaultBlockState());
                pl.set(x, BELFRY + 2, z, Blocks.SOUL_FIRE.defaultBlockState());
            }
        }

        // The great hall: lanterns, and two of the court's elder vampires on the door.
        for (int x = -5; x <= 5; x += 10) {
            pl.set(x, 1, -5, CHISEL);
            pl.set(x, 2, -5, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        post(pl, rnd, ADVANCED, -3, 1, 3, null);
        post(pl, rnd, ADVANCED, 3, 1, 2, null);

        // Each hall: its lieutenant at the far end, an elder and two of the court before him, a chest behind.
        String[] titles = {"confessor", "cupbearer", "castellan"};
        for (Wing w : Wing.values()) {
            Direction in = w.out.getOpposite();
            pl.loot(w.x(15, 3), 1, w.z(15, 3), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(in)),
                    HALLS.get(w.ordinal()), rnd);
            post(pl, rnd, BARON, w.x(14, 0), 1, w.z(14, 0), "entity.exile_wilderness.fortress." + titles[w.ordinal()]);
            post(pl, rnd, ADVANCED, w.x(12, 0), 1, w.z(12, 0), null);
            post(pl, rnd, VAMPIRE, w.x(11, -1), 1, w.z(11, -1), null);
            post(pl, rnd, VAMPIRE, w.x(11, 1), 1, w.z(11, 1), null);
        }
    }

    /** Posts one of the garrison at a local block, under a title if it holds an office. Nobody when Vampirism is absent. */
    private static void post(Placer pl, RandomSource rnd, ResourceLocation id, int x, int y, int z, String title) {
        Mob mob = pl.spawn(id, x, y, z, RandomSource.create(rnd.nextLong()));
        if (mob != null && title != null) {
            mob.setCustomName(Component.translatable(title));
        }
    }
}
