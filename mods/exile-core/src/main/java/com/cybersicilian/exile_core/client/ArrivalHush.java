package com.cybersicilian.exile_core.client;

import com.cybersicilian.exile_core.scene.client.SceneClient;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * No popups while a character spawns in (Ian, 2026-12-09: "get rid of all the popups when a character spawns in").
 * Joining a world, waking a character at a pod and respawning each open a quiet spell: every toast offered in it is
 * dropped ({@code mixin/ArrivalHushMixin} on {@code ToastComponent.addToast}), whichever mod sends it (recipe unlocks,
 * advancements, titles, mods' own notices). The spell lasts {@link #TICKS} ticks of play, and a scene playing then
 * (the first wake in the cryopod) holds it open until it ends. Chat notices some mods post on join are switched off at
 * their source instead (pack configs; Effortless Building in {@code compat/effortless/EffortlessCaps}).
 */
public final class ArrivalHush {
    /** Ten seconds of play after arriving. */
    static final int TICKS = 200;

    private static int left;

    private ArrivalHush() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> begin());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.Clone e) -> begin());   // respawn, and a pod swap's new body
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> left = 0);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    static void begin() { left = TICKS; }

    private static void tick() {
        if (left <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused() || SceneClient.active()) return;   // the spell counts play, not loading or a scene
        left--;
    }

    /** Whether a toast offered now is dropped. */
    public static boolean hushed() { return left > 0; }
}
