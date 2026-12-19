package com.cybersicilian.exile_core.trinket.client;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.trinket.Footing;
import com.cybersicilian.exile_core.trinket.Pieces;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The footing pieces as their wearer moves ({@link Footing}): the Coil-Spring Greaves count how long sneak is held on
 * the ground and ask the server for the leap when it is let go; the Fallclimber's Fins carry a wearer who holds jump
 * up falling water; the Stride-Air Soles hold a wearer level for a moment after they walk off a ledge.
 */
public final class FootingClient {
    private static int coiled;
    private static boolean groundWas;
    private static int strideTicks;
    private static boolean striding;

    private FootingClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FootingClient::tick);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        boolean free = mc.screen == null && !p.isSpectator() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying();
        boolean jump = free && mc.options.keyJump.isDown();
        boolean sneak = free && mc.options.keyShift.isDown();
        coil(p, free, sneak);
        if (free && jump) climb(p);
        stride(p, free, jump, sneak);
        groundWas = p.onGround();
    }

    private static void coil(LocalPlayer p, boolean free, boolean sneak) {
        if (free && sneak && p.onGround()) {
            coiled++;
            return;
        }
        int held = coiled;
        coiled = 0;
        if (free && p.onGround() && Trinkets.leap(held) > 0 && Pieces.wears(p, Verb.COIL)
                && Stamina.get(p) >= Trinkets.leapCost(held)) {
            PacketDistributor.sendToServer(new Footing.Leap(held));
        }
    }

    private static void climb(LocalPlayer p) {
        FluidState water = p.level().getFluidState(p.blockPosition());
        if (!water.is(FluidTags.WATER) || !water.hasProperty(FlowingFluid.FALLING) || !water.getValue(FlowingFluid.FALLING)) return;
        if (!Pieces.wears(p, Verb.FALLS)) return;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, Math.max(v.y, Trinkets.FALLS_RISE), v.z);
        p.resetFallDistance();
    }

    private static void stride(LocalPlayer p, boolean free, boolean jump, boolean sneak) {
        if (p.onGround() || p.isInWater() || p.isInLava() || !free) {
            striding = false;
            strideTicks = 0;
            return;
        }
        // a stride starts on the tick the ground is left without a jump: the body is already falling
        if (groundWas) striding = !jump && p.getDeltaMovement().y <= 0 && Pieces.wears(p, Verb.AIR_STEP);
        if (!striding) return;
        strideTicks++;
        striding = !jump && Trinkets.strides(strideTicks, true, sneak);
        if (!striding) return;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 0, v.z);
        p.resetFallDistance();
    }
}
