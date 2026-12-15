package com.cybersicilian.exile_tinkers.modifier.client;

import com.cybersicilian.exile_tinkers.modifier.SteamGadgets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The steam leggings' second jump as the client presses it (#3020, {@link SteamGadgets#secondJump}): the jump key
 * pressed anew while in free air lifts the player at once, since a player's movement is the client's, and tells the
 * server, which checks the same rule and spends the steam. The press that leaves the ground is never the second jump:
 * the player must already have been in the air for a tick when the key goes down.
 */
public final class SteamJumpClient {
    private static boolean wasDown;
    private static int airTicks;

    private SteamJumpClient() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SteamJumpClient::tick);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            wasDown = false;
            airTicks = 0;
            return;
        }
        boolean down = mc.options.keyJump.isDown();
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (player.onGround()) {
            airTicks = 0;
            SteamGadgets.landed(player);
            return;
        }
        airTicks++;
        if (!pressed || airTicks < 2 || mc.screen != null || player.isSpectator()) return;
        if (SteamGadgets.secondJump(player)) PacketDistributor.sendToServer(new SteamGadgets.SecondJump());
    }
}
