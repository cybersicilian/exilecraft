package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.SketchCue;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** A small field note off the reticle. A faster kit simply starts a new page. */
public final class SketchHud {
    private static SketchCue.Subject current;
    private static long started;

    private SketchHud() {}

    public static void init(IEventBus modBus) {
        SketchCue.onSketch = subject -> {
            current = subject;
            started = Util.getMillis();
        };
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.CROSSHAIR,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sketch_note"), (g, delta) -> {
                    if (current == null) return;
                    Minecraft mc = Minecraft.getInstance();
                    long age = Util.getMillis() - started;
                    if (age >= SketchNote.DURATION_MS || mc.player == null || mc.screen != null || mc.options.hideGui) {
                        current = null;
                        return;
                    }
                    SketchNote.draw(g::fill, current, (int) age, g.guiWidth() / 2 - 52, g.guiHeight() / 2 + 9);
                }));
    }
}
