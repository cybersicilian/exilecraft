package com.cybersicilian.exile_core.character.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** A 16-pixel picture of something the creation sheet offers (docs/feedback.md, Icons before words). */
@FunctionalInterface
interface Icon {
    int SIZE = 16;

    void draw(GuiGraphics g, int x, int y);

    /** A species: its own head, as the figure is drawn. */
    static Icon species(String id) { return (g, x, y) -> Figure.portrait(g, id, x, y); }

    static Icon background(String id) { return sprite("background/" + id); }

    static Icon boon(String id) { return sprite("perk/" + id); }

    static Icon flaw(String id) { return sprite("flaw/" + id); }

    /** One of Exile Core's GUI sprites (tools/skills/skill_icons.py draws them). */
    private static Icon sprite(String path) {
        ResourceLocation at = ResourceLocation.fromNamespaceAndPath("exile_core", path);
        return (g, x, y) -> g.blitSprite(at, x, y, SIZE, SIZE);
    }
}
