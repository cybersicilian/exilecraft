package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** GameTest for the Long Noon Reach (#3300): soft light rule, the Keeper's Hall's plan (#3454), mirror check, and 3 mobs. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LongNoonGameTest {
    private LongNoonGameTest() {}

    @GameTest(template = "empty")
    public static void longNoonRuleHallAndFaunaExist(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.assertTrue(LongNoonRule.machineRate(level) == 1.0, "overworld runs at full rate");
        h.assertTrue(LongNoonRule.isMirror(Blocks.BEACON.defaultBlockState()), "beacon acts as noon reflector");
        h.assertTrue(LongNoonRule.isMirror(Blocks.END_ROD.defaultBlockState()), "end rod acts as noon reflector");

        // The hall is the Glass Belfry's size (#3454): 49 across, so it is checked as a plan, not built in this box.
        // Every site the Prism Choir's fight stands a mirror on is on the floor, and no column or lamp is on one.
        java.util.Set<Long> mirrors = new java.util.HashSet<>();
        for (int i = 0; i < 8; i++) {
            int[] inner = LongNoonHall.site(i * 2, 11), rim = LongNoonHall.site(i * 2 + 1, 20);
            h.assertTrue(LongNoonHall.onFloor(inner[0], inner[1]) && LongNoonHall.onFloor(rim[0], rim[1]),
                    "mirror sites " + i + " lie on the Belfry floor");
            mirrors.add(BlockPos.asLong(inner[0], 0, inner[1]));
            mirrors.add(BlockPos.asLong(rim[0], 0, rim[1]));
        }
        h.assertTrue(mirrors.size() == 16, "the sixteen mirror sites are sixteen columns");
        for (int i = 0; i < 8; i++) {
            int[] column = LongNoonHall.site(i * 2 + 1, LongNoonHall.COLUMNS);
            int[] lampIn = LongNoonHall.site(i * 2, LongNoonHall.LAMP_INNER), lampOut = LongNoonHall.site(i * 2 + 1, LongNoonHall.LAMP_OUTER);
            h.assertTrue(LongNoonHall.onFloor(column[0], column[1]), "column " + i + " stands on the floor's rim");
            h.assertTrue(!mirrors.contains(BlockPos.asLong(column[0], 0, column[1]))
                    && !mirrors.contains(BlockPos.asLong(lampIn[0], 0, lampIn[1]))
                    && !mirrors.contains(BlockPos.asLong(lampOut[0], 0, lampOut[1])), "no column or lamp is on a mirror's site");
            int far = column[0] * column[0] + column[1] * column[1];
            h.assertTrue(far > 21 * 21, "column " + i + " stands behind the rim mirrors");
        }
        BlockPos center = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos seat = LongNoonHall.seat(center);
        h.assertTrue(!LongNoonHall.onFloor(seat.getX() - center.getX(), seat.getZ() - center.getZ()),
                "the Lens-grinder sits outside the floor");

        h.assertTrue(ReachFauna.PRISM_GRAZER.get().create(level) != null, "Prism Grazer spawns");
        h.assertTrue(ReachFauna.GLINT_HUNTER.get().create(level) != null, "Glint Hunter spawns");
        h.assertTrue(ReachFauna.MIRROR_RAIDER.get().create(level) != null, "Mirror Raider spawns");
        h.succeed();
    }
}
