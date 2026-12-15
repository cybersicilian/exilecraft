package com.cybersicilian.exile_legends.raids.siege;

import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.SiegeOutcome;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.defence.WallSurvey;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import com.cybersicilian.exile_legends.raids.invasion.InvasionDefinition;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * On-screen realm sieges (#1910): attacker-culture muster files load, sieges never roll randomly and win by holding
 * until the second dawn, raising a siege heralds it, starting it plants a banner standard when none exists, and
 * ending it WON/LOST reports {@link SiegeOutcome} back through {@link SimService#deed(String, SiegeOutcome)}.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RealmSiegesGameTest {
    private RealmSiegesGameTest() {}

    /**
     * A siege begins only with ticking ground to muster on, {@link WallSurvey#OUTER} blocks out from the town
     * ({@code InvasionSpawner.muster}); the runner force-loads the template's own chunks and no more, and alone in its
     * batch this test has no neighbour's to borrow ("no loaded ground to muster on", 2026-12-14). So the ring is
     * force-loaded and the siege is raised once all of it ticks ({@link Arena#whenLoaded}).
     */
    @GameTest(template = "empty", batch = "realm_sieges", timeoutTicks = 400)
    public static void siegeHeraldsPlantsStandardAndReportsOutcome(GameTestHelper h) {
        int reach = WallSurvey.OUTER + 16;
        Arena.whenLoaded(h, new BlockPos(2 - reach, 0, 2 - reach), new BlockPos(2 + reach, 4, 2 + reach), () -> siege(h));
    }

    private static void siege(GameTestHelper h) {
        // 1. All 4 culture siege musters loaded and configured as When.SIEGE + block target.
        h.assertTrue(SiegeDefinitions.INSTANCE.all().size() >= 4,
                "expected at least 4 culture siege definitions under legends/sieges/");
        Optional<InvasionDefinition> defOpt = SiegeDefinitions.INSTANCE.forCulture("hollowed");
        h.assertTrue(defOpt.isPresent() && defOpt.get().when() == InvasionDefinition.When.SIEGE
                        && defOpt.get().block().isPresent() && defOpt.get().muster().isPresent(),
                "hollowed siege must load with when=SIEGE, block target, and muster");

        // 2. Plan rules: never rolled randomly; holding to the second dawn wins a siege (loses a regular invasion).
        h.assertTrue(!InvasionPlan.heralds(InvasionDefinition.When.SIEGE, 0), "SIEGE must never roll randomly");
        h.assertTrue(InvasionPlan.step(2, 4, 10, 10, 0, 5, 0, 10, 12, 10, true) == InvasionPlan.Step.WON,
                "holding until the second dawn should win a siege");
        h.assertTrue(InvasionPlan.step(2, 4, 10, 10, 0, 5, 0, 10, 12, 10, false) == InvasionPlan.Step.LOST,
                "regular invasion at day >= startDay + 2 with attackers alive stays LOST");

        // 3. Raise, begin (planting standard if absent), win, and verify SiegeOutcome deed sent to SimService.
        ServerLevel level = h.getLevel();
        SettlementData towns = SettlementData.get(level.getServer());
        BlockPos center = h.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town town = towns.found(level, center, "Siegewatch");
        InvasionData data = InvasionData.get(level.getServer());
        InvasionData.Herald prevHerald = data.herald;
        InvasionData.Active prevActive = data.active;
        data.herald = null;
        data.active = null;

        List<SiegeOutcome> outcomes = new ArrayList<>();
        SimService previousSim = ExileServices.sim();
        ExileServices.installSim(new RecordingSiegeSim(outcomes));
        BlockPos planted = null;
        try {
            boolean raised = RealmSieges.raiseAt(level.getServer(), town, "hollowed", 77, 88);
            h.assertTrue(raised && data.herald != null && data.herald.isSiege()
                            && data.herald.siegeWar() == 77 && data.herald.siegeTown() == 88,
                    "raiseAt should herald the siege carrying war/town ids");

            Optional<net.minecraft.network.chat.Component> err = InvasionManager.begin(
                    level.getServer(), data, defOpt.get(), town, 10, 0.0, data.herald.roles());
            h.assertTrue(err.isEmpty() && data.active != null,
                    "siege should begin cleanly: " + err.map(net.minecraft.network.chat.Component::getString).orElse(""));
            data.active.siegeWar = 77;
            data.active.siegeTown = 88;
            planted = new BlockPos(data.active.targetX, data.active.targetY, data.active.targetZ);
            h.assertTrue(level.getBlockState(planted).is(BlockTags.BANNERS),
                    "siege should plant or find a banner standard at the town");

            InvasionManager.finish(level.getServer(), data, InvasionPlan.Step.WON, 12);
            h.assertTrue(outcomes.contains(new SiegeOutcome(new Ids.WarId(77), new Ids.TownId(88), false)),
                    "winning the siege should report SiegeOutcome(77, 88, attackerWon=false) to SimService");
            h.succeed();
        } finally {
            if (planted != null && level.getBlockState(planted).is(BlockTags.BANNERS)) {
                level.removeBlock(planted, false);
            }
            data.herald = prevHerald;
            data.active = prevActive;
            data.setDirty();
            towns.forget(town.settlement.id);
            ExileServices.installSim(previousSim);
        }
    }

    private record RecordingSiegeSim(List<SiegeOutcome> outcomes) implements SimService {
        @Override public Status status() { return new Status(State.LIVE, 1, 1, ""); }
        @Override public void make(Spec spec) {}
        @Override public Optional<RealmState> records() { return Optional.empty(); }
        @Override public void deed(String id, PlayerOrder order) {}
        @Override public void deed(String id, SiegeOutcome siege) { outcomes.add(siege); }
        @Override public void turn(Optional<Report> report) {}
        @Override public int turn() { return 1; }
        @Override public CompletableFuture<List<Past>> look(int from, int to) {
            return CompletableFuture.completedFuture(List.of());
        }
    }
}
