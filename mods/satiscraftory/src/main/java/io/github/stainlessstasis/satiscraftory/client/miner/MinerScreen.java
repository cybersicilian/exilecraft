package io.github.stainlessstasis.satiscraftory.client.miner;

import io.github.stainlessstasis.manifold.client.factory_component_screen.FactoryScreen;
import io.github.stainlessstasis.manifold.rules.PowerUnits;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.client.panel.PanelDraw;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreChoice;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreRichness;
import io.github.stainlessstasis.satiscraftory.menu.miner.MinerMenu;
import io.github.stainlessstasis.satiscraftory.menu.miner.OreSample;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static io.github.stainlessstasis.satiscraftory.client.panel.PanelDraw.PARTS;
import static io.github.stainlessstasis.satiscraftory.client.panel.PanelDraw.PARTS_H;
import static io.github.stainlessstasis.satiscraftory.client.panel.PanelDraw.PARTS_W;

/**
 * The miner's own panel (#1271; Ian, 2026-11-30: "interaction with constructs like this should be diegetic ...
 * interactive skeuomorphic menus"). A brass plate with no lettering: the output well, a channel that fills as the drill
 * works, a status lamp (green mining, amber powered and idle, red unpowered), and a row of sample windows, one per kind
 * of ore under the drill, each its ore block behind glass over a needle dial swung to the pace that kind would give.
 * The window being mined is lit; kinds too lean to mine are dusty and knock when clicked. Click a window, or turn the
 * selector knob (click it, or scroll on it) to the next; the knob points at the chosen window. Figures are tooltips.
 */
public class MinerScreen extends FactoryScreen<MinerMenu> {
    private static final ResourceLocation PANEL = Satiscraftory.id("textures/gui/miner_panel.png");
    private static final int W = 176, H = 194;
    private static final int WIN_W = 24, WIN_H = 36, WIN_GAP = 2, WIN_Y = 33;
    private static final int LIT_U = 0, DARK_U = 24, DUSTY_U = 48, LAMP_U = 96;
    private static final int KNOB_X = 88, KNOB_Y = 88;
    private static final int BAR_X0 = 37, BAR_X1 = 141, BAR_Y0 = 18, BAR_Y1 = 24;
    private static final int LAMP_X = 152, LAMP_Y = 17;
    private static final int FILL = 0xFFE2B845, FILL_HI = 0xFFF2D77A, DUST = 0xA06E6A63;

    private final float[] needles;
    private float knobAngle = Float.NaN;

    public MinerScreen(MinerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, W, H);
        this.needles = new float[menu.getSamples().size()];
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.blit(PANEL, x, y, 0, 0, W, H, W, H);
        drawHeader(g, x, y);
        drawFactorySlots(g, x, y);
    }

    /** The drill's progress channel and the status lamp. */
    @Override
    protected void drawHeader(@NotNull GuiGraphics g, int x, int y) {
        int filled = Math.round((BAR_X1 - BAR_X0) * menu.getProgressFraction());
        if (filled > 0) {
            g.fill(x + BAR_X0, y + BAR_Y0, x + BAR_X0 + filled, y + BAR_Y1, FILL);
            g.fill(x + BAR_X0, y + BAR_Y0, x + BAR_X0 + filled, y + BAR_Y0 + 1, FILL_HI);
        }
        int lamp = menu.isActive() ? 2 : menu.isPowered() ? 1 : 3;
        g.blit(PARTS, x + LAMP_X, y + LAMP_Y, LAMP_U + lamp * 8, 0, 8, 8, PARTS_W, PARTS_H);
    }

    /** The sample windows and the selector knob. */
    @Override
    protected void drawFactorySlots(@NotNull GuiGraphics g, int x, int y) {
        List<OreSample> samples = menu.getSamples();
        int chosen = menu.getChosenIndex();
        for (int i = 0; i < samples.size(); i++) {
            OreSample sample = samples.get(i);
            int wx = x + windowX(i), wy = y + WIN_Y;
            int u = !sample.minable() ? DUSTY_U : i == chosen ? LIT_U : DARK_U;
            g.blit(PARTS, wx, wy, u, 0, WIN_W, WIN_H, PARTS_W, PARTS_H);
            g.renderItem(oreStack(sample), wx + 4, wy + 4);
            if (!sample.minable()) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 250); // over the item: the film of dust on the glass
                g.fill(wx + 3, wy + 3, wx + 21, wy + 21, DUST);
                g.pose().popPose();
            }
            needles[i] = Mth.lerp(0.15f, needles[i], (float) sample.share());
            PanelDraw.needle(g, wx + 11.5f, wy + 32.5f, 7, needles[i]);
        }
        float target = knobTarget(chosen);
        knobAngle = Float.isNaN(knobAngle) ? target : PanelDraw.turn(knobAngle, target, 0.3f);
        PanelDraw.knob(g, x + KNOB_X, y + KNOB_Y, knobAngle,
                chosen < 0 || chosen >= samples.size() ? ItemStack.EMPTY : oreStack(samples.get(chosen)));
    }

    @Override
    protected int factorySlotCount() {
        return 1;
    }

    /** A machine plate carries no title or inventory label. */
    @Override
    protected void renderLabels(@NotNull GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        List<Component> tip = tooltipAt(mouseX - leftPos, mouseY - topPos);
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int lx = (int) mouseX - leftPos, ly = (int) mouseY - topPos;
            int window = windowAt(lx, ly);
            if (window >= 0) {
                pick(window);
                return true;
            }
            if (onKnob(lx, ly)) {
                turnKnob(false);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && onKnob((int) mouseX - leftPos, (int) mouseY - topPos)) {
            turnKnob(scrollY > 0);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Picks window {@code i}: the server mines its kind (button id = window index). */
    private void pick(int i) {
        OreSample sample = menu.getSamples().get(i);
        if (!sample.minable()) {
            PanelDraw.knock();
            return;
        }
        PanelDraw.clack();
        if (i != menu.getChosenIndex() && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
        }
    }

    /** The knob clicks over to the next kind the ground offers (or the one before, scrolling up). */
    private void turnKnob(boolean back) {
        List<String> offered = menu.getSamples().stream().filter(OreSample::minable).map(OreSample::kind).toList();
        if (offered.isEmpty()) {
            PanelDraw.knock();
            return;
        }
        int chosen = menu.getChosenIndex();
        String current = chosen < 0 ? null : menu.getSamples().get(chosen).kind();
        String next = OreChoice.next(back ? offered.reversed() : offered, current);
        pick(indexOf(next));
    }

    private int indexOf(String kind) {
        List<OreSample> samples = menu.getSamples();
        for (int i = 0; i < samples.size(); i++) if (samples.get(i).kind().equals(kind)) return i;
        return -1;
    }

    private List<Component> tooltipAt(int lx, int ly) {
        int window = windowAt(lx, ly);
        if (window >= 0) {
            OreSample s = menu.getSamples().get(window);
            Component name = oreStack(s).getHoverName();
            return List.of(s.minable()
                    ? Component.translatable(Satiscraftory.MODID + ".miner.sample", name, s.ore(), rate(OreRichness.itemsPerMinute(s.ore())))
                    : Component.translatable(Satiscraftory.MODID + ".miner.sample_lean", name, s.ore(), OreRichness.MIN_ORE));
        }
        if (inside(lx, ly, LAMP_X, LAMP_Y, 8, 8)) {
            String state = menu.isActive() ? "mining" : menu.isPowered() ? "idle" : "unpowered";
            return List.of(Component.translatable(Satiscraftory.MODID + ".miner.lamp." + state,
                    PowerUnits.watts(menu.getRatedPowerConsumptionW())));
        }
        if (inside(lx, ly, BAR_X0, BAR_Y0, BAR_X1 - BAR_X0, BAR_Y1 - BAR_Y0)) {
            long interval = menu.getProducer().getInterval();
            double perMinute = menu.isActive() && interval > 0 ? 1200d / interval : 0;
            return List.of(Component.translatable(Satiscraftory.MODID + ".miner.rate", rate(perMinute)));
        }
        return List.of();
    }

    /** Where the knob points: at the chosen window's glass, or straight down with none chosen. */
    private float knobTarget(int chosen) {
        if (chosen < 0 || chosen >= menu.getSamples().size()) return (float) Math.PI;
        float dx = windowX(chosen) + WIN_W / 2f - KNOB_X, dy = WIN_Y + 12 - KNOB_Y;
        return (float) Math.atan2(dx, -dy);
    }

    private int windowX(int i) {
        int n = menu.getSamples().size();
        return (W - (n * (WIN_W + WIN_GAP) - WIN_GAP)) / 2 + i * (WIN_W + WIN_GAP);
    }

    private int windowAt(int lx, int ly) {
        for (int i = 0; i < menu.getSamples().size(); i++) {
            if (inside(lx, ly, windowX(i), WIN_Y, WIN_W, WIN_H)) return i;
        }
        return -1;
    }

    private static boolean onKnob(int lx, int ly) {
        return Math.hypot(lx - KNOB_X, ly - KNOB_Y) <= 11;
    }

    private static boolean inside(int lx, int ly, int x, int y, int w, int h) {
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    private static ItemStack oreStack(OreSample sample) {
        return new ItemStack(BuiltInRegistries.BLOCK.get(sample.block()).asItem());
    }

    private static String rate(double perMinute) {
        return FactoryScreen.formatRate(Math.round(perMinute * 10) / 10d);
    }
}
