package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.world.decor.DecorStyles;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Starfall Observatory (Ian's reference): a round stone tower on a hilltop terrace under a verdigris copper dome,
 * half fallen in, a brass telescope still aimed through the slit, and a ruined arcade leading to it. Overgrown with
 * moss and vines; snowed on where it's cold. Inside: the last keeper's night log on a lectern, and the instruments.
 *
 * <p>Local frame: origin at the tower's centre on the ground, +z toward the arcade and the door, the dome slit and the
 * telescope facing -z.
 */
final class ObservatoryBuilder {
    static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/observatory"));
    static final int TERRACE = 11;
    static final int TOWER = 6;
    static final int WALL_TOP = 9;
    static final int DOME_BASE = 11;
    static final double DOME_R = 6.6;

    private ObservatoryBuilder() {
    }

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        // The side the dome and wall fell on, and how hard.
        double collapse = rnd.nextDouble() * Math.PI * 2;
        BlockState brass = Placer.modBlock("create:brass_block", Blocks.RAW_GOLD_BLOCK);
        BlockState casing = Placer.modBlock("create:andesite_casing", Blocks.POLISHED_ANDESITE);

        // 1. Clear the hilltop and lay the terrace, with footings down the slope.
        for (int x = -TERRACE; x <= TERRACE; x++) {
            for (int z = -TERRACE; z <= TERRACE + 5; z++) {
                double d = Math.hypot(x, z);
                boolean path = z > TOWER && Math.abs(x) <= 3;
                if (d > TERRACE + 0.5 && !path) {
                    continue;
                }
                for (int y = 0; y <= 24; y++) {
                    pl.set(x, y, z, Placer.air());
                }
                if (d > TERRACE - 1.5 && !path && rnd.nextFloat() < 0.35f) {
                    continue; // the terrace edge has crumbled away
                }
                pl.set(x, -1, z, stone(rnd));
                pl.footing(x, -1, z, Blocks.COBBLESTONE.defaultBlockState(), 14);
            }
        }

        // 2. The tower: a ring of wall with arched windows and a door toward the arcade; one side fallen lower.
        for (int x = -TOWER - 1; x <= TOWER + 1; x++) {
            for (int z = -TOWER - 1; z <= TOWER + 1; z++) {
                double d = Math.hypot(x, z);
                if (d < TOWER - 0.5 || d >= TOWER + 0.5) {
                    if (d < TOWER - 0.5) {
                        pl.set(x, -1, z, (x + z) % 2 == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                    }
                    continue;
                }
                double fall = fallen(Math.atan2(z, x), collapse);
                int top = WALL_TOP - (int) Math.round(fall * 5) - (rnd.nextFloat() < 0.2f ? 1 : 0);
                for (int y = 0; y <= top; y++) {
                    if (opening(x, y, z)) {
                        continue;
                    }
                    pl.set(x, y, z, y == top && top == WALL_TOP ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : stone(rnd));
                }
                if (top == WALL_TOP) {
                    pl.set(x, WALL_TOP + 1, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                }
            }
        }

        // 3. The dome: verdigris copper panels on grate ribs, a slit toward -z, and a fallen-in breach on the collapse side.
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = DOME_BASE; y <= DOME_BASE + 7; y++) {
                    double dy = y - DOME_BASE;
                    double d = Math.sqrt(x * x + z * z + dy * dy);
                    if (d < DOME_R - 1 || d > DOME_R) {
                        continue;
                    }
                    if (Math.abs(x) <= 1 && z < 1 && dy >= 1) {
                        continue; // the observing slit
                    }
                    double a = Math.atan2(z, x);
                    double fall = fallen(a, collapse);
                    if (fall > 0.15 && rnd.nextFloat() < fall * 1.4f) {
                        continue; // the breach
                    }
                    if (Math.hypot(x, z) < TOWER - 0.5 && fall > 0.05 && y < DOME_BASE + 1) {
                        continue;
                    }
                    boolean rib = Math.abs(Math.sin(a * 4)) < 0.22 || y == DOME_BASE;
                    if (!rib && dy > 2 && rnd.nextFloat() < 0.18f) {
                        continue; // a missing panel
                    }
                    pl.set(x, y, z, rib ? Blocks.OXIDIZED_COPPER_GRATE.defaultBlockState() : copper(rnd));
                }
            }
        }
        // The fallen panels lie on the floor and the terrace below the breach.
        double cx = Math.cos(collapse);
        double cz = Math.sin(collapse);
        for (int i = 0; i < 14; i++) {
            int x = (int) Math.round(cx * (2 + rnd.nextInt(9)) + rnd.nextInt(5) - 2);
            int z = (int) Math.round(cz * (2 + rnd.nextInt(9)) + rnd.nextInt(5) - 2);
            if (Math.hypot(x, z) < TERRACE - 1 && Math.hypot(x, z) > 1.5) {
                pl.set(x, 0, z, rnd.nextBoolean() ? copper(rnd) : Blocks.OXIDIZED_CUT_COPPER_SLAB.defaultBlockState());
            }
        }

        // 4. The telescope: a brass tube on a stone mount, still aimed up through the slit.
        pl.set(0, 0, 0, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        pl.set(0, 1, 0, casing);
        pl.set(0, 2, 0, casing);
        double elev = Math.toRadians(32 + rnd.nextInt(10));
        for (int t = -2; t <= 10; t++) {
            int y = 3 + (int) Math.round(t * Math.sin(elev));
            int z = -(int) Math.round(t * Math.cos(elev));
            pl.set(0, y, z, t == 10 ? Blocks.TINTED_GLASS.defaultBlockState() : brass);
            if (t >= 0 && t < 6) {
                pl.set(0, y + 1, z, brass); // the wider barrel near the mount
            }
            if (t == -2) {
                pl.set(0, y + 1, z, Blocks.LIGHTNING_ROD.defaultBlockState()); // the eyepiece
            }
        }

        // 5. Inside: the keeper's lectern and log, the instruments chest, shelves and candles.
        Direction toCentre = pl.turn(Direction.EAST);
        place(pl, 3, 0, -2, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, toCentre.getOpposite())
                .setValue(LecternBlock.HAS_BOOK, true));
        BlockPos lectern = pl.world(3, 0, -2);
        if (pl.inside(lectern) && pl.level.getBlockEntity(lectern) instanceof LecternBlockEntity be) {
            be.setBook(LandmarkLore.observatoryLog(piece, RandomSource.create(piece.seed)));
        }
        pl.loot(-3, 0, -2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), LOOT, rnd);
        BlockState shelf = pl.decor(DecorStyles.SCHOLAR, "shelf", Direction.EAST, rnd, Blocks.BOOKSHELF.defaultBlockState());
        pl.set(-4, 0, 1, shelf);
        pl.set(-4, 1, 1, rnd.nextBoolean() ? shelf : Blocks.CHISELED_BOOKSHELF.defaultBlockState());
        pl.set(-4, 0, 2, shelf);
        pl.furnish(DecorStyles.SCHOLAR, "books", -4, 2, 1, null, rnd);
        pl.decor(DecorStyles.SCHOLAR, "lamp_table", -3, 0, 2, null, rnd,
                Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 1 + rnd.nextInt(3)));
        pl.set(2, 0, 3, Placer.modBlock("exile_core:drawing_bench", Blocks.BARREL)); // the chart table (#3215)
        pl.furnish(DecorStyles.SCHOLAR, "chair", 2, 0, 2, Direction.SOUTH, rnd);
        pl.furnish(DecorStyles.SCHOLAR, "instrument", 1, 0, 3, Direction.NORTH, rnd);
        pl.furnish(DecorStyles.SCHOLAR, "rug", 0, 0, 0, null, rnd);
        pl.furnish(DecorStyles.SCHOLAR, "clock", -4, 0, -1, Direction.EAST, rnd);
        for (int i = 0; i < 5; i++) {
            pl.set(rnd.nextInt(9) - 4, 5 + rnd.nextInt(4), rnd.nextInt(9) - 4, Blocks.COBWEB.defaultBlockState());
        }

        // 6. The arcade: two bays of arches from the door toward +z, the far one broken.
        for (int bay = 0; bay < 2; bay++) {
            int z = 9 + bay * 4;
            int broken = bay == 1 ? 1 + rnd.nextInt(3) : 0;
            for (int side = -1; side <= 1; side += 2) {
                int h = 5 - (bay == 1 && rnd.nextBoolean() ? broken : 0);
                for (int y = 0; y < h; y++) {
                    pl.set(3 * side, y, z, stone(rnd));
                }
                if (h == 5) {
                    pl.set(2 * side, 4, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                            .setValue(StairBlock.FACING, pl.turn(side < 0 ? Direction.WEST : Direction.EAST))
                            .setValue(StairBlock.HALF, Half.TOP));
                }
            }
            if (broken == 0) {
                for (int x = -3; x <= 3; x++) {
                    pl.set(x, 5, z, stone(rnd));
                }
            } else {
                for (int x = -3; x <= -3 + broken; x++) {
                    pl.set(x, 5, z, stone(rnd));
                }
            }
            for (int x = -2; x <= 2; x++) {
                pl.set(x, -1, z, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        // Steps down from the path's end.
        for (int x = -2; x <= 2; x++) {
            pl.set(x, -1, 16, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, pl.turn(Direction.NORTH)));
            pl.footing(x, -1, 16, Blocks.COBBLESTONE.defaultBlockState(), 10);
        }

        // 7. Overgrowth: moss and lichen, vines down the walls, snow where it's cold.
        for (int x = -TERRACE; x <= TERRACE; x++) {
            for (int z = -TERRACE; z <= TERRACE + 5; z++) {
                for (int y = -1; y <= DOME_BASE + 7; y++) {
                    BlockPos p = pl.world(x, y, z);
                    if (!pl.inside(p)) {
                        continue;
                    }
                    BlockState s = pl.level.getBlockState(p);
                    if (s.isAir() || !s.isSolid()) {
                        continue;
                    }
                    BlockPos up = p.above();
                    boolean openAbove = pl.inside(up) && pl.level.getBlockState(up).isAir();
                    if (openAbove && pl.level.canSeeSky(up) && pl.level.getBiome(up).value().coldEnoughToSnow(up)) {
                        if (rnd.nextFloat() < 0.75f) {
                            pl.level.setBlock(up, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + rnd.nextInt(2)), 2);
                        }
                        continue;
                    }
                    if (openAbove && y <= 0 && rnd.nextFloat() < 0.22f) {
                        pl.level.setBlock(up, Blocks.MOSS_CARPET.defaultBlockState(), 2);
                    }
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        BlockPos side = p.relative(d);
                        if (!pl.inside(side) || !pl.level.getBlockState(side).isAir()) {
                            continue;
                        }
                        boolean indoors = Math.hypot(x, z) < TOWER - 0.5;
                        float chance = indoors ? 0.04f : 0.07f;
                        if (rnd.nextFloat() < chance) {
                            BlockState plant = indoors
                                    ? Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false)
                                            .setValue(VineBlock.getPropertyForFace(d.getOpposite()), true)
                                    : Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(d.getOpposite()), true);
                            pl.level.setBlock(side, plant, 2);
                        }
                    }
                }
            }
        }
    }

    /** How fallen the structure is at this angle: 1 at the collapse side, 0 a quarter turn away. */
    private static double fallen(double angle, double collapse) {
        double diff = Math.abs(Math.atan2(Math.sin(angle - collapse), Math.cos(angle - collapse)));
        return Math.max(0, 1 - diff / (Math.PI / 2));
    }

    private static boolean opening(int x, int y, int z) {
        // Door toward +z (three wide, four high), arched windows at the other three quarters.
        if (z > 0 && Math.abs(x) <= 1 && y <= 3) {
            return true;
        }
        boolean window = (Math.abs(x) <= 0 && z < 0) || (Math.abs(z) <= 0 && x != 0);
        return window && y >= 3 && y <= 5;
    }

    private static void place(Placer pl, int x, int y, int z, BlockState s) {
        pl.set(x, y, z, s);
    }

    private static BlockState stone(RandomSource rnd) {
        float f = rnd.nextFloat();
        if (f < 0.45f) {
            return Blocks.STONE_BRICKS.defaultBlockState();
        } else if (f < 0.68f) {
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        } else if (f < 0.9f) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }
        return Blocks.COBBLESTONE.defaultBlockState();
    }

    private static BlockState copper(RandomSource rnd) {
        float f = rnd.nextFloat();
        if (f < 0.45f) {
            return Blocks.OXIDIZED_COPPER.defaultBlockState();
        } else if (f < 0.75f) {
            return Blocks.WEATHERED_COPPER.defaultBlockState();
        } else if (f < 0.92f) {
            return Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
        }
        return Blocks.WEATHERED_CUT_COPPER.defaultBlockState();
    }
}
