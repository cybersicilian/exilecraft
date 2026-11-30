package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.MotionVerbs;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The client half of alchemy's movement verbs (#1029). Stride: a direction key pressed twice within
 * {@link #DOUBLE_TAP_TICKS} asks the server for a dash that way (the server checks the draught). Tailwind: the boat the
 * drinker steers takes an extra push forward each tick while they row ahead, about half again its top speed.
 * Sidestep: while a strafe key is held on the ground, the drinker takes an extra push that way.
 */
public final class MotionClient {
    static final int DOUBLE_TAP_TICKS = 7;
    static final double BOAT_PUSH = 0.02;
    /** Sidestep's extra sideways push a tick on the ground. Walking's own is about 0.13 (0.1 speed over grass's
     *  friction), so the strafe settles about half again as fast. */
    static final double SIDE_PUSH = 0.065;
    /** Per direction (forward, back, left, right): whether the key was down last tick, and the tick it was last let go. */
    private static final boolean[] DOWN = new boolean[4];
    private static final long[] RELEASED = {-100, -100, -100, -100};
    private static long tick;

    private MotionClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.isPaused()) return;
            tick++;
            if (MotionVerbs.clientHas(MotionVerbs.STRIDE)) taps(mc);
            if (MotionVerbs.clientHas(MotionVerbs.TAILWIND)) row(mc.player);
            if (MotionVerbs.clientHas(MotionVerbs.SIDESTEP)) sidestep(mc.player);
        });
    }

    private static void taps(Minecraft mc) {
        KeyMapping[] keys = {mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight};
        for (byte d = 0; d < keys.length; d++) {
            boolean down = keys[d].isDown();
            if (down && !DOWN[d] && tick - RELEASED[d] <= DOUBLE_TAP_TICKS && mc.screen == null) {
                PacketDistributor.sendToServer(new MotionVerbs.Dash(d));
                RELEASED[d] = -100;
            } else if (!down && DOWN[d]) {
                RELEASED[d] = tick;
            }
            DOWN[d] = down;
        }
    }

    private static void row(LocalPlayer p) {
        if (!(p.getVehicle() instanceof Boat boat) || boat.getControllingPassenger() != p || !p.input.up) return;
        float r = (float) Math.toRadians(boat.getYRot());
        boat.setDeltaMovement(boat.getDeltaMovement().add(new Vec3(-Math.sin(r), 0, Math.cos(r)).scale(BOAT_PUSH)));
    }

    /** Strafing, half again as fast: the same rotation vanilla gives a sideways input, scaled by {@link #SIDE_PUSH}. */
    private static void sidestep(LocalPlayer p) {
        float side = p.input.leftImpulse;
        if (side == 0 || !p.onGround() || p.isPassenger() || p.isShiftKeyDown()) return;
        float r = (float) Math.toRadians(p.getYRot());
        p.setDeltaMovement(p.getDeltaMovement().add(new Vec3(Math.cos(r), 0, Math.sin(r)).scale(side * SIDE_PUSH)));
    }
}
