package com.cybersicilian.exile_core.progress.client;

import com.cybersicilian.exile.rules.scene.SceneTime;
import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import com.cybersicilian.exile_core.progress.ActCard;
import com.cybersicilian.exile_core.scene.client.Cinematics;
import com.cybersicilian.exile_core.scene.client.Letterbox;
import com.cybersicilian.exile_core.scene.client.SceneClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Draws the act title card ({@link ActCard}): letterbox bars slide in like the kill cam's, a small "Act 3 · the
 * Electric Age" (lang {@code exile_core.act.<n>.age}) and the act's name over the lower bar, a low bell, then all of it
 * slides out. Nothing else is on the screen while it shows ({@link Cinematics}). It waits while a kill cam plays, and
 * without a scene behind it a blow ends it.
 */
public final class ActCardClient {
    private static final int TICKS = 120, FADE_TICKS = 15;

    private static int act = -1, age, queued = -1, current, lastHurtTime;

    private ActCardClient() {}

    public static void init() {
        ActCard.onClient(card -> {
            current = card.act();
            if (card.show()) queued = card.act();
        });
        Cinematics.add(() -> act >= 0, ActCardClient::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    /** The act this client's player is in, as the server last said (0 before it has). */
    public static int current() { return current; }

    private static void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean hurt = player != null && player.hurtTime > lastHurtTime;
        lastHurtTime = player == null ? 0 : player.hurtTime;
        // with no scene behind it the player is in their own body, so a blow gives them their screen back
        if (act >= 0 && (player == null || ++age >= TICKS || hurt && !SceneClient.active())) act = -1;
        if (act < 0 && queued >= 0 && !KillCamClient.active() && player != null && player.hurtTime == 0) {
            act = queued;
            queued = -1;
            age = 0;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BELL_RESONATE, 0.7f, 0.5f));
        }
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        double in = SceneTime.letterbox(age + delta.getGameTimeDeltaPartialTick(false), TICKS, FADE_TICKS, FADE_TICKS);
        int bar = Letterbox.bars(g, in);
        if (bar <= 0) return;
        Component over = Component.translatable("exile_core.act_card.act_age", act,
                Component.translatable("exile_core.act." + act + ".age"));
        Letterbox.caption(g, bar, in, over, Component.translatable("exile_core.act." + act), null);
    }
}
