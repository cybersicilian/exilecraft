package com.cybersicilian.exile_core.progress.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.killcam.client.KillCamClient;
import com.cybersicilian.exile_core.progress.ActCard;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Draws the act title card ({@link ActCard}): letterbox bars slide in like the kill cam's, a small "Act 3 · the
 * Electric Age" (lang {@code exile_core.act.<n>.age}) and the act's name in the lower bar, a low bell, then all of it slides out. It waits while a kill cam plays.
 */
public final class ActCardClient {
    public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "act_card");
    private static final int TICKS = 120, FADE_TICKS = 15;

    private static int act = -1, age, queued = -1, current;

    private ActCardClient() {}

    public static void init(IEventBus modBus) {
        ActCard.onClient(card -> {
            current = card.act();
            if (card.show()) queued = card.act();
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(LAYER, ActCardClient::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    /** The act this client's player is in, as the server last said (0 before it has). */
    public static int current() { return current; }

    private static void tick() {
        if (act >= 0 && ++age >= TICKS) act = -1;
        if (act < 0 && queued >= 0 && !KillCamClient.active() && Minecraft.getInstance().player != null) {
            act = queued;
            queued = -1;
            age = 0;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BELL_RESONATE, 0.7f, 0.5f));
        }
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (act < 0 || mc.options.hideGui) return;
        double t = age + delta.getGameTimeDeltaPartialTick(false);
        double fade = Mth.clamp(Math.min(t, TICKS - t) / FADE_TICKS, 0.0, 1.0);
        double eased = fade * fade * (3 - 2 * fade);
        int bar = (int) Math.round(g.guiHeight() * 0.11 * eased);
        if (bar <= 0) return;
        g.fill(0, 0, g.guiWidth(), bar, 0xFF000000);
        g.fill(0, g.guiHeight() - bar, g.guiWidth(), g.guiHeight(), 0xFF000000);
        int alpha = (int) (255 * eased) << 24;
        if ((alpha >>> 24) < 8) return;
        int y = g.guiHeight() - bar + (bar - mc.font.lineHeight * 3) / 2;
        g.drawCenteredString(mc.font, Component.translatable("exile_core.act_card.act_age", act,
                Component.translatable("exile_core.act." + act + ".age")), g.guiWidth() / 2, y, 0xB8B0A0 | alpha);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2.0F, y + mc.font.lineHeight + 3, 0);
        g.pose().scale(1.5F, 1.5F, 1.0F);
        g.drawCenteredString(mc.font, Component.translatable("exile_core.act." + act), 0, 0, 0xFFD27A | alpha);
        g.pose().popPose();
    }
}
