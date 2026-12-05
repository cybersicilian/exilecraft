package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * The UI's small control: a dark stud with a 5 x 5 mark in gilt ({@link HudGlyph}), named by its tooltip, so controls
 * read as part of the panel rather than labelled buttons. {@link #SIZE} for a control
 * of its own, {@link #SMALL} for one riding on a slot (an accessory's show/hide).
 */
public final class KitButton extends AbstractButton {
    public static final int SIZE = 11, SMALL = 7;

    private final Supplier<HudGlyph> glyph;
    private final Runnable action;

    public KitButton(int x, int y, int size, Supplier<HudGlyph> glyph, Component name, Runnable action) {
        super(x, y, size, size, name);
        this.glyph = glyph;
        this.action = action;
        setTooltip(Tooltip.create(name));
    }

    public KitButton(int x, int y, HudGlyph glyph, Component name, Runnable action) {
        this(x, y, SIZE, () -> glyph, name, action);
    }

    @Override
    public void onPress() { action.run(); }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int x = getX(), y = getY(), w = width, h = height;
        boolean lit = isHoveredOrFocused() && active;
        g.fill(x, y, x + w, y + h, DuskArt.opaque(lit ? Dusk.GILT : Dusk.SLOT_EDGE));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : Dusk.SLOT));
        int ink = DuskArt.opaque(!active ? Dusk.MARK : lit ? Dusk.GILT_HI : Dusk.GILT);
        HudGlyph mark = glyph.get();
        int gx = x + (w - HudGlyph.SIZE) / 2, gy = y + (h - HudGlyph.SIZE) / 2;
        for (int j = 0; j < HudGlyph.SIZE; j++) {
            for (int i = 0; i < HudGlyph.SIZE; i++) if (mark.at(i, j)) g.fill(gx + i, gy + j, gx + i + 1, gy + j + 1, ink);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}
