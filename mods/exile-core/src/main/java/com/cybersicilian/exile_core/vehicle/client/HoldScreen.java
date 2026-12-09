package com.cybersicilian.exile_core.vehicle.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.vehicle.HoldMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * A vehicle's hold: the chest's rows, and beside the title a gauge of the load against what the vehicle carries,
 * green to amber to red as it fills (icons before words: the figure only on hover).
 */
public final class HoldScreen extends AbstractContainerScreen<HoldMenu> {
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int GAUGE_W = 52;
    private static final int GAUGE_H = 5;

    public HoldScreen(HoldMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageHeight = 114 + menu.rows() * 18;
        this.inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        renderTooltip(g, mouseX, mouseY);
        if (overGauge(mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("exile_core.hold.load", figure(menu.load()), figure(menu.capacity())),
                    mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float delta, int mouseX, int mouseY) {
        int x = leftPos, y = topPos, rows = menu.rows();
        g.blit(CHEST, x, y, 0, 0, imageWidth, rows * 18 + 17);
        g.blit(CHEST, x, y + rows * 18 + 17, 0, 126, imageWidth, 96);
        drawGauge(g);
    }

    private void drawGauge(GuiGraphics g) {
        int x = gaugeX(), y = gaugeY();
        float full = menu.capacity() <= 0 ? 1.0F : Math.min(1.0F, menu.load() / menu.capacity());
        g.fill(x - 1, y - 1, x + GAUGE_W + 1, y + GAUGE_H + 1, 0xFF000000 | Dusk.LINE);
        g.fill(x, y, x + GAUGE_W, y + GAUGE_H, 0xFF000000 | Dusk.SLOT);
        int w = Math.round(full * GAUGE_W);
        if (w > 0) g.fill(x, y, x + w, y + GAUGE_H, 0xFF000000 | colour(full));
    }

    private static int colour(float full) {
        return full >= 0.9F ? Dusk.HEALTH : full >= 0.6F ? Dusk.CALORIES : Dusk.STAMINA;
    }

    private int gaugeX() {
        return leftPos + imageWidth - 8 - GAUGE_W;
    }

    private int gaugeY() {
        return topPos + 7;
    }

    private boolean overGauge(int mx, int my) {
        int x = gaugeX(), y = gaugeY();
        return mx >= x - 1 && mx <= x + GAUGE_W + 1 && my >= y - 2 && my <= y + GAUGE_H + 2;
    }

    /** A weight to one decimal, dropped when whole. */
    private static String figure(float weight) {
        float tenth = Math.round(weight * 10.0F) / 10.0F;
        return tenth == Math.floor(tenth) ? Integer.toString((int) tenth) : Float.toString(tenth);
    }
}
