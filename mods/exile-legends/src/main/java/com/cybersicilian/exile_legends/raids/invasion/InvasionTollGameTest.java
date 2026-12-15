package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Long Toll (#1171) in a real server: called by a loud enough toll at night, climbing past its file, stopped by a last toll. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InvasionTollGameTest {
    private static final String TOLL = "exile_legends:long_toll";
    private static final String BELL = "minecraft:block.bell.use";

    private InvasionTollGameTest() {
    }

    /**
     * One alarm bell, however often rung, doesn't call it; three village bells together do. Past the file's fifth wave
     * the fifth comes again a step bigger, and the toll rung again makes the wave on the field the last.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "exile_legends_long_toll")
    public static void aLoudTollCallsTheLongTollAndItsWavesClimb(GameTestHelper helper) {
        // The muster stands 48 blocks out and needs ticking ground there; the one invasion a server holds is shared, so
        // this runs in a batch of its own.
        int reach = InvasionSpawner.MUSTER + 16;
        BlockPos middle = new BlockPos(1, 2, 1);
        Arena.whenLoaded(helper, middle.offset(-reach, -2, -reach), middle.offset(reach, 2, reach), () -> {
            ServerLevel level = helper.getLevel();
            long day = level.getDayTime();
            InvasionData data = InvasionData.get(level.getServer());
            try {
                toll(helper);
            } finally {
                if (data.active != null) {
                    for (UUID u : List.copyOf(data.active.alive.keySet())) {
                        Entity e = level.getEntity(u);
                        if (e != null) e.discard();
                    }
                }
                data.active = null;
                level.setDayTime(day);
            }
        });
    }

    private static void toll(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        InvasionDefinition def = InvasionDefinitions.INSTANCE.get(TOLL)
                .orElseThrow(() -> new GameTestAssertException("the Long Toll should load from data"));
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setDayTime(18000);
        SettlementData towns = SettlementData.get(level.getServer());
        towns.setFlag(def.unlock());
        towns.found(level, center, "Tollham");
        InvasionData data = InvasionData.get(level.getServer());
        data.active = null;
        data.herald = null;
        data.lastEnded.remove(TOLL);
        for (int i = 0; i < 3; i++) InvasionToll.heard(level, center.east(2), BELL, 2.0);
        if (data.active != null) helper.fail("one alarm bell rung thrice should not call it");
        InvasionToll.heard(level, center.west(2), BELL, 2.0);
        InvasionToll.heard(level, center.north(2), BELL, 2.0);
        if (data.active == null || !TOLL.equals(data.active.id)) helper.fail("three bells together should call the Long Toll");
        InvasionData.Active a = data.active;
        a.wavesSent = def.waves().size();
        int players = Math.max(1, InvasionManager.watchers(level, center).size());
        int steps = a.steps;
        InvasionManager.sendWave(level, a, def, center, level.getGameTime());
        int sent = 0;
        for (UUID u : a.alive.keySet()) {
            Entity e = level.getEntity(u);
            if (e != null && e.getType() == EntityType.VINDICATOR && a.alive.get(u).wave == def.waves().size()) sent++;
        }
        // A wave is scaled for the players watching it (InvasionPlan.count), and other tests' players may stand in range.
        int expected = def.wave(def.waves().size()).groups().stream()
                .filter(g -> g.entity().equals("minecraft:vindicator")).mapToInt(InvasionDefinition.Group::count).sum();
        int scaled = def.wave(def.waves().size()).groups().stream()
                .filter(g -> g.entity().equals("minecraft:vindicator"))
                .mapToInt(g -> InvasionRecord.grown(InvasionPlan.count(g.count(), players), steps)).sum();
        if (expected <= 4 || sent != scaled) {
            helper.fail("wave six should bring the fifth's vindicators a step up: " + sent + " of " + scaled + " with " + players + " watching");
        }
        if (a.stopAt >= 0) helper.fail("not stopped yet");
        InvasionToll.heard(level, center.east(3), BELL, 2.0);
        InvasionToll.heard(level, center.west(3), BELL, 2.0);
        InvasionToll.heard(level, center.south(3), BELL, 2.0);
        if (a.stopAt != a.wavesSent) helper.fail("the last toll should make the wave on the field the last");
        if (InvasionPlan.lastWave(def.waveCount(), a.stopAt) != def.waves().size() + 1) helper.fail("six waves in all");
        SettlementData.get(level.getServer()).forget(a.town);
        helper.succeed();
    }
}
