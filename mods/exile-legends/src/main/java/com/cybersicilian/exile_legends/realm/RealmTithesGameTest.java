package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A tithe that fell short ({@link RealmTithes}, #1501): it trains Tax Evasion, and the liege's steward counts it as
 * fraud against the town at the liege's seat, unless the holder has Cooked Books. The shortfall and the court town
 * are given by hand: a GameTest world has no realm or season, so reading the season's {@code TitheMoved} events is a
 * play check ({@code TaxRules.shortfall} is JUnit's). Written, not run.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RealmTithesGameTest {
    private RealmTithesGameTest() {}

    @GameTest(template = "empty")
    public static void aShortTitheTrainsEvasionAndTheStewardCountsItUnlessTheBooksAreCooked(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData towns = SettlementData.get(level.getServer());
        // The heat is asserted only when the founded town has people: an empty town is lawless and weighs no crime.
        SettlementData.Town court = towns.found(level, h.absolutePos(new BlockPos(1, 1, 1)), "Stewardwick");
        UUID at = court.settlement.id;
        Skill evasion = Skill.named("tax_evasion");
        ServerPlayer plain = MockPlayers.join(h, "short_tither"), cooked = MockPlayers.join(h, "book_cooker");
        String wrong = null;
        try {
            long xp = ExileXp.of(plain).xp(evasion);
            if (RealmTithes.fellShort(level, plain, 0, Optional.of(at))) wrong = "a tithe paid in full is no shortfall";
            if (wrong == null && ExileXp.of(plain).xp(evasion) != xp) wrong = "a tithe paid in full trains nothing";
            int before = Law.ownHeat(level, at, Characters.id(plain));
            boolean counted = wrong == null && RealmTithes.fellShort(level, plain, 400, Optional.of(at));
            if (wrong == null && !counted) wrong = "the steward counts a short tithe";
            if (wrong == null && ExileXp.of(plain).xp(evasion) <= xp) wrong = "a short tithe trains Tax Evasion";
            if (wrong == null && court.settlement.population() > 0 && Law.ownHeat(level, at, Characters.id(plain)) <= before) {
                wrong = "a counted shortfall is fraud against the liege's town";
            }
            if (wrong == null && RealmTithes.fellShort(level, plain, 400, Optional.empty())) {
                wrong = "with no town at the liege's seat nobody counts it";
            }
            MockPlayers.trained(cooked, cooked.blockPosition(), evasion, 40, RealmTithes.COOKED_BOOKS);
            long cookedXp = ExileXp.of(cooked).xp(evasion);
            int cookedHeat = Law.ownHeat(level, at, Characters.id(cooked));
            if (wrong == null && RealmTithes.fellShort(level, cooked, 400, Optional.of(at))) {
                wrong = "Cooked Books keeps the shortfall off the steward's books";
            }
            if (wrong == null && ExileXp.of(cooked).xp(evasion) <= cookedXp) wrong = "the shortfall still trains with Cooked Books";
            if (wrong == null && Law.ownHeat(level, at, Characters.id(cooked)) != cookedHeat) {
                wrong = "Cooked Books leaves no heat";
            }
        } finally {
            MockPlayers.leave(plain);
            MockPlayers.leave(cooked);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
