package com.cybersicilian.exile_core.compat.guns.client;

import com.cybersicilian.exile_core.anim.HeldCondition;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.combat.client.CombatMoves;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.anim.client.ReloadPose;
import com.nukateam.ntgl.client.util.handler.AimingHandler;
import com.nukateam.ntgl.common.event.GunFireEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A gun's full cycle on the body (docs/animation.md, lane 3, #2885), for Create: Gunsmithing's NTGL guns: carried at
 * low ready ({@code combat/gun_held}), sights up ({@code combat/gun_aim}, where the aim's sway by Gunnery shows,
 * {@link CombatMoves}), the shot's recoil ({@code combat/gun_fire}), the reload ({@code combat/gun_reload}, held as
 * {@code combat/gun_reloading}) and the chamber that ends it ({@code combat/gun_chamber}). A jam is
 * {@code combat/gun_jam}, from the misfire's click ({@link CombatMoves}). NTGL is compile-only: start only when
 * {@code ntgl} is loaded.
 */
public final class NtglMoves {
    private static final HeldCondition HELD = new HeldCondition("combat/gun_held"), AIM = new HeldCondition("combat/gun_aim");

    private NtglMoves() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NtglMoves::onTick);
        NeoForge.EVENT_BUS.addListener(NtglMoves::onFire);
        NeoForge.EVENT_BUS.addListener(NtglMoves::onPlayerTick);
    }

    // NTGL syncs the reload flags per entity. Track them even when the camera is in first person.
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
    }

    private static void onFire(GunFireEvent.Post e) {
        if (e.isClient() && e.getEntity() == Minecraft.getInstance().player) Moves.moment("combat/gun_fire");
    }
}
