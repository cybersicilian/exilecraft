package com.cybersicilian.exile_wilderness.client;

import static com.cybersicilian.exile_wilderness.world.atlas.CompassBearing.text;

import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_wilderness.world.atlas.CompassBearing;
import com.cybersicilian.exile_wilderness.world.atlas.CompassBearing.Target;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Both lists fit on one plate. Pressing a target returns straight to the compass bar. */
final class CompassScreen extends Screen {
    private static final int COLUMN = 112, ROW = 21;
    private int left, top, rows;

    private CompassScreen() {
        super(Survey.BRASS_COMPASS.get().getDescription());
    }

    static void initEvents() {
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            if (e.getItemStack().is(Survey.BRASS_COMPASS.get())) e.getToolTip().add(text("use"));
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (!e.getLevel().isClientSide() || !e.getItemStack().is(Survey.BRASS_COMPASS.get())
                    || e.getEntity().isShiftKeyDown() || e.getEntity().isSpectator()) return;
            Minecraft.getInstance().setScreen(new CompassScreen());
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        });
    }

    @Override
    protected void init() {
        int ores = 0, biomes = 0;
        for (Target target : Target.values()) {
            if (target.ore()) ores++;
            else biomes++;
        }
        rows = Math.max(ores, biomes);
        left = width / 2 - COLUMN;
        top = (height - ROW * rows) / 2 + 8;
        ores = biomes = 0;
        for (Target target : Target.values()) {
            int x = left + (target.ore() ? 0 : COLUMN);
            int y = top + ROW * (target.ore() ? ores++ : biomes++);
            addRenderableWidget(new BearingButton(x, y, target));
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        DuskArt.panel(g, left - 8, top - 34, COLUMN * 2 + 14, rows * ROW + 54, 255);
        g.drawCenteredString(font, title, width / 2, top - 28, Dusk.GILT_HI);
        g.drawCenteredString(font, text("ores"), left + COLUMN / 2, top - 13, Dusk.HEADING);
        g.drawCenteredString(font, text("biomes"), left + COLUMN * 3 / 2, top - 13, Dusk.HEADING);
        g.drawCenteredString(font, text("legend"), width / 2, top + rows * ROW + 4, Dusk.TEXT);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private final class BearingButton extends AbstractButton {
        private final Target target;
        private final ItemStack icon;

        BearingButton(int x, int y, Target target) {
            super(x, y, COLUMN - 2, ROW - 2, target.label());
            this.target = target;
            this.icon = new ItemStack(BuiltInRegistries.ITEM.getOptional(target.icon).orElse(Survey.BRASS_COMPASS.get()));
        }

        @Override
        public void onPress() {
            PacketDistributor.sendToServer(new CompassBearing(target.ordinal()));
            CompassScreen.this.onClose();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean lit = isHoveredOrFocused();
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, DuskArt.opaque(lit ? Dusk.GILT : Dusk.SLOT_EDGE));
            g.fill(x + 1, y + 1, x + width - 1, y + height - 1, DuskArt.opaque(lit ? Dusk.BUTTON_LIT : Dusk.SLOT));
            g.renderItem(icon, x + 3, y + 1);
            g.drawString(font, getMessage(), x + 22, y + 6, lit ? Dusk.GILT_HI : Dusk.TEXT);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
