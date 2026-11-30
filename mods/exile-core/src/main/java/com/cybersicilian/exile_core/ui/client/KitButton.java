package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.hud.client.Bezel;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * The UI kit's small control: a brass stud with a 5 x 5 mark engraved in it ({@link HudGlyph}), named by its
 * tooltip, so controls read as part of the instrument rather than labelled buttons. {@link #SIZE} for a control
 * of its own, {@link #SMALL} for one riding on a slot (an accessory's show/hide).
 */
public final class KitButton extends AbstractButton {
    public static final int SIZE = 11, SMALL = 7;
    private static final int INK = 0xFF3A2A1C;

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
        g.fill(x, y, x + w, y + h, Bezel.OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, lit ? Bezel.BRASS_HI : Bezel.BRASS);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, Bezel.BRASS_DARK);   // the stud's lower lip
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, Bezel.BRASS_DARK);
        HudGlyph mark = glyph.get();
        int gx = x + (w - HudGlyph.SIZE) / 2, gy = y + (h - HudGlyph.SIZE) / 2;
        for (int j = 0; j < HudGlyph.SIZE; j++) {
            for (int i = 0; i < HudGlyph.SIZE; i++) if (mark.at(i, j)) g.fill(gx + i, gy + j, gx + i + 1, gy + j + 1, active ? INK : Bezel.BRASS_DARK);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}
