package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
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
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLoudTollCallsTheLongTollAndItsWavesClimb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        InvasionDefinition def = InvasionDefinitions.INSTANCE.get(TOLL)
                .orElseThrow(() -> new GameTestAssertException("the Long Toll should load from data"));
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        int radius = InvasionSpawner.MUSTER + 16;
        for (int dx = -radius; dx <= radius; dx += 16) {
            for (int dz = -radius; dz <= radius; dz += 16) level.setChunkForced((center.getX() + dx) >> 4, (center.getZ() + dz) >> 4, true);
        }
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
        InvasionManager.sendWave(level, a, def, center, level.getGameTime());
        int sent = 0;
        for (UUID u : a.alive.keySet()) {
            Entity e = level.getEntity(u);
            if (e != null && e.getType() == EntityType.VINDICATOR && a.alive.get(u).wave == def.waves().size()) sent++;
        }
        int expected = def.wave(def.waves().size()).groups().stream()
                .filter(g -> g.entity().equals("minecraft:vindicator")).mapToInt(InvasionDefinition.Group::count).sum();
        if (expected <= 4 || sent != expected) helper.fail("wave six should bring the fifth's vindicators a step up: " + sent + " of " + expected);
        if (a.stopAt >= 0) helper.fail("not stopped yet");
        InvasionToll.heard(level, center.east(3), BELL, 2.0);
        InvasionToll.heard(level, center.west(3), BELL, 2.0);
        InvasionToll.heard(level, center.south(3), BELL, 2.0);
        if (a.stopAt != a.wavesSent) helper.fail("the last toll should make the wave on the field the last");
        if (InvasionPlan.lastWave(def.waveCount(), a.stopAt) != def.waves().size() + 1) helper.fail("six waves in all");
        for (UUID u : List.copyOf(a.alive.keySet())) {
            Entity e = level.getEntity(u);
            if (e != null) e.discard();
        }
        data.active = null;
        helper.succeed();
    }
}
