package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.progress.ActCard;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #931: a player's Apotheosis world tier changes as their act changes, by the ledger's bands, held to the place's act. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class WorldTiersGameTest {
    private WorldTiersGameTest() {
    }

    @GameTest(template = "empty")
    public static void theWorldTierFollowsTheAct(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "world_tier");
        try {
            helper.assertTrue(WorldTier.getTier(p) == WorldTier.HAVEN, "a new player is in Haven, is " + WorldTier.getTier(p));
            // The test world may stand in a ring: the tier is the act's band held down to the place's act (Q2, 2026-12-16).
            int place = WorldTiers.placeAct(p).orElse(Integer.MAX_VALUE);
            int[] acts = {2, 4, 6, 9};
            for (int act : acts) {
                ActCard.reached(p, act);
                WorldTier want = WorldTiers.forAct(Math.min(act, place));
                helper.assertTrue(WorldTier.getTier(p) == want, "act " + act + " here (place act " + place + ") should be " + want
                        + ", is " + WorldTier.getTier(p));
            }
            helper.assertTrue(WorldTiers.forAct(1) == WorldTier.HAVEN && WorldTiers.forAct(3) == WorldTier.FRONTIER
                    && WorldTiers.forAct(5) == WorldTier.ASCENT && WorldTiers.forAct(8) == WorldTier.SUMMIT
                    && WorldTiers.forAct(11) == WorldTier.PINNACLE, "the band edges");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
