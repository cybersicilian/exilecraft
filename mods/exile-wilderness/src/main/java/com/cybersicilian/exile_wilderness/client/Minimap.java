package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile.rules.survey.Readings.Instrument;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasFinder;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The minimap: the atlas's own maps, laid edge to edge round you in a small square at the bottom right, north up,
 * with your arrow in the middle once you carry a compass. It shows only what your atlas has drawn (blank parchment where it has no map), and
 * nothing at all without an atlas. Place names stay off it (too small to read); icons for peaks, villages and
 * landmarks show, and other systems' layers as washes and dots ({@link AtlasLayers}).
 */
public final class Minimap {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "minimap");
    private static final int SIZE = 72;
    private static final int MARGIN = 6;
    /** Blocks across the square. */
    private static final float VIEW = 192;
    private static final int PARCHMENT = 0xFFD9C9A0;
    private static final int RIM = 0xFF3A2814;

    private Minimap() {
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.options.hideGui || player == null || mc.level == null) {
            MinimapTints.shown(false);
            return;
        }
        ItemStack atlas = AtlasFinder.findThisTick(player);
        MinimapTints.shown(!atlas.isEmpty());
        if (atlas.isEmpty()) {
            return;
        }
        float tick = delta.getGameTimeDeltaPartialTick(true);
        double px = player.xo + (player.getX() - player.xo) * tick;
        double pz = player.zo + (player.getZ() - player.zo) * tick;
        int x0 = g.guiWidth() - SIZE - MARGIN;
        int y0 = g.guiHeight() - SIZE - MARGIN;
        g.fill(x0 - 2, y0 - 2, x0 + SIZE + 2, y0 + SIZE + 2, RIM);
        g.fill(x0, y0, x0 + SIZE, y0 + SIZE, PARCHMENT);
        float perBlock = SIZE / VIEW;
        String dim = mc.level.dimension().location().toString();
        g.enableScissor(x0, y0, x0 + SIZE, y0 + SIZE);
        MapLabels.quiet = true;
        try {
            for (AtlasContents.Sheet s : AtlasItem.contents(atlas).maps()) {
                if (!s.dimension().equals(dim) || Math.abs(s.x() - px) > s.half() + VIEW || Math.abs(s.z() - pz) > s.half() + VIEW) {
                    continue;
                }
                MapItemSavedData data = mc.level.getMapData(new MapId(s.id()));
                if (data == null) {
                    continue; // not sent yet
                }
                PoseStack pose = g.pose();
                pose.pushPose();
                pose.translate(x0 + SIZE / 2f + (float) ((s.x() - s.half() - px) * perBlock),
                        y0 + SIZE / 2f + (float) ((s.z() - s.half() - pz) * perBlock), 0);
                float k = perBlock * (1 << s.scale());
                pose.scale(k, k, 1);
                mc.gameRenderer.getMapRenderer().render(pose, g.bufferSource(), new MapId(s.id()), data, false, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
            g.flush();
            AtlasLayers.minimap(g, AtlasLayers.view(mc.level.dimension(), px, pz, SIZE, SIZE, perBlock, false),
                    x0, y0, SIZE, px, pz, perBlock); // other systems' layers: air, charted nests, the scanner's richness (#2105)
            for (com.cybersicilian.exile_core.company.CompanyNet.Mark m : com.cybersicilian.exile_core.company.client.CompanyClient.marks()) {
                int mx = Math.round(x0 + SIZE / 2f + (float) ((m.x() - px) * perBlock));
                int mz = Math.round(y0 + SIZE / 2f + (float) ((m.z() - pz) * perBlock));
                g.fill(mx - 1, mz - 1, mx + 2, mz + 2, 0xFF1A1008); // a party member, docs/companies.md
                g.fill(mx, mz, mx + 1, mz + 1, CompassBar.ALLY | 0xFF000000);
            }
        } finally {
            MapLabels.quiet = false;
            g.disableScissor();
        }
        if (Survey.carries(player, Instrument.COMPASS)) { // without one you can't tell which way you face on it
            arrow(g, x0 + SIZE / 2f, y0 + SIZE / 2f, player.getViewYRot(tick));
            g.fill(x0 + SIZE / 2, y0 - 2, x0 + SIZE / 2 + 1, y0 + 2, 0xFFC03A2A); // north, on the rim
        }
    }

    /** You: a small arrow pointing the way you face (the atlas screen draws it too). */
    static void arrow(GuiGraphics g, float cx, float cy, float yaw) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 50);
        pose.mulPose(Axis.ZP.rotationDegrees(yaw + 180));
        int ink = 0xFF1A1008;
        int fill = 0xFFF2EEE0;
        g.fill(-2, -3, 3, 4, ink);
        g.fill(-1, -4, 2, -3, ink);
        g.fill(-1, -2, 2, 3, fill);
        g.fill(0, -3, 1, -2, fill);
        pose.popPose();
    }
}
