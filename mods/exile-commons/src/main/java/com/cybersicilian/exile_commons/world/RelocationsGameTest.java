package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A specialist moved to another town ({@link Relocations#move}, #3611): the same record lives in the new town, the
 * old town has its bedroom back and waits {@link Relocations#AWAY_DAYS} days for another of their kind, and a town
 * with no free bedroom changes nothing.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelocationsGameTest {
    private static final String KIND = "exile_commons:test_mover";

    private RelocationsGameTest() {}

    @GameTest(template = "empty", batch = "relocations", timeoutTicks = 100)
    public static void aSpecialistMovesTownAsTheSamePerson(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town from = data.found(level, helper.absolutePos(new BlockPos(1, 2, 1)), "Move Test From");
        SettlementData.Town to = data.found(level, helper.absolutePos(new BlockPos(3, 2, 3)), "Move Test To");
        Townsperson mover = new Townsperson(UUID.randomUUID(), KIND);
        mover.purse = 77;
        from.settlement.people.add(mover);
        int fromBeds = from.settlement.freeBedrooms;

        to.settlement.freeBedrooms = 0;
        helper.assertFalse(Relocations.move(from, to, mover), "a town with no free bedroom should turn them away");
        helper.assertTrue(from.settlement.person(mover.id).isPresent(), "turned away, they should still live where they did");
        helper.assertTrue(from.settlement.freeBedrooms == fromBeds, "turned away, the old town's bedrooms should be as they were");

        to.settlement.freeBedrooms = 1;
        helper.assertTrue(Relocations.move(from, to, mover), "a town with a free bedroom should take them");
        helper.assertTrue(from.settlement.person(mover.id).isEmpty(), "they should be gone from the old town");
        helper.assertTrue(to.settlement.person(mover.id).orElse(null) == mover, "the same record should live in the new town");
        helper.assertTrue(mover.purse == 77 && mover.spawnPending, "their purse goes with them and their body is due at the new town");
        helper.assertTrue(to.settlement.freeBedrooms == 0, "they should have taken the free bedroom");
        helper.assertTrue(from.settlement.freeBedrooms == fromBeds + 1, "their old bedroom should be free");
        helper.assertTrue(from.specialistReturnDay.getOrDefault(KIND, 0L) == from.settlement.day + Relocations.AWAY_DAYS,
                "the old town should wait for another of their kind");
        helper.succeed();
    }
}
