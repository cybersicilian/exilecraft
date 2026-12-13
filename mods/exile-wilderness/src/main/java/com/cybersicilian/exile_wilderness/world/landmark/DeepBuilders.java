package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.block.trap.Traps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * The deep kinds of the rebuilt vanilla structures (#157, docs/worldgen.md "Vanilla structures, rebuilt"). Each keeps
 * vanilla's loot tables, which the progression data pack remaps per act:
 * <ul>
 *   <li>{@link #oldWorkings}, for the mineshaft: an Artificer pit head over a timbered shaft, four galleries off its foot
 *   with their rails, the carts' loads left in chests, and a cave spider nest whose webs thicken before it;</li>
 *   <li>{@link #drownedResonator}, for the ocean monument: an Artificer hall of prismarine on the deep sea floor round a
 *   resonator column, its core of gold sealed under the floor, a sponge room, three elder guardians (the guardians
 *   come from the structure's spawn overrides);</li>
 *   <li>{@link #hushedCity}, for the ancient city: houses of deepslate round an empty plaza (the Warden's arena, #2292)
 *   in a cavern it carves for itself, the listening frame on the plaza's north side with the Sift's eight consoles
 *   before it (the way into the Sift is sung there), sensors and shriekers that warn before anything wakes, a keeper's
 *   house whose door is a dart trap that shows its faces.</li>
 * </ul>
 * The pack's traps warn before they fire (#1878): a dart trap's face shows, and a skull lies where the last one fell.
 */
final class DeepBuilders {
    private DeepBuilders() {
    }

    // ---------------------------------------------------------------- the mineshaft

    /** The galleries' floor, under the pit head's ground. */
    private static final int SHAFT = 24;

    /** Local frame: origin on the ground at the shaft's middle. */
    static void oldWorkings(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        int floor = -SHAFT;
        // 1. The pit head: a cobbled collar, a timber frame, a winch beam with its chain down the shaft.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) == 2) {
                    pl.set(x, -1, z, rnd.nextFloat() < 0.7f ? Blocks.COBBLESTONE.defaultBlockState()
                            : Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                }
            }
        }
        BlockState post = Blocks.SPRUCE_LOG.defaultBlockState();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                Ruin.fill(pl, 2 * sx, 0, 2 * sz, 2 * sx, 5, 2 * sz, post);
            }
        }
        BlockState beamX = pillar(pl, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.EAST);
        BlockState beamZ = pillar(pl, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), Direction.SOUTH);
        for (int i = -1; i <= 1; i++) {
            pl.set(i, 6, -2, beamX);
            pl.set(i, 6, 2, beamX);
            pl.set(-2, 6, i, beamZ);
            pl.set(2, 6, i, beamZ);
            pl.set(i, 6, 0, beamX); // the winch
        }
        BlockState chain = Blocks.CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        for (int y = 5; y >= -8; y--) {
            pl.set(0, y, 0, chain);
        }
        pl.set(1, 5, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        pl.set(-1, 6, 0, Ruin.verdigris(rnd)); // the order's copper band on the winch
        // 2. The shaft: three square, lined with planks, a ladder down its north wall.
        Ruin.clear(pl, -1, floor + 1, -1, 1, -1, 1);
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int y = floor + 1; y <= -2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean wall = Math.max(Math.abs(x), Math.abs(z)) == 2;
                    if (wall && (x == 0 && z == -2 || rnd.nextFloat() < 0.8f)) {
                        pl.set(x, y, z, plank);
                    }
                }
            }
            pl.set(0, y, -1, ladder);
        }
        // 3. Four galleries off the shaft's foot. One ends in the cave spiders' nest; the webs thicken toward it.
        int nest = rnd.nextInt(4);
        Direction[] ways = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int w = 0; w < 4; w++) {
            int dx = ways[w].getStepX();
            int dz = ways[w].getStepZ();
            int len = 12 + rnd.nextInt(7);
            BlockState rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
                    pl.turn(ways[w]).getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
            for (int j = 2; j <= len; j++) {
                for (int o = -1; o <= 1; o++) {
                    int x = dx * j - dz * o;
                    int z = dz * j + dx * o;
                    pl.set(x, floor, z, rnd.nextFloat() < 0.6f ? Blocks.STONE.defaultBlockState()
                            : rnd.nextBoolean() ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                    Ruin.clear(pl, x, floor + 1, z, x, floor + 3, z);
                    if (j % 4 == 0) {
                        if (o != 0) {
                            pl.set(x, floor + 1, z, Blocks.OAK_FENCE.defaultBlockState());
                            pl.set(x, floor + 2, z, Blocks.OAK_FENCE.defaultBlockState());
                        }
                        pl.set(x, floor + 3, z, Blocks.OAK_PLANKS.defaultBlockState());
                    }
                }
                if (rnd.nextFloat() < 0.75f) {
                    pl.set(dx * j, floor + 1, dz * j, rail);
                }
                if (j % 8 == 0) {
                    pl.set(dx * j + dz, floor + 2, dz * j - dx, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
                if (w == nest && j > len - 8) {
                    // The tell: strands at first, then a curtain the last few blocks before the nest.
                    float thick = (j - (len - 8)) / 9f;
                    for (int o = -1; o <= 1; o++) {
                        for (int y = 1; y <= 3; y++) {
                            if (rnd.nextFloat() < thick * 0.7f) {
                                pl.set(dx * j - dz * o, floor + y, dz * j + dx * o, Blocks.COBWEB.defaultBlockState());
                            }
                        }
                    }
                }
            }
            if (w == nest) {
                spawner(pl, dx * len, floor + 1, dz * len, EntityType.CAVE_SPIDER, rnd);
            } else {
                pl.loot(dx * len, floor + 1, dz * len, Blocks.CHEST.defaultBlockState()
                        .setValue(ChestBlock.FACING, pl.turn(ways[w].getOpposite())), BuiltInLootTables.ABANDONED_MINESHAFT, rnd);
            }
        }
    }

    // ---------------------------------------------------------------- the ocean monument

    /** Local frame: origin on the sea floor at the hall's middle; the door faces +z. */
    static void drownedResonator(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        BlockState brick = Blocks.PRISMARINE_BRICKS.defaultBlockState();
        BlockState dark = Blocks.DARK_PRISMARINE.defaultBlockState();
        BlockState water = pl.waterOver(0, 0) > 0 ? Blocks.WATER.defaultBlockState() : Placer.air();
        // 1. The platform and the core under it: eight gold blocks sealed in dark prismarine.
        Ruin.floor(pl, -14, -14, 14, 14, -1, brick, Blocks.PRISMARINE.defaultBlockState(), 8);
        Ruin.fill(pl, -3, -5, -3, 3, -2, 3, dark);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) {
                    pl.set(x, -3, z, Blocks.GOLD_BLOCK.defaultBlockState());
                }
            }
        }
        // 2. The hall: walls with a dark band, stepped roof, the inside flooded, the door south.
        for (int y = 0; y <= 8; y++) {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 12) {
                        boolean corner = Math.abs(x) == 12 && Math.abs(z) == 12;
                        pl.set(x, y, z, corner && y % 4 == 2 ? Blocks.SEA_LANTERN.defaultBlockState()
                                : y == 4 ? dark : rnd.nextFloat() < 0.85f ? brick : Blocks.PRISMARINE.defaultBlockState());
                    }
                }
            }
        }
        Ruin.fill(pl, -12, 9, -12, 12, 9, 12, dark);
        Ruin.fill(pl, -8, 10, -8, 8, 10, 8, brick);
        Ruin.fill(pl, -4, 11, -4, 4, 11, 4, dark);
        Ruin.fill(pl, -11, 0, -11, 11, 8, 11, water);
        Ruin.fill(pl, -1, 0, 12, 1, 3, 12, water);
        // 3. The resonator: a column through the roof, banded in the order's copper, a sea lantern on its crown.
        for (int y = 0; y <= 16; y++) {
            BlockState s = y % 5 == 4 ? Ruin.verdigris(rnd) : y > 11 ? brick : dark;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (y <= 11 || x == 0 || z == 0) {
                        pl.set(x, y, z, s);
                    }
                }
            }
        }
        pl.set(0, 17, 0, Blocks.SEA_LANTERN.defaultBlockState());
        // 4. The sponge room in the north-east corner: wet sponge hung from the ceiling between dark pillars.
        for (int x = 6; x <= 10; x++) {
            for (int z = -10; z <= -6; z++) {
                if (rnd.nextFloat() < 0.6f) {
                    pl.set(x, 8, z, Blocks.WET_SPONGE.defaultBlockState());
                }
            }
        }
        Ruin.fill(pl, 5, 0, -5, 5, 8, -5, dark);
        Ruin.fill(pl, 11, 0, -5, 11, 8, -5, dark);
        // 5. Its keepers: three elder guardians, only where the hall stands deep enough to swim in.
        if (pl.waterOver(0, 0) > 8) {
            pl.spawn(EntityType.ELDER_GUARDIAN, -7, 3, 0, rnd);
            pl.spawn(EntityType.ELDER_GUARDIAN, 7, 3, 2, rnd);
            pl.spawn(EntityType.ELDER_GUARDIAN, 0, 3, -8, rnd);
        }
    }

    // ---------------------------------------------------------------- the ancient city

    private static final int CAVERN = 22;
    /** The Sift's console (#3202); a row of chiseled deepslate when the Sift is not installed. */
    private static final String SIFT_CONSOLE = "the_sift:sonorous_deepslate";

    /** Local frame: origin on the cavern floor at the plaza's middle (the structure's floor_y); north is -z. */
    static void hushedCity(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        // 1. The cavern: a deepslate dome it carves for itself, so no cave breaks the city open.
        for (int x = -CAVERN; x <= CAVERN; x++) {
            for (int z = -CAVERN; z <= CAVERN; z++) {
                double r = Math.hypot(x, z) / CAVERN;
                if (r > 1) {
                    continue;
                }
                int top = 2 + (int) (13 * (1 - r * r));
                for (int y = -3; y <= 16; y++) {
                    if (y == -1) {
                        float f = rnd.nextFloat();
                        pl.set(x, y, z, f < 0.25f ? Blocks.SCULK.defaultBlockState() : f < 0.6f
                                ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.COBBLED_DEEPSLATE.defaultBlockState());
                    } else if (y < -1 || y > top || r > 0.95) {
                        pl.set(x, y, z, Blocks.DEEPSLATE.defaultBlockState());
                    } else {
                        pl.set(x, y, z, Placer.air());
                    }
                }
            }
        }
        // 2. The plaza, left empty: the Warden's arena when the bell calls it (#2292). The listening frame on its north.
        //    The Sift opens a closed rectangle of reinforced deepslate with an open middle (its PortalFrameScanner: 3 to
        //    23 a side), sung within 10 blocks of its eight consoles (#3202). So the frame has its sill on the floor, and
        //    the consoles stand two apart in a row before it, as in the Sift's own Ancient City centres, in their
        //    default (horn) mode as there.
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                pl.set(x, -1, z, Math.max(Math.abs(x), Math.abs(z)) == 6 ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                        : Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
        }
        BlockState frame = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
        Ruin.fill(pl, -4, 0, -9, -4, 8, -9, frame);
        Ruin.fill(pl, 4, 0, -9, 4, 8, -9, frame);
        Ruin.fill(pl, -4, 9, -9, 4, 9, -9, frame);
        Ruin.fill(pl, -4, -1, -9, 4, -1, -9, frame);
        BlockState console = Placer.modBlock(SIFT_CONSOLE, Blocks.CHISELED_DEEPSLATE);
        for (int x = -7; x <= 7; x += 2) {
            pl.set(x, 0, -7, console);
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                pl.set(6 * sx, 0, 6 * sz, Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
        // 3. Its watch: sensors on the ways in, a shrieker behind each. The shriek and the dark come before the Warden.
        int[][] watch = {{0, 9}, {9, 0}, {-9, 0}, {0, -12}};
        for (int[] w : watch) {
            pl.set(w[0], 0, w[1], Blocks.SCULK_SENSOR.defaultBlockState());
            int bx = w[0] + Integer.signum(w[0]);
            int bz = w[1] + Integer.signum(w[1]);
            pl.set(bx, -1, bz, Blocks.SCULK.defaultBlockState());
            pl.set(bx, 0, bz, Blocks.SCULK_SHRIEKER.defaultBlockState().setValue(SculkShriekerBlock.CAN_SUMMON, true));
        }
        // 4. The houses round it, doors toward the plaza. The keeper's house (the first) is trapped; the last is the ice box.
        int[][] houses = {{-12, 12}, {12, 12}, {-12, -12}, {12, -12}};
        for (int i = 0; i < houses.length; i++) {
            house(pl, rnd, houses[i][0], houses[i][1], i == 0, i == houses.length - 1);
        }
    }

    /** A deepslate house, seven square, door on the side toward the plaza (z = 0), a chest at its back wall. */
    private static void house(Placer pl, RandomSource rnd, int cx, int cz, boolean trapped, boolean icebox) {
        int s = Integer.signum(cz);
        for (int y = 0; y <= 5; y++) {
            for (int x = cx - 3; x <= cx + 3; x++) {
                for (int z = cz - 3; z <= cz + 3; z++) {
                    boolean wall = Math.max(Math.abs(x - cx), Math.abs(z - cz)) == 3;
                    if (y == 5) {
                        pl.set(x, y, z, Blocks.DEEPSLATE_TILES.defaultBlockState());
                    } else if (wall) {
                        pl.set(x, y, z, rnd.nextFloat() < 0.8f ? Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                                : Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState());
                    } else {
                        pl.set(x, y, z, Placer.air());
                    }
                }
            }
        }
        if (icebox) {
            Ruin.fill(pl, cx - 2, -1, cz - 2, cx + 2, -1, cz + 2, Blocks.PACKED_ICE.defaultBlockState());
        }
        int door = cz - 3 * s;
        pl.set(cx, 0, door, Placer.air());
        pl.set(cx, 1, door, Placer.air());
        pl.set(cx + 2, 0, cz, Blocks.CANDLE.defaultBlockState());
        pl.loot(cx, 0, cz + 2 * s, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, pl.turn(s > 0 ? Direction.NORTH : Direction.SOUTH)),
                icebox ? BuiltInLootTables.ANCIENT_CITY_ICE_BOX : BuiltInLootTables.ANCIENT_CITY, rnd);
        if (trapped) {
            // A plate in the doorway, a dart trap in each jamb facing it (their faces show), a skull before the door.
            pl.set(cx, 0, door, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
            dart(pl, cx - 1, 0, door, pl.turn(Direction.EAST));
            dart(pl, cx + 1, 0, door, pl.turn(Direction.WEST));
            pl.set(cx, 0, door - s, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        }
    }

    // ---------------------------------------------------------------- parts

    private static BlockState pillar(Placer pl, BlockState log, Direction local) {
        return log.setValue(RotatedPillarBlock.AXIS, pl.turn(local).getAxis());
    }

    private static void spawner(Placer pl, int x, int y, int z, EntityType<?> type, RandomSource rnd) {
        pl.set(x, y, z, Blocks.SPAWNER.defaultBlockState());
        BlockPos p = pl.world(x, y, z);
        if (pl.inside(p) && pl.level.getBlockEntity(p) instanceof SpawnerBlockEntity be) {
            be.setEntityId(type, rnd);
        }
    }

    /** A dart trap loaded with arrows, as the jungle temple's dispensers held. */
    private static void dart(Placer pl, int x, int y, int z, Direction facing) {
        pl.set(x, y, z, Traps.DART_TRAP.get().defaultBlockState().setValue(DispenserBlock.FACING, facing));
        ListTag items = new ListTag();
        for (int slot = 0; slot < 2; slot++) {
            CompoundTag stack = new CompoundTag();
            stack.putByte("Slot", (byte) slot);
            stack.putString("id", "minecraft:arrow");
            stack.putInt("count", 16);
            items.add(stack);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        pl.data(x, y, z, tag);
    }
}
