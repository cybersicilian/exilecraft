package com.cybersicilian.exile_core.inventory.client;

import static com.cybersicilian.exile_core.inventory.client.PlateLayout.*;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile_core.ui.client.InventoryTab;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Name and level between two persistent controls on each inventory view. */
public final class InventoryPlate {
    private static InventoryPlate current;
    private final AbstractContainerScreen<?> screen;
    private final Tab recipes = new Tab(InventoryTab.RECIPES, "recipes.recipes", "recipes.sidebar.");
    private final Tab nearby = new Tab(InventoryTab.NEARBY, "nearby.tab", "nearby.");
    private PlateLayout layout;
    private String name;
    private int level, pressed = -1;

    private InventoryPlate(AbstractContainerScreen<?> screen) {
        this.screen = screen;
        place();
    }

    public static void init() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ScreenEvent.Init.Post e) -> {
            var screen = InventoryViews.of(e.getScreen());
            if (screen == null) return;
            current = new InventoryPlate(screen);
            e.addListener(current.recipes);
            e.addListener(current.nearby);
        });
        bus.addListener((ScreenEvent.Render.Pre e) -> {
            if (current != null && current.screen == e.getScreen()) current.place();
        });
        bus.addListener((ScreenEvent.Render.Post e) -> {
            if (current != null && current.screen == e.getScreen()) current.draw(e.getGuiGraphics());
        });
        // The tabs straddle the menu edge. Consume the matching release to protect a carried stack.
        bus.addListener(EventPriority.HIGHEST, (ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (current == null || current.screen != e.getScreen()) return;
            current.pressed = -1;
            var tab = current.recipes.isMouseOver(e.getMouseX(), e.getMouseY()) ? current.recipes : current.nearby;
            if (!tab.isMouseOver(e.getMouseX(), e.getMouseY())) return;
            current.pressed = e.getButton();
            if (e.getButton() == 0 && current.screen.getMenu().getCarried().isEmpty()) {
                current.screen.setFocused(null);
                tab.mouseClicked(e.getMouseX(), e.getMouseY(), e.getButton());
            }
            e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (ScreenEvent.MouseButtonReleased.Pre e) -> {
            if (current != null && current.screen == e.getScreen() && current.pressed == e.getButton()) {
                current.pressed = -1;
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.Closing e) -> {
            if (current != null && current.screen == e.getScreen()) current = null;
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            current = null;
            InventoryTab.reset();
        });
    }

    private void place() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            layout = null;
            recipes.visible = nearby.visible = false;
            return;
        }
        level = LedgerHud.characterLevel();
        int gem = level > 0 ? 2 * GEM + 5 : 0;
        int width = screen.getXSize();
        name = mc.font.plainSubstrByWidth(Characters.name(mc.player), nameRoom(width, gem));
        layout = PlateLayout.fit(screen.getGuiLeft(), InventoryViews.top(screen), width, mc.font.width(name), gem,
                Math.max(mc.font.width(recipes.label), mc.font.width(nearby.label)));
        recipes.place();
        nearby.place();
    }

    private void draw(GuiGraphics g) {
        if (layout == null) return;
        Font font = Minecraft.getInstance().font;
        int x = layout.x(), y = layout.y();
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        PlateInk.frame(g, x, y, layout.width(), Dusk.LINE, Dusk.PANEL);
        g.drawString(font, name, x + PAD, y + 4, DuskArt.opaque(Dusk.HEADING), true);
        if (level > 0) {
            int cx = x + layout.width() - PAD - GEM + 1, cy = y + HEIGHT / 2;
            DuskArt.diamond(g, cx, cy, GEM - 1, DuskArt.opaque(Dusk.LINE));
            DuskArt.diamond(g, cx, cy, GEM - 2, DuskArt.opaque(Dusk.SLOT));
            String n = Integer.toString(level);
            g.drawString(font, n, cx - font.width(n) / 2 + 1, cy - 3, DuskArt.opaque(Dusk.TEXT), true);
        }
        g.pose().popPose();
    }

    private final class Tab extends AbstractButton {
        private final InventoryTab panel;
        private final Component label, expand, collapse;

        Tab(InventoryTab panel, String caption, String prefix) {
            super(0, 0, 0, HEIGHT, Component.empty());
            this.panel = panel;
            label = Component.translatable("exile_core." + caption);
            expand = Component.translatable("exile_core." + prefix + "expand");
            collapse = Component.translatable("exile_core." + prefix + "collapse");
        }

        void place() {
            visible = true;
            setX(layout.tabX(panel == InventoryTab.RECIPES));
            setY(layout.y());
            setWidth(layout.tabWidth());
            Component action = panel.expanded() ? collapse : expand;
            if (action != getMessage()) {
                setMessage(action);
                setTooltip(Tooltip.create(action));
            }
        }

        @Override public void onPress() {
            if (!screen.getMenu().getCarried().isEmpty()) return;
            panel.toggle();
            place();
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 150);
            PlateInk.tab(g, Minecraft.getInstance().font, layout, label, panel == InventoryTab.RECIPES,
                    panel.expanded(), isHoveredOrFocused());
            g.pose().popPose();
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
