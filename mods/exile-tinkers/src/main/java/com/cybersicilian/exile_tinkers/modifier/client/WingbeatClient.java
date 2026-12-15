package com.cybersicilian.exile_tinkers.modifier.client;

import com.cybersicilian.exile_tinkers.modifier.WingbeatModifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Wingbeat as the client presses it (#3455, {@link WingbeatModifier#beat}): the jump key pressed anew in a glide beats
 * the wings at once, since a player's movement is the client's, and tells the server, which checks the same rule. The
 * press that opens the wings is never the beat: the glide must already have run a tick when the key goes down.
 */
public final class WingbeatClient {
    private static boolean wasDown;
    private static int glideTicks;

    private WingbeatClient() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(WingbeatClient::tick);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            wasDown = false;
            glideTicks = 0;
            return;
        }
        boolean down = mc.options.keyJump.isDown();
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (player.onGround()) {
            glideTicks = 0;
            WingbeatModifier.landed(player);
            return;
        }
        glideTicks = player.isFallFlying() ? glideTicks + 1 : 0;
        if (!pressed || glideTicks < 2 || mc.screen != null || player.isSpectator()) return;
        if (WingbeatModifier.beat(player)) PacketDistributor.sendToServer(new WingbeatModifier.Beat());
    }
}
