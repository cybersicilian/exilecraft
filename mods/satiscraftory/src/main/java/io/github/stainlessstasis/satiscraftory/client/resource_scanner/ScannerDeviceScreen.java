package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import io.github.stainlessstasis.manifold.client.util.GuiRenderUtils;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.client.panel.PanelDraw;
import io.github.stainlessstasis.manifold.client.factory_component_screen.FactoryScreen;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreChoice;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.OreRichness;
import io.github.stainlessstasis.satiscraftory.network.clientbound.ResourceScanResultPacket;
import io.github.stainlessstasis.satiscraftory.network.serverbound.SelectScanTargetPacket;
import io.github.stainlessstasis.satiscraftory.resource_scan.OreKinds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The resource scanner, held up and read (#1271; Ian: the scanner as "a map filter", and 2026-11-30: "interactive
 * skeuomorphic menus"). Using the scanner opens the handheld device itself: a blackened-iron case, an amber phosphor
 * tube on the left where the last scan's richness map glows ({@link ResourceScanMap}), and on the right a brass dial
 * ringed with every kind of ore (each kind's own ore block) round a knurled selector knob. Click a kind on the ring, or
 * click or scroll the knob to turn it, and the device scans for that kind: a clack, the knob swings to it, the sweep
 * lamp lights and the map comes in as a ring sweeping out across the tube. The dial shows the local yield. A kind's name is its
 * tooltip.
 */
public class ScannerDeviceScreen extends Screen {
    private static final ResourceLocation DEVICE = Satiscraftory.id("textures/gui/scanner_device.png");
    private static final int W = 232, H = 152;
    private static final int TUBE_X = 14, TUBE_Y = 14, TUBE_SIZE = 124;
    private static final int DIAL_X = 188, DIAL_Y = 70, RING_R = 31;
    private static final int LAMP_X = 214, LAMP_Y = 132;
    private static final int CHOSEN_GLOW = 0xFFF2D77A, LAMP_LIT = 0xFFFFB030, LAMP_HI = 0xFFFFE8B0;
    private static final long LAMP_MS = 2000;

    private final List<OreKinds.Kind> kinds = OreKinds.kinds();
    private @Nullable String selected;
    private float knobAngle = Float.NaN;
    private int left, top;

    public ScannerDeviceScreen() {
        super(Component.translatable("item.satiscraftory.resource_scanner"));
        ResourceScanResultPacket last = ClientResourceScanState.getScan();
        this.selected = last == null ? null : last.kind();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        long now = System.currentTimeMillis();
        g.blit(DEVICE, left, top, 0, 0, W, H, W, H);
        if (minecraft != null && minecraft.player != null) {
            ResourceScanMap.draw(g, left + TUBE_X, top + TUBE_Y, TUBE_SIZE, minecraft.player, now);
        }
        drawDial(g);
        drawYield(g, mouseX, mouseY);
        if (now - ClientResourceScanState.getReceivedAtMillis() < LAMP_MS) {
            g.fill(left + LAMP_X - 2, top + LAMP_Y - 2, left + LAMP_X + 3, top + LAMP_Y + 3, LAMP_LIT);
            g.fill(left + LAMP_X - 1, top + LAMP_Y - 1, left + LAMP_X, top + LAMP_Y, LAMP_HI);
        }
        int hovered = kindAt(mouseX - left, mouseY - top);
        if (hovered >= 0) g.renderTooltip(font, kinds.get(hovered).icon().getHoverName(), mouseX, mouseY);
    }

    /** The reading belongs to the last pulse, centred on the proposed drill head at the player's feet. */
    private void drawYield(GuiGraphics g, int mouseX, int mouseY) {
        ResourceScanResultPacket scan = ClientResourceScanState.getScan();
        if (scan == null || !scan.kind().equals(selected) || !ClientResourceScanState.isActive()) return;
        int ore = scan.localOre();
        if (ore == OreRichness.PRESENCE_ONLY) return;
        Component reading = switch (ore) {
            case OreRichness.CLAIMED -> Component.translatable("satiscraftory.resource_scanner.claimed");
            case OreRichness.UNLOADED -> Component.translatable("satiscraftory.resource_scanner.unloaded");
            default -> Component.translatable("satiscraftory.resource_scanner.rate",
                    FactoryScreen.formatRate(OreRichness.itemsPerMinute(ore)));
        };
        int x = left + DIAL_X, y = top + 113;
        g.fill(x - 35, y - 3, x + 35, y + 11, 0xFF231B11);
        g.drawCenteredString(font, reading, x, y, LAMP_HI);
        if (Math.abs(mouseX - x) <= 35 && mouseY >= y - 3 && mouseY < y + 11) {
            Component detail = ore < 0 ? reading : Component.translatable("satiscraftory.resource_scanner.detail",
                    ore, OreRichness.MIN_ORE);
            g.renderTooltip(font, detail, mouseX, mouseY);
        }
    }

    /** The ring of kinds (each its ore block, small), the chosen one glowing, and the knob turned to it. */
    private void drawDial(GuiGraphics g) {
        PanelDraw.selector(g, left + DIAL_X, top + DIAL_Y, RING_R);
        float scale = iconScale();
        int chosen = indexOf(selected);
        for (int i = 0; i < kinds.size(); i++) {
            float[] p = spot(i);
            if (i == chosen) {
                int r = Math.round(8 * scale) + 1;
                g.fill(Math.round(p[0]) - r, Math.round(p[1]) - r, Math.round(p[0]) + r, Math.round(p[1]) + r, CHOSEN_GLOW);
            }
            GuiRenderUtils.scaledItem(g, kinds.get(i).icon(), p[0], p[1], scale);
        }
        float target = chosen < 0 ? (float) Math.PI : angle(chosen);
        knobAngle = Float.isNaN(knobAngle) ? target : PanelDraw.turn(knobAngle, target, 0.3f);
        PanelDraw.knob(g, left + DIAL_X, top + DIAL_Y, knobAngle,
                chosen < 0 ? ItemStack.EMPTY : kinds.get(chosen).icon());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int lx = (int) mouseX - left, ly = (int) mouseY - top;
            int kind = kindAt(lx, ly);
            if (kind >= 0) {
                scanFor(kinds.get(kind).name());
                return true;
            }
            if (Math.hypot(lx - DIAL_X, ly - DIAL_Y) <= 11) {
                turnKnob(false);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && Math.hypot(mouseX - left - DIAL_X, mouseY - top - DIAL_Y) <= RING_R + 8) {
            turnKnob(scrollY > 0);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void turnKnob(boolean back) {
        List<String> names = kinds.stream().map(OreKinds.Kind::name).toList();
        String next = OreChoice.next(back ? names.reversed() : names, selected);
        if (next == null) PanelDraw.knock();
        else scanFor(next);
    }

    /** The knob clacks over to {@code kind} and the device scans the ground for it. */
    private void scanFor(String kind) {
        selected = kind;
        PanelDraw.clack();
        PacketDistributor.sendToServer(new SelectScanTargetPacket(kind));
    }

    /** Where kind {@code i} sits on the ring, in screen pixels: clockwise from north. */
    private float[] spot(int i) {
        double a = angle(i);
        return new float[]{left + DIAL_X + (float) (RING_R * Math.sin(a)), top + DIAL_Y - (float) (RING_R * Math.cos(a))};
    }

    private float angle(int i) {
        return (float) (2 * Math.PI * i / Math.max(1, kinds.size()));
    }

    /** Icons shrink to share the ring: at most 10 px, at least 6. */
    private float iconScale() {
        double arc = 2 * Math.PI * RING_R / Math.max(1, kinds.size());
        return (float) Math.max(6, Math.min(10, arc - 1)) / 16f;
    }

    private int kindAt(int lx, int ly) {
        float half = 8 * iconScale() + 1;
        for (int i = 0; i < kinds.size(); i++) {
            float[] p = spot(i);
            if (Math.abs(p[0] - left - lx) <= half && Math.abs(p[1] - top - ly) <= half) return i;
        }
        return -1;
    }

    private int indexOf(@Nullable String kind) {
        for (int i = 0; i < kinds.size(); i++) if (kinds.get(i).name().equals(kind)) return i;
        return -1;
    }
}
