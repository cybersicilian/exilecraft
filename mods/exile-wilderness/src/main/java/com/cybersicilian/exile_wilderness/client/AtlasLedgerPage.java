package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile_core.ledger.client.LedgerCtx;
import com.cybersicilian.exile_core.ledger.client.LedgerPages;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasFinder;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasItem;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The atlas in the Ledger (#3207): the World chapter's last page, there while you carry an atlas with maps of the land
 * you're in. Its maps are laid across both pages as one plate in the fantasy map's hand ({@link FantasySheets} for the
 * ground, {@link FantasyGlyphs} for its drawings), with the atlas's own names ({@link AtlasNames}), you (once you carry
 * a compass), a compass rose and a scale bar. It opens centred on you; drag to pan and scroll to zoom about the cursor.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AtlasLedgerPage implements LedgerPages.Page {
    private static final float[] ZOOMS = {0.0625f, 0.125f, 0.25f, 0.5f, 1, 2, 4};
    private static final int FIRST_ZOOM = 3;
    /** Away this long and the page opens centred on you again. */
    private static final long AWAY_MS = 1500;
    private static final int NEAT = 0xFF3B2A18, BRASS = 0xFF9A7B3C;

    private double cx, cz;
    private int zoom = FIRST_ZOOM;
    private long drawn;
    private int[] plate = {0, 0, 0, 0};

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> LedgerPages.add(LedgerPages.Slot.WORLD, new AtlasLedgerPage()));
    }

    @Override
    public Component label() { return Component.translatable("exile_wilderness.ledger.atlas.tab"); }

    @Override
    public boolean shown() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && !here(AtlasFinder.findThisTick(p)).isEmpty();
    }

    @Override
    public void draw(LedgerCtx c) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        ItemStack atlas = AtlasFinder.findThisTick(player);
        List<AtlasContents.Sheet> sheets = here(atlas);
        long now = System.currentTimeMillis();
        if (now - drawn > AWAY_MS) {
            cx = player.getX();
            cz = player.getZ();
        }
        drawn = now;
        c.header(atlas.getHoverName(), c.lx());
        int[] p = {c.lx(), c.top() + 12, c.rx() + LedgerCtx.w(), c.bottom()};
        plate = p;
        float ppb = ZOOMS[zoom];
        GuiGraphics g = c.g();
        com.cybersicilian.exile_wilderness.geo.FantasyPlate.SeatMark hovered = null;
        g.enableScissor(p[0], p[1], p[2], p[3]);
        try {
            drawSheets(g, p, sheets, ppb);
            FantasyGlyphs.draw(g, p, sheets, dim(), cx, cz, ppb);
            hovered = FantasyOverlays.draw(g, p, dim(), cx, cz, ppb, c.mouseX(), c.mouseY());
            AtlasNames.draw(g, mc.level, p, sheets, cx, cz, ppb);
            drawYou(g, p, player, ppb);
        } finally {
            g.disableScissor();
        }
        g.renderOutline(p[0], p[1], p[2] - p[0], p[3] - p[1], NEAT);
        g.renderOutline(p[0] + 2, p[1] + 2, p[2] - p[0] - 4, p[3] - p[1] - 4, BRASS);
        AtlasFurniture.rose(g, c.font(), p[0] + 16, p[1] + 26);
        AtlasFurniture.scaleBar(g, c.font(), p, ppb);
        if (hovered != null && in(c.mouseX(), c.mouseY())) {
            g.renderTooltip(c.font(), Component.literal(hovered.name()), c.mouseX(), c.mouseY());
        }
    }

    @Override
    public boolean dragged(double mouseX, double mouseY, double dx, double dy) {
        if (!in(mouseX, mouseY)) return false;
        cx -= dx / ZOOMS[zoom];
        cz -= dy / ZOOMS[zoom];
        return true;
    }

    @Override
    public boolean scrolled(double mouseX, double mouseY, double dy) {
        if (!in(mouseX, mouseY)) return false;
        int next = Math.clamp(zoom + (dy > 0 ? 1 : -1), 0, ZOOMS.length - 1);
        if (next == zoom) return true;
        double midX = (plate[0] + plate[2]) / 2.0, midY = (plate[1] + plate[3]) / 2.0;
        double bx = cx + (mouseX - midX) / ZOOMS[zoom], bz = cz + (mouseY - midY) / ZOOMS[zoom];
        zoom = next; // the block under the cursor stays under it
        cx = bx - (mouseX - midX) / ZOOMS[zoom];
        cz = bz - (mouseY - midY) / ZOOMS[zoom];
        return true;
    }

    private boolean in(double x, double y) {
        return x >= plate[0] && x < plate[2] && y >= plate[1] && y < plate[3];
    }

    /** The atlas's maps of the dimension you're in. */
    private static List<AtlasContents.Sheet> here(ItemStack atlas) {
        if (atlas.isEmpty()) return List.of();
        String dim = dim();
        return AtlasItem.contents(atlas).maps().stream().filter(s -> s.dimension().equals(dim)).toList();
    }

    private static String dim() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? "" : mc.level.dimension().location().toString();
    }

    /** Every painted sheet on the plate, coarse scales first so finer maps lie on top. */
    private void drawSheets(GuiGraphics g, int[] p, List<AtlasContents.Sheet> sheets, float ppb) {
        List<AtlasContents.Sheet> order = new ArrayList<>(sheets);
        order.sort(Comparator.comparingInt(AtlasContents.Sheet::scale).reversed());
        float midX = (p[0] + p[2]) / 2f, midY = (p[1] + p[3]) / 2f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (AtlasContents.Sheet s : order) {
            float left = midX + (float) ((s.x() - s.half() - cx) * ppb);
            float top = midY + (float) ((s.z() - s.half() - cz) * ppb);
            float size = s.half() * 2 * ppb;
            if (left > p[2] || top > p[3] || left + size < p[0] || top + size < p[1]) continue;
            FantasySheets.Painted painted = FantasySheets.get(s);
            if (painted == null) continue; // not sent yet
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(left, top, 0);
            pose.scale(size / FantasySheets.SIZE, size / FantasySheets.SIZE, 1);
            g.blit(painted.tex(), 0, 0, 0, 0, FantasySheets.SIZE, FantasySheets.SIZE, FantasySheets.SIZE, FantasySheets.SIZE);
            pose.popPose();
        }
        RenderSystem.disableBlend();
    }

    /** You, once you carry a compass: the atlas's arrow. */
    private void drawYou(GuiGraphics g, int[] p, LocalPlayer player, float ppb) {
        if (!Survey.carries(player, Instrument.COMPASS)) return;
        float x = (p[0] + p[2]) / 2f + (float) ((player.getX() - cx) * ppb);
        float y = (p[1] + p[3]) / 2f + (float) ((player.getZ() - cz) * ppb);
        Minimap.arrow(g, x, y, player.getYRot());
    }
}
