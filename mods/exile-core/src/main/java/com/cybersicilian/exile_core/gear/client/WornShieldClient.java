package com.cybersicilian.exile_core.gear.client;

import com.cybersicilian.exile_core.gear.WornShield;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Draws the worn shield ({@link WornShield}) when use reaches the empty off hand: vanilla offers the use to the main
 * hand first and comes to the off hand only when the main hand didn't take it, so eating, placing, drawing a bow and
 * opening a chest all come first. The shield is put in the off hand here as well, so vanilla raises it this same click;
 * the server does the real move from the draw sent just before the use.
 */
public final class WornShieldClient {
    private WornShieldClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(WornShieldClient::use);
    }

    static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.OFF_HAND) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || !WornShield.draws(player)) return;
        player.setItemInHand(InteractionHand.OFF_HAND, WornShield.worn(player).copy());
        PacketDistributor.sendToServer(new WornShield.Draw());
    }
}
