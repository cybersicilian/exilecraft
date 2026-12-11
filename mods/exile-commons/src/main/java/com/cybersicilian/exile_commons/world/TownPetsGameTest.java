package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Strays;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Town pets (#1181): a stray comes to a fed town's pet bed, is kept from despawning and marked as the town's, lifts
 * Community once, and no second comes while it lives; a hungry town gets none. The bed is set as the survey would
 * find it, so the test needs no furniture mod.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownPetsGameTest {
    private TownPetsGameTest() {}

    @GameTest(template = "empty")
    public static void aStrayComesToAFedTownsPetBed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town town = data.found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Pawsley");
        town.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        town.petBed = h.absolutePos(new BlockPos(2, 1, 2));
        Mob hungry = TownPets.tend(level, data, town);
        town.settlement.market.setStock("meals", 100);
        double community = town.settlement.community;
        Mob stray = TownPets.tend(level, data, town);
        Mob second = TownPets.tend(level, data, town);
        boolean ok = hungry == null && stray != null && second == null;
        String why = hungry != null ? "a hungry town should take in no stray"
                : stray == null ? "a fed town with a pet bed should take in a stray"
                : second != null ? "one pet at a time"
                : !stray.isPersistenceRequired() ? "the pet should not despawn"
                : !town.settlement.id.equals(stray.getPersistentData().getUUID(TownPets.PET)) ? "the pet should be marked as the town's"
                : town.settlement.community != Math.min(100, community + Strays.LIFT) ? "its coming should lift Community once"
                : null;
        if (stray != null) stray.kill();
        boolean freed = town.pet == null;
        data.forget(town.settlement.id);
        if (why != null || !ok) h.fail(why == null ? "unexpected strays" : why);
        else if (!freed) h.fail("a dead pet should free the town for another");
        else h.succeed();
    }
}
