package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.trap.Traps;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The star tomb (#1196; Ian, 2026-11-30: "a pyramid that is trap filled and has loot"): the Artificers buried a fallen
 * star that would not stop ringing under the desert, so the Hollow Star could not hear it, and walled the way down with
 * traps. A stepped sandstone pyramid stands over an entry hall; from it one stair winds down round the tomb, five flights
 * and twenty-five blocks, past four traps, each with a tell a careful player reads before it fires; at the bottom, the
 * star chamber: the star packed round with wool to muffle it, its bell still hung over it, and the order's chests.
 *
 * <p>The traps are the pack's own (#1878) and fire on plates beside them, with no redstone to break: a dart run (plates
 * across the floor, traps in both walls: their faces are the tell), a watching eye (a warding eye stares at a plate; a
 * murder hole above it is the tell), a pit under iron trapdoors (opened by the plate before them; the iron floor is the
 * tell; a ladder climbs out), and a fire run (fire charges, the walls scorched black round the traps).
 *
 * <p>The chamber is sealed, and the way in is the star chart (#3429): three stars are set in the entry hall's ceiling,
 * and the one that fell is amethyst. At the stair's foot three levers stand by three iron hatches under the same three
 * stars, carved on the sealed wall. Each lever opens its own hatch: the fallen star's drops to a crawl under the seal
 * and up into the chamber; the others open on a dead-end pit of dripstone (look down first: the points are the tell)
 * and loose the dart trap set face-up in the floor behind the lever (its face shows; the fallen star's is unloaded).
 * Which star fell is the tomb's own, so the chart is read each time.
 *
 * <p>There is a second way in, and it is not a safe one (#1196, #3454): Hollowed robbers cut a shaft from the
 * pyramid's first ledge on its west side, a black banner and their spoil beside the hole, down to the fourth flight.
 * It passes the dart run, the eye and the pit, and comes out before the fire run, where the robbers lie: their skulls
 * are that trap's tell. They never reached the seal, so the chart still has to be read.
 *
 * <p>Local frame: origin on the sand at the pyramid's centre; the door faces +z.
 */
final class StarTombBuilder {
    /** The winding stair: its corners and each flight's length; five steps down at the head of every flight. */
    private static final int[][] PATH = {{0, -10}, {10, -10}, {10, 10}, {-10, 10}, {-10, -10}, {0, -10}};
    private static final int STEPS = 5;
    private static final int TOP = -1;
    private static final int BOTTOM = TOP - STEPS * (PATH.length - 1);

    private StarTombBuilder() {
    }

    /** Where the chart's three stars stand, east to west: in the hall's ceiling, and over the hatches at the stair's foot. */
    private static final int[] STARS = {-4, -2, 0};

    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        int fallen = STARS[rnd.nextInt(STARS.length)]; // drawn first: every chunk's replay of the build agrees on it
        pyramid(pl, rnd);
        // Solid ground round the tomb, so the stair is cut in rock and no cave breaks into it.
        Ruin.fill(pl, -13, BOTTOM - 4, -13, 13, -3, 13, Blocks.SANDSTONE.defaultBlockState());
        hall(pl, rnd, fallen);
        int y = TOP;
        for (int s = 0; s + 1 < PATH.length; s++) {
            int dx = Integer.signum(PATH[s + 1][0] - PATH[s][0]);
            int dz = Integer.signum(PATH[s + 1][1] - PATH[s][1]);
            int n = Math.abs(PATH[s + 1][0] - PATH[s][0]) + Math.abs(PATH[s + 1][1] - PATH[s][1]);
            for (int j = 0; j <= n; j++) {
                if (j >= 1 && j <= STEPS) {
                    y--;
                }
                corridor(pl, PATH[s][0] + dx * j, y, PATH[s][1] + dz * j, j >= 1 && j <= STEPS);
            }
            Flight f = new Flight(pl, PATH[s][0], PATH[s][1], dx, dz, y);
            switch (s) {
                case 0 -> darts(f, 8, "minecraft:arrow", false);
                case 1 -> eye(f, 12);
                case 2 -> pit(f, 12);
                case 3 -> {
                    darts(f, 11, "minecraft:fire_charge", true);
                    darts(f, 15, "minecraft:arrow", false);
                }
                default -> {
                }
            }
        }
        chamber(pl, rnd);
        seal(pl, fallen);
        robbersDig(pl);
    }

    /** The robbers' shaft: one column west of the fourth flight's wall, and where it breaks into that flight. */
    private static final int DIG_X = -13, DIG_Z = 3;

    /**
     * The dead Hollowed robbers' dig (#1196, #3454). A hole in the first ledge of the west face ({@link #DIG_X},
     * {@link #DIG_Z}), a step of spoil below it and a heap beside it, and the Star's black banner planted by the hole:
     * that is what shows from outside. A ladder goes down the shaft's east wall to the fourth flight's level, where
     * the wall is broken through into the stair two cells before the fire run. Rubble from the breach lies in the
     * corridor, and the robbers lie where the fire caught them: two skulls short of the plates, one past them.
     * Nothing here is loot; the tunnel saves three traps and costs none of the chart.
     */
    private static void robbersDig(Placer pl) {
        int floor = TOP - STEPS * 4; // the fourth flight's floor
        Ruin.clear(pl, DIG_X, floor + 1, DIG_Z, DIG_X, 1, DIG_Z);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.WEST));
        for (int y = floor + 3; y <= 1; y++) {
            pl.set(DIG_X, y, DIG_Z, ladder);
        }
        Ruin.clear(pl, DIG_X + 1, floor + 1, DIG_Z, DIG_X + 1, floor + 2, DIG_Z); // the breach in the stair's wall
        // Outside: a step cut from spoil, the heap, and the banner.
        pl.set(DIG_X - 1, 0, DIG_Z, Blocks.SANDSTONE.defaultBlockState());
        pl.set(DIG_X, 2, DIG_Z + 1, Blocks.SANDSTONE.defaultBlockState());
        pl.set(DIG_X + 1, 2, DIG_Z + 1, Blocks.SAND.defaultBlockState());
        pl.set(DIG_X + 1, 2, DIG_Z - 1, Blocks.BLACK_BANNER.defaultBlockState().setValue(BannerBlock.ROTATION, 4));
        // Inside: the wall's rubble, and the robbers.
        pl.set(DIG_X + 2, floor + 1, DIG_Z + 1, Blocks.SANDSTONE_SLAB.defaultBlockState());
        pl.set(-10, floor + 1, 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 3));
        pl.set(-11, floor + 1, 0, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 14));
        pl.set(-9, floor + 1, -3, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 9));
    }

    /** Eight tiers, two high, each two in from the one below; the lowest sits in the sand. Verdigris cap and spire. */
    private static void pyramid(Placer pl, RandomSource rnd) {
        for (int i = 0; i <= 7; i++) {
            int h = 15 - 2 * i;
            for (int y = -2 + 2 * i; y <= -1 + 2 * i; y++) {
                for (int x = -h; x <= h; x++) {
                    for (int z = -h; z <= h; z++) {
                        boolean face = Math.abs(x) == h || Math.abs(z) == h;
                        boolean lip = face && y == -1 + 2 * i;
                        if (lip && rnd.nextFloat() < 0.05f * i) {
                            pl.set(x, y, z, Blocks.SAND.defaultBlockState());
                        } else {
                            pl.set(x, y, z, lip ? Blocks.CUT_SANDSTONE.defaultBlockState() : sandstone(rnd));
                        }
                    }
                }
            }
        }
        Ruin.fill(pl, -1, 14, -1, 1, 14, 1, Ruin::verdigris, rnd);
        pl.set(0, 15, 0, Blocks.OXIDIZED_CUT_COPPER.defaultBlockState());
        pl.set(0, 16, 0, Blocks.LIGHTNING_ROD.defaultBlockState());
    }

    /** The entry hall at ground level, the door passage south to the face, and the passage north to the stair's head. */
    private static void hall(Placer pl, RandomSource rnd, int fallen) {
        Ruin.clear(pl, -5, 0, -5, 5, 4, 5);
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) == 3;
                pl.set(x, -1, z, ring ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int y = 0; y <= 4; y++) {
                    pl.set(4 * sx, y, 4 * sz, y == 4 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState());
                }
            }
        }
        Ruin.clear(pl, -1, 0, 6, 1, 2, 16);
        Ruin.fill(pl, -1, -1, 6, 1, -1, 16, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        for (int x = -2; x <= 2; x++) {
            pl.set(x, 3, 13, Ruin.verdigris(rnd)); // the lintel, banded in copper
        }
        Ruin.clear(pl, -1, 0, -8, 1, 2, -6);
        Ruin.fill(pl, -1, -1, -8, 1, -1, -6, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        pl.set(0, 3, -6, Blocks.CHISELED_SANDSTONE.defaultBlockState()); // the order's mark over the way down
        for (int x : STARS) { // the star chart: three stars in the ceiling, the fallen one amethyst
            pl.set(x, 5, 0, x == fallen ? Blocks.AMETHYST_BLOCK.defaultBlockState() : Blocks.CHISELED_SANDSTONE.defaultBlockState());
        }
    }

    /** One cell of the stair, three wide: floor, three of air (four on a step down, for headroom), lit now and then. */
    private static void corridor(Placer pl, int cx, int floor, int cz, boolean step) {
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                pl.set(x, floor, z, step ? Blocks.CUT_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                Ruin.clear(pl, x, floor + 1, z, x, floor + (step ? 4 : 3), z);
            }
        }
    }

    /** A flat run of one flight: where it starts, which way it runs, and its floor. */
    private record Flight(Placer pl, int x0, int z0, int dx, int dz, int floor) {
        /** The local x of the cell j along and o across (o > 0 to the run's left). */
        int x(int j, int o) {
            return x0 + dx * j - dz * o;
        }

        int z(int j, int o) {
            return z0 + dz * j + dx * o;
        }

        /** The local direction pointing across the run toward side o (+1 or -1). */
        Direction across(int o) {
            return dir(-dz * o, dx * o);
        }

        Direction along() {
            return dir(dx, dz);
        }
    }

    private static Direction dir(int x, int z) {
        return x > 0 ? Direction.EAST : x < 0 ? Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** Plates across the floor at j, a loaded trap in each wall beside the edge plates, facing in. */
    private static void darts(Flight f, int j, String load, boolean scorched) {
        for (int o = -1; o <= 1; o++) {
            f.pl.set(f.x(j, o), f.floor, f.z(j, o), Blocks.CHISELED_SANDSTONE.defaultBlockState());
            f.pl.set(f.x(j, o), f.floor + 1, f.z(j, o), Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        }
        for (int o = -2; o <= 2; o += 4) {
            int x = f.x(j, o);
            int z = f.z(j, o);
            f.pl.set(x, f.floor + 1, z, Traps.DART_TRAP.get().defaultBlockState()
                    .setValue(DispenserBlock.FACING, f.pl.turn(f.across(-Integer.signum(o)))));
            load(f.pl, x, f.floor + 1, z, load);
            if (scorched) {
                for (int k = -1; k <= 1; k++) {
                    f.pl.set(f.x(j + k, o), f.floor + 2, f.z(j + k, o), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                }
            }
        }
    }

    private static void load(Placer pl, int x, int y, int z, String item) {
        ListTag items = new ListTag();
        for (int slot = 0; slot < 3; slot++) {
            CompoundTag stack = new CompoundTag();
            stack.putByte("Slot", (byte) slot);
            stack.putString("id", item);
            stack.putInt("count", 16);
            items.add(stack);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        pl.data(x, y, z, tag);
    }

    /**
     * A warding eye in the left wall at j stares at the plate beside it; its pulse comes out of its back into the block
     * behind, which wakes the dart trap over that block, firing through a murder hole in the wall above the eye.
     */
    private static void eye(Flight f, int j) {
        f.pl.set(f.x(j, 1), f.floor + 1, f.z(j, 1), Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        f.pl.set(f.x(j, 2), f.floor + 1, f.z(j, 2), Traps.WARDING_EYE.get().defaultBlockState()
                .setValue(ObserverBlock.FACING, f.pl.turn(f.across(-1))));
        f.pl.set(f.x(j, 3), f.floor + 1, f.z(j, 3), Blocks.SANDSTONE.defaultBlockState());
        f.pl.set(f.x(j, 3), f.floor + 2, f.z(j, 3), Traps.DART_TRAP.get().defaultBlockState()
                .setValue(DispenserBlock.FACING, f.pl.turn(f.across(-1))));
        load(f.pl, f.x(j, 3), f.floor + 2, f.z(j, 3), "minecraft:arrow");
        f.pl.set(f.x(j, 2), f.floor + 2, f.z(j, 2), Blocks.AIR.defaultBlockState());
    }

    /**
     * Plates across the floor at j - 1 and iron trapdoors over a five-deep pit at j: the plate opens the trapdoor in
     * front of it. Dripstone at the bottom, a ladder up the far side.
     */
    private static void pit(Flight f, int j) {
        for (int o = -1; o <= 1; o++) {
            f.pl.set(f.x(j - 1, o), f.floor + 1, f.z(j - 1, o), Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
            int x = f.x(j, o);
            int z = f.z(j, o);
            for (int y = f.floor - 5; y <= f.floor; y++) {
                f.pl.set(x, y, z, Blocks.AIR.defaultBlockState());
            }
            f.pl.set(x, f.floor - 6, z, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
            f.pl.set(x, f.floor - 5, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                    .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP));
            f.pl.set(x, f.floor, z, Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(TrapDoorBlock.HALF, Half.TOP)
                    .setValue(TrapDoorBlock.FACING, f.pl.turn(f.along())));
        }
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.pl.turn(dir(-f.dx, -f.dz)));
        for (int y = f.floor - 4; y <= f.floor - 1; y++) {
            f.pl.set(f.x(j, 0), y, f.z(j, 0), ladder);
        }
    }

    /**
     * The star chamber at the stair's foot, under the hall: the star (crying obsidian set with amethyst) in a bed of
     * wool laid round it to muffle it, its bell hung from the roof above, four chests of the order's along the walls.
     * One of them is the star's own ({@link #STAR_CHEST}): what only this tomb gives.
     */
    private static void chamber(Placer pl, RandomSource rnd) {
        Ruin.clear(pl, -6, BOTTOM + 1, -6, 6, BOTTOM + 7, 6);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                int r = Math.max(Math.abs(x), Math.abs(z));
                pl.set(x, BOTTOM, z, r <= 2 ? Blocks.WHITE_WOOL.defaultBlockState() : r == 3
                        ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                pl.set(x, BOTTOM + 1, z, Math.abs(x) + Math.abs(z) == 2 ? Blocks.WHITE_WOOL.defaultBlockState()
                        : Blocks.CRYING_OBSIDIAN.defaultBlockState());
            }
        }
        pl.set(0, BOTTOM + 2, 0, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        pl.set(0, BOTTOM + 3, 0, Blocks.AMETHYST_CLUSTER.defaultBlockState());
        pl.set(0, BOTTOM + 8, 0, Blocks.SANDSTONE.defaultBlockState());
        pl.set(0, BOTTOM + 7, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                .setValue(BellBlock.FACING, pl.turn(Direction.SOUTH)));
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                pl.loot(5 * sx, BOTTOM + 1, 5 * sz, Blocks.CHEST.defaultBlockState()
                        .setValue(ChestBlock.FACING, pl.turn(sz < 0 ? Direction.SOUTH : Direction.NORTH)),
                        sx > 0 && sz < 0 ? STAR_CHEST : BuiltInLootTables.DESERT_PYRAMID, rnd);
                pl.set(6 * sx, BOTTOM + 1, 6 * sz, Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
    }

    /**
     * The seal between the stair's foot and the chamber (#3429): a dressed wall where the passage would be, the chart's
     * three stars carved on it, and under each a lever on the floor beside an iron hatch. A lever powers the floor
     * block it stands on, which opens the hatch on one side of it and wakes the dart trap in the floor on the other,
     * and no other lever's. Under the fallen star's hatch a ladder goes down three, a crawl runs under the wall, and a
     * ladder climbs out through the chamber's floor; its dart trap is empty. Under the others: a pit on dripstone with
     * a ladder out, and a loaded trap. The open hatch over a ladder is climbed as part of it, so every shaft lets out.
     */
    private static void seal(Placer pl, int fallen) {
        Ruin.fill(pl, -5, BOTTOM + 1, -8, 1, BOTTOM + 3, -8, Blocks.CUT_SANDSTONE.defaultBlockState());
        BlockState down = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.SOUTH));
        for (int x : STARS) {
            pl.set(x, BOTTOM + 3, -8, Blocks.CHISELED_SANDSTONE.defaultBlockState());
            pl.set(x, BOTTOM + 1, -10, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                    .setValue(LeverBlock.FACING, pl.turn(Direction.SOUTH)));
            pl.set(x, BOTTOM, -9, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                    .setValue(TrapDoorBlock.FACING, pl.turn(Direction.SOUTH)));
            pl.set(x, BOTTOM, -11, Traps.DART_TRAP.get().defaultBlockState().setValue(DispenserBlock.FACING, Direction.UP));
            if (x != fallen) {
                load(pl, x, BOTTOM, -11, "minecraft:arrow");
            }
            if (x == fallen) {
                for (int y = BOTTOM - 3; y <= BOTTOM - 1; y++) {
                    pl.set(x, y, -9, down);
                }
                Ruin.clear(pl, x, BOTTOM - 3, -8, x, BOTTOM - 2, -6);
                BlockState up = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, pl.turn(Direction.NORTH));
                for (int y = BOTTOM - 3; y <= BOTTOM; y++) {
                    pl.set(x, y, -5, up);
                }
            } else {
                pl.set(x, BOTTOM - 4, -9, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
                pl.set(x, BOTTOM - 3, -9, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                        .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP));
                for (int y = BOTTOM - 2; y <= BOTTOM - 1; y++) {
                    pl.set(x, y, -9, down);
                }
            }
        }
    }

    /**
     * The star chamber's own chest (#3429, docs/progression/terraria/structures.md § Loot): the desert pyramid's table,
     * and always one movement accessory (Cloud in a Bottle, Helium Flamingo, Aqua-Dashers or Bunny Hoppers) and a
     * Spirit Orb. A find rolls per player, so each who reaches the chamber takes one.
     */
    static final ResourceKey<LootTable> STAR_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/star_tomb_chamber"));

    private static BlockState sandstone(RandomSource rnd) {
        float f = rnd.nextFloat();
        return f < 0.7f ? Blocks.SANDSTONE.defaultBlockState() : f < 0.9f ? Blocks.SMOOTH_SANDSTONE.defaultBlockState()
                : Blocks.CUT_SANDSTONE.defaultBlockState();
    }
}
