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
 * test floor; the test digs 16 blocks of water two deep across it, with land at both ends.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FerryGameTest {
    /** The water runs from x = 4 to 19 of the template; well inside it, a traveller must be afloat. */
    private static final int WATER_FROM = 4, WATER_TO = 19, OPEN_FROM = 7, OPEN_TO = 17;

    private FerryGameTest() {
    }

    @GameTest(template = "ferry_crossing", timeoutTicks = 900)
    public static void aTravellerRowsAcrossWideWaterAndStepsAshore(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = WATER_FROM; x <= WATER_TO; x++) {
            for (int z = 0; z <= 4; z++) {
                h.setBlock(new BlockPos(x, -1, z), Blocks.WATER);
                h.setBlock(new BlockPos(x, -2, z), Blocks.WATER);
            }
        }
        BlockPos from = h.absolutePos(new BlockPos(1, 0, 2)), to = h.absolutePos(new BlockPos(22, 0, 2));
        Traveler t = new Traveler(UUID.randomUUID(), Traveler.Role.PEDDLER, UUID.randomUUID(), UUID.randomUUID(),
                "Hither", "Yon", level.dimension().location().toString(), from.getX() + 0.5, from.getZ() + 0.5,
                to.getX() + 0.5, to.getZ() + 0.5, 0, 1);
        t.route = Route.straight(from.getX(), from.getZ(), to.getX(), to.getZ());
        TravelerEntity w = RoadsManager.spawn(level, t, from.getX() + 0.5, from.getZ() + 0.5);
        if (w == null) {
            h.fail("the traveller could not be put on the road");
            return;
        }
        int originX = h.absolutePos(BlockPos.ZERO).getX();
        boolean[] afloat = {false};
        h.onEachTick(() -> {
            if (w.isRemoved()) return;
            double x = w.getX() - originX;
            boolean boat = Ferry.boat(w) != null;
            afloat[0] |= boat;
            if (x > OPEN_FROM && x < OPEN_TO && !boat) h.fail("the traveller is in open water without a boat at x " + x);
        });
        h.succeedWhen(() -> {
            double x = w.getX() - originX;
            h.assertTrue(afloat[0], "the traveller never put a boat in");
            h.assertTrue(x > WATER_TO && !w.isPassenger(), "not ashore on the far side yet: x " + x);
            h.assertEntityNotPresent(EntityType.BOAT);
            RoadsManager.takeAway(level, t.id, w);
        });
    }
}
