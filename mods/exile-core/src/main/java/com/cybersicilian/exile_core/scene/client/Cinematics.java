package com.cybersicilian.exile_core.scene.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * While anything cinematic plays (a scene, a kill cam, an act card) it is the only thing on the screen. Every frame it
 * plays is drawn as if F1 were pressed, which hides the hand, the block outline, name tags, toasts and any mod's HUD
 * that minds F1; {@code mixin/CinematicScreenMixin} drops the rest (every GUI layer, chat with them, and what mods
 * draw around the layers) and draws the cinematics instead. The player's own F1 is put back after each frame and, if
 * it is on, hides the bars too.
 */
public final class Cinematics {
    /** Something that takes the whole screen while it is {@code active}. */
    private record View(BooleanSupplier active, LayeredDraw.Layer draw) {}

    /** In the order they are drawn. */
    private static final List<View> VIEWS = new CopyOnWriteArrayList<>();
    private static boolean framed, ownHideGui;

    private Cinematics() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RenderFrameEvent.Pre e) -> begin(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderFrameEvent.Post e) -> end(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((RenderHandEvent e) -> { if (framed) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((RenderHighlightEvent.Block e) -> { if (framed) e.setCanceled(true); });
    }

    public static void add(BooleanSupplier active, LayeredDraw.Layer draw) { VIEWS.add(new View(active, draw)); }

    /** Whether this frame belongs to a cinematic. */
    public static boolean framed() { return framed; }

    /** Whether the player themselves has hidden the GUI (F1), whatever a cinematic does to this frame. */
    public static boolean guiHidden() { return framed ? ownHideGui : Minecraft.getInstance().options.hideGui; }

    /** Draws what is playing, in place of the whole GUI. */
    public static void render(GuiGraphics g, DeltaTracker delta) {
        if (guiHidden()) return;
        for (View v : VIEWS) if (v.active().getAsBoolean()) v.draw().render(g, delta);
    }

    private static void begin(Minecraft mc) {
        framed = VIEWS.stream().anyMatch(v -> v.active().getAsBoolean());
        if (!framed) return;
        ownHideGui = mc.options.hideGui;
        mc.options.hideGui = true;
    }

    private static void end(Minecraft mc) {
        if (framed) mc.options.hideGui = ownHideGui;
        framed = false;
    }
}
