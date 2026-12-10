package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.features.P2PTunnelAttunement;
import appeng.core.definitions.AEParts;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The body of {@link Ae2BeamGameTest#bucketsNoLongerAttuneTunnels} (#953, {@link Ae2Tunnels},
 * {@code P2PAttunementMixin}); only loaded when AE2 is. A water bucket (a fluid handler) finds no tunnel; redstone
 * still attunes the redstone tunnel, so only the refused tunnels are lost.
 */
final class Ae2TunnelChecks {
    private Ae2TunnelChecks() {}

    static void bucketsNoLongerAttuneTunnels(GameTestHelper helper) {
        ItemStack bucket = P2PTunnelAttunement.getTunnelPartByTriggerItem(new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(bucket.isEmpty(), "a water bucket attunes " + bucket + "; expected none");
        ItemStack redstone = P2PTunnelAttunement.getTunnelPartByTriggerItem(new ItemStack(Items.REDSTONE));
        helper.assertTrue(redstone.is(AEParts.REDSTONE_P2P_TUNNEL.asItem()),
                "redstone attunes " + redstone + "; expected the redstone tunnel");
        helper.succeed();
    }
}
