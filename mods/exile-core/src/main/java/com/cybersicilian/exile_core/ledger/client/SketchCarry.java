package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** A sketch of a thing carried from the Ledger to the screen it was opened over: a click on a filter or a pattern there puts it down, and any other lets it go. */
final class SketchCarry {
    private static Thing sketch;
    private static Screen on;

    private SketchCarry() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            clear();
        });
        NeoForge.EVENT_BUS.addListener(SketchCarry::draw);
        NeoForge.EVENT_BUS.addListener(SketchCarry::click);
    }

    /** Whether a screen has anywhere to put a sketch of the thing. */
    static boolean offers(@Nullable Screen screen, Thing t) {
        return screen != null && !RecipeBook.targets(screen, t).isEmpty();
    }

    private static void clear() {
        sketch = null;
        on = null;
    }

    static void take(Screen screen, Thing t) {
        sketch = t.times(1);
        on = screen;
        Minecraft.getInstance().setScreen(screen);
    }

    private static void draw(ScreenEvent.Render.Post e) {
        if (sketch == null) return;
        if (e.getScreen() != on) {
            clear();
            return;
        }
        GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        for (RecipeBook.Target t : RecipeBook.targets(on, sketch)) {
            g.fill(t.x(), t.y(), t.x() + t.w(), t.y() + t.h(), t.in(e.getMouseX(), e.getMouseY()) ? 0x90E8C860 : 0x60C8A040);
        }
        sketch.draw(g, e.getMouseX() - 8, e.getMouseY() - 8);
        g.pose().popPose();
    }

    private static void click(ScreenEvent.MouseButtonPressed.Pre e) {
        if (sketch == null || e.getScreen() != on) return;
        if (e.getButton() == 0) {
            RecipeBook.targets(on, sketch).stream().filter(t -> t.in(e.getMouseX(), e.getMouseY())).findFirst().ifPresent(t -> t.take().run());
        }
        clear();
        e.setCanceled(true);
    }
}
