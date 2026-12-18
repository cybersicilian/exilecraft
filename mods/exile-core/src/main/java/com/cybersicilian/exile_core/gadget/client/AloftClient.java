package com.cybersicilian.exile_core.gadget.client;

import com.cybersicilian.exile.rules.gadget.Jetpacks;
import com.cybersicilian.exile.rules.gadget.V;
import com.cybersicilian.exile.rules.gadget.Wings;
import com.cybersicilian.exile_core.gadget.Aloft;
import com.cybersicilian.exile_core.gadget.ClientLines;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Wings and jetpacks as their wearer flies them ({@link Aloft}): each tick the local player's held keys choose what
 * the wings or pack do, the pure rule ({@link Wings#step}, {@link Jetpacks#step}) gives the velocity, and the server
 * is told whenever the choice changes. Held jump only spreads wings after a few ticks off the ground, so a plain jump
 * stays a jump.
 */
public final class AloftClient {
    private static int airTicks;
    private static boolean jumpWas;
    private static int sent = -1;

    private AloftClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(AloftClient::tick);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
        boolean sneak = mc.options.keyShift.isDown() && mc.screen == null;
        boolean pressed = jump && !jumpWas;
        jumpWas = jump;
        airTicks = p.onGround() ? 0 : airTicks + 1;

        Wings.Mode mode = Wings.Mode.NONE;
        Wings.Wing wing = Aloft.wings(p);
        Jetpacks.Pack pack = Aloft.pack(p);
        boolean free = Aloft.free(p) && !ClientLines.HELD.containsKey(p.getId());
        Vec3 look = p.getLookAngle();
        V v = of(p.getDeltaMovement()), aim = new V(look.x, look.y, look.z);
        if (free && wing != null) {
            boolean breath = Stamina.get(p) > 0.5f;
            if (jump && airTicks >= Wings.AIR_TICKS) mode = breath ? Wings.Mode.CLIMB : Wings.Mode.GLIDE;
            else if (sneak && breath && airTicks >= Wings.AIR_TICKS && Wings.allows(wing, Wings.Mode.HOVER)) mode = Wings.Mode.HOVER;
            if (mode != Wings.Mode.NONE) move(p, Wings.step(wing, mode, v, aim));
        } else if (free && pack != null) {
            if (pack.verb() == Jetpacks.Verb.BURST) {
                // the server gives the blast its push, and sends the new velocity back
                if (pressed && airTicks >= 2 && Aloft.fuelled(p, pack)) PacketDistributor.sendToServer(new Aloft.Burst());
            } else if (jump && airTicks >= Wings.AIR_TICKS && Aloft.fuelled(p, pack)) {
                mode = Wings.Mode.CLIMB;
                move(p, Jetpacks.step(pack, v, aim));
            }
        }
        if (mode.ordinal() != sent) {
            sent = mode.ordinal();
            PacketDistributor.sendToServer(new Aloft.Mode(sent));
        }
    }

    private static void move(LocalPlayer p, V v) {
        p.setDeltaMovement(v.x(), v.y(), v.z());
        p.resetFallDistance();
    }

    static V of(Vec3 v) { return new V(v.x, v.y, v.z); }
}
