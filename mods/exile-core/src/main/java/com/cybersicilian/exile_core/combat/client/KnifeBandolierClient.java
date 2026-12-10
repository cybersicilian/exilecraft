package com.cybersicilian.exile_core.combat.client;

import com.cybersicilian.exile_core.combat.KnifeBandolier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The bandolier's throw ({@link KnifeBandolier}): vanilla offers the use key to the main hand first and to the off hand
 * only when the main hand didn't take it, so this answers only a use that reaches an empty off hand. The use is
 * cancelled here (with the arm's swing) and the server throws.
 */
public final class KnifeBandolierClient {
    private KnifeBandolierClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(KnifeBandolierClient::use);
    }

    static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.OFF_HAND) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || !KnifeBandolier.throwsKnife(player)) return;
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new KnifeBandolier.Throw());
    }
}
