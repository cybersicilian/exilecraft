package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.spellcraft.Weave.Vessel;
import com.cybersicilian.exile.rules.spellcraft.Weave.Ward;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Row-major cells of the Forge atlas. The same silhouette identifies a pick, a knot and its preview. */
enum ForgeIcon {
    MONSTER, GROUND, RAIN, NIGHT, BURNING, WOUNDED, LIVING, SKY,
    TURNING, RESONANT, POWERED, RIPE, BEAST, MOTOR, BOLT, SEAL,
    WEAVE, CIRCLE, STRAND, ECHO, PEAK, EYE, BACK, BIND,
    APPRAISE, UNBIND, ADD, LIFT, NEXT, CLOSE, CHECK, NEED,
    RUNE, CAST, CYCLE, WARD, BOOK, AMBER, PEARL, RUBY;

    private static final ResourceLocation SHEET =
            ResourceLocation.fromNamespaceAndPath("exile_core", "textures/gui/forge.png");

    static ForgeIcon ward(Ward ward) { return valueOf(ward.name()); }
    static ForgeIcon vessel(Vessel vessel) {
        return switch (vessel) {
            case AMBER -> AMBER;
            case RAIN -> PEARL;
            case BLOOD -> RUBY;
        };
    }

    void draw(GuiGraphics g, int x, int y, int size) {
        g.blit(SHEET, x-size/2, y-size/2, size, size, ordinal()%8*16, ordinal()/8*16, 16, 16, 128, 80);
    }
}
