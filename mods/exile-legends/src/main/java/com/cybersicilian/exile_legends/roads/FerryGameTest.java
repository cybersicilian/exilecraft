package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1968: a traveller whose road crosses wide water rows it in a boat and steps ashore on the far side; it is never seen
 * standing or swimming in open water, and its boat goes when it lands. The template is 24 blocks of air over the
 * test floor; each test digs 16 blocks of water two deep across it, with land at both ends, and walls the whole crossing
 * in two blocks high (a pond it could walk round, a traveller rightly walks round). Both tests take sky access: a
 * roofed test has a barrier ceiling, and a walker is set down on the highest block, so it would walk the roof.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FerryGameTest {
    /** The water runs from x = 4 to 19 of the template; well inside it, a traveller must be afloat. */
    private static final int WATER_FROM = 4, WATER_TO = 19, OPEN_FROM = 7, OPEN_TO = 17;
    /** The template's length and width; the walls stand just outside them. */
    private static final int LENGTH = 24, WIDTH = 5;

    private FerryGameTest() {
    }

    @GameTest(template = "ferry_crossing", timeoutTicks = 900, skyAccess = true)
    public static void aTravellerRowsAcrossWideWaterAndStepsAshore(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        crossing(h);
        Traveler t = traveller(h, 1);
        TravelerEntity w = RoadsManager.spawn(level, t, t.fromX, t.fromZ);
        if (w == null) {
            h.fail("the traveller could not be put on the road");
            return;
        }
        Seen seen = new Seen();
        h.onEachTick(() -> {
            if (w.isRemoved()) {
                if (seen.removed == null) seen.removed = w.getRemovalReason() + " at tick " + h.getTick();
                return;
            }
            double x = x(h, w);
            boolean boat = Ferry.boat(w) != null;
            seen.afloat |= boat;
            seen.wet |= w.isInWater();
            seen.furthest = Math.max(seen.furthest, x);
            if (x > OPEN_FROM && x < OPEN_TO && !boat && w.isInWater()) {
                h.fail("the traveller is in open water without a boat: " + state(h, w));
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(seen.afloat, "the traveller never put a boat in: " + state(h, w) + "; " + seen);
            h.assertTrue(x(h, w) > WATER_TO && !w.isPassenger(), "not ashore on the far side yet: " + state(h, w));
            h.assertEntityNotPresent(EntityType.BOAT);
            RoadsManager.takeAway(level, t.id, w);
        });
    }

    /** Set down on open water (as a stuck walker is stepped on down the road), a traveller puts a boat in at once. */
    @GameTest(template = "ferry_crossing", timeoutTicks = 100, skyAccess = true)
    public static void aTravellerSetDownOnOpenWaterPutsABoatIn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        crossing(h);
        Traveler t = traveller(h, 10);
        TravelerEntity w = RoadsManager.spawn(level, t, t.fromX, t.fromZ);
        if (w == null) {
            h.fail("the traveller could not be put on the road");
            return;
        }
        h.succeedWhen(() -> {
            h.assertTrue(!w.isRemoved(), "the traveller was taken off the road: " + w.getRemovalReason());
            h.assertTrue(Ferry.boat(w) != null, "no boat yet: " + state(h, w));
            RoadsManager.takeAway(level, t.id, w);
        });
    }

    /** What one walker was seen doing over the test. */
    private static final class Seen {
        boolean afloat, wet;
        double furthest = Double.NEGATIVE_INFINITY;
        String removed;

        @Override
        public String toString() {
            return "ever wet " + wet + ", furthest x " + furthest + (removed == null ? "" : ", removed " + removed);
        }
    }

    /** Water two deep from x = 4 to 19, and a two-high wall round the whole template. */
    private static void crossing(GameTestHelper h) {
        for (int x = WATER_FROM; x <= WATER_TO; x++) {
            for (int z = 0; z < WIDTH; z++) {
                h.setBlock(new BlockPos(x, -1, z), Blocks.WATER);
                h.setBlock(new BlockPos(x, -2, z), Blocks.WATER);
            }
        }
        for (int y = 0; y <= 1; y++) {
            for (int x = -1; x <= LENGTH; x++) {
                h.setBlock(new BlockPos(x, y, -1), Blocks.STONE);
                h.setBlock(new BlockPos(x, y, WIDTH), Blocks.STONE);
            }
            for (int z = 0; z < WIDTH; z++) {
                h.setBlock(new BlockPos(-1, y, z), Blocks.STONE);
                h.setBlock(new BlockPos(LENGTH, y, z), Blocks.STONE);
            }
        }
    }

    /** A peddler on a straight road down the middle of the template, from x = {@code fromX} to x = 22. */
    private static Traveler traveller(GameTestHelper h, int fromX) {
        BlockPos from = h.absolutePos(new BlockPos(fromX, 0, 2)), to = h.absolutePos(new BlockPos(22, 0, 2));
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(),
                "Hither", "Yon", h.getLevel().dimension().location().toString(), from.getX() + 0.5, from.getZ() + 0.5,
                to.getX() + 0.5, to.getZ() + 0.5, 0, 1);
        t.route = Route.straight(from.getX(), from.getZ(), to.getX(), to.getZ());
        return t;
    }

    private static double x(GameTestHelper h, TravelerEntity w) {
        return w.getX() - h.absolutePos(BlockPos.ZERO).getX();
    }

    /** Where the walker is and what the ferry reads there, for a failure's message. */
    private static String state(GameTestHelper h, TravelerEntity w) {
        ServerLevel level = h.getLevel();
        double[] ahead = w.ahead(Ferry.BOARD_AHEAD);
        return "x " + x(h, w) + ", y " + (w.getY() - h.absolutePos(BlockPos.ZERO).getY()) + ", z "
                + (w.getZ() - h.absolutePos(BlockPos.ZERO).getZ()) + ", in water " + w.isInWater() + ", over "
                + Ferry.surface(level, w.getX(), w.getZ()) + ", ahead " + Ferry.surface(level, ahead[0], ahead[1])
                + " at x " + (ahead[0] - h.absolutePos(BlockPos.ZERO).getX()) + ", riding " + w.getVehicle()
                + ", age " + w.tickCount;
    }
}
