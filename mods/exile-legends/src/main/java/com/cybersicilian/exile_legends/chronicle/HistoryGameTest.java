package com.cybersicilian.exile_legends.chronicle;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.history.Annals;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_core.ledger.HistoryPage;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The History skill (docs/history-skill.md): a place glimpses its past, seeing a thing happen tells it, and the page says so. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HistoryGameTest {
    private HistoryGameTest() {}

    @GameTest(template = "empty")
    public static void aPlaceGlimpsesItsPastAndAWitnessKnowsIt(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Chronicle.Entry old = ChronicleData.record(helper.getLevel(), "town_founded", at, Map.of("town", "Oldhithe"), List.of(), true);
        ServerPlayer p = MockPlayers.join(helper, "hist_look");
        try {
            p.moveTo(at.getCenter());
            History.look(p, true);
            Annals annals = p.getData(History.ANNALS);
            if (!annals.glimpsed(old.id()) || annals.knows(old.id())) { helper.fail("a novice should only glimpse an old founding"); return; }
            Chronicle.Entry seen = ChronicleData.record(helper.getLevel(), "town_founded", at, Map.of("town", "Newhithe"), List.of(), true);
            if (!annals.knows(seen.id())) { helper.fail("a witness should know what they saw"); return; }
            History.read(p, old.id());
            if (!annals.knows(old.id()) || annals.glimpsed(old.id())) { helper.fail("reading of it should tell it whole"); return; }
            HistoryPage page = HistoryPage.read(HistoryPage.write(p));
            if (page.rows().stream().noneMatch(r -> r.here() && r.line().contains("Oldhithe"))) {
                helper.fail("the page should tell of Oldhithe here, got " + page.rows());
                return;
            }
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
