package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.world.gen.HouseholdSite;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A lone generated home is founded with its household (#3623, {@link HouseholdFounding}): the settlers the site asks
 * for stand where it says, and founding the same start again brings nobody more. Whether they are the site's people
 * depends on the town they join (one in reach keeps its own mix), so their species is written to the log, not judged.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class HouseholdGameTest {
    private HouseholdGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 100)
    public static void aLoneHomeIsFoundedWithItsHouseholdOnce(GameTestHelper h) {
        BlockPos home = h.absolutePos(new BlockPos(6, 2, 6));
        long chunk = 0x7A11_0F7EL;   // no real start's chunk
        HouseholdSite.Household site = new HouseholdSite.Household(home, SkyPeoples.AERIEBORN, 2);
        HouseholdFounding.found(h.getLevel(), chunk, site);
        HouseholdFounding.found(h.getLevel(), chunk, site);
        h.runAfterDelay(20, () -> {   // Commons settles a newcomer on a later tick, a few each tick
            List<TownspersonEntity> folk = h.getLevel().getEntitiesOfClass(TownspersonEntity.class, new AABB(home).inflate(3));
            com.mojang.logging.LogUtils.getLogger().info("household test: {} settlers, species {}", folk.size(), folk.stream().map(TownspersonEntity::species).toList());
            h.assertTrue(folk.size() == 2, "a household of 2 founded twice should be 2 settlers at its home, got " + folk.size());
            folk.forEach(TownspersonEntity::discard);
            h.succeed();
        });
    }
}
