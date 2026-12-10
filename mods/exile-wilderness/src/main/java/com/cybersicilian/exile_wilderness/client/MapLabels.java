package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.places.PlaceMaps;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.MapDecorationTextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.client.gui.map.IMapDecorationRenderer;
import net.neoforged.neoforge.client.gui.map.RegisterMapDecorationRenderersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.joml.Matrix4f;

/**
 * Letters the place names {@link PlaceMaps} puts on maps the way a surveyor would: ink on the parchment with a pale
 * halo so it reads over any ground, regions in brown, water in blue italics, each a fixed size (vanilla squeezes a
 * decoration's name to 25 pixels, too small for "The Harrowthorn Heights"). Peaks, villages and landmarks get a small
 * inked icon with their name under it; a town below the ground its cave-mouth icon and its depth after its name (#2753).
 */
final class MapLabels {
    /** Set while the minimap draws: icons only, no names (too small to read there). */
    static boolean quiet;
    /** Set while the atlas screen draws its sheets: none of ours at all, since {@link AtlasNames} sets them itself. */
    static boolean bare;

    private record Style(int ink, int halo, float scale, boolean italic, boolean icon) implements IMapDecorationRenderer {
        @Override
        public boolean render(MapDecoration d, PoseStack pose, MultiBufferSource buffers, MapItemSavedData data,
                              MapDecorationTextureManager textures, boolean inFrame, int light, int index) {
            float x = d.x() / 2f + 64;
            float y = d.y() / 2f + 64;
            float z = -0.02f - index * 0.001f;
            if (bare) {
                return true;
            }
            if (icon) {
                pose.pushPose();
                pose.translate(x, y, z);
                pose.scale(3, 3, 3);
                sprite(pose.last().pose(), buffers, textures.get(d), light, index);
                pose.popPose();
            }
            if (d.name().isEmpty() || quiet) {
                return true;
            }
            Font font = Minecraft.getInstance().font;
            Component name = italic ? d.name().get().copy().withStyle(ChatFormatting.ITALIC) : d.name().get();
            FormattedCharSequence text = name.getVisualOrderText();
            float w = font.width(text) * scale;
            float left = Math.max(1, Math.min(127 - w, x - w / 2)); // keep it on the sheet
            float top = icon ? y + 3.5f : y - 4.5f * scale;
            pose.pushPose();
            pose.translate(left, top, z - 0.1f);
            pose.scale(scale, scale, 1);
            font.drawInBatch8xOutline(text, 0, 0, ink, halo, pose.last().pose(), buffers, light);
            pose.popPose();
            return true;
        }
    }

    private static final int PARCHMENT = 0xFFE9DDBA;

    private MapLabels() {
    }

    private static final Map<Label, Style> STYLES = new EnumMap<>(Map.of(
            Label.REGION, new Style(0xFF4A2F18, PARCHMENT, 0.5f, false, false),
            Label.SEA, new Style(0xFF1E3E6E, 0xFFCFE0EE, 0.5f, true, false),
            Label.WATER, new Style(0xFF1E4A80, PARCHMENT, 0.4f, true, false),
            Label.PEAK, new Style(0xFF3A2A1C, PARCHMENT, 0.4f, false, true),
            Label.VILLAGE, new Style(0xFF2E4A1E, PARCHMENT, 0.4f, false, true),
            Label.CAVERN, new Style(0xFF2E4A1E, PARCHMENT, 0.4f, false, true),
            Label.LANDMARK, new Style(0xFF6A2418, PARCHMENT, 0.4f, false, true),
            Label.SITE, new Style(0xFF4A3A26, PARCHMENT, 0.35f, true, false),
            Label.LAND, new Style(0xFF2A2014, PARCHMENT, 0.6f, false, false)));

    static void register(RegisterMapDecorationRenderersEvent event) {
        STYLES.forEach((label, style) -> event.register(PlaceMaps.TYPE.get(label).get(), style));
    }

    /** What kind of place name this decoration is, or null for any other decoration. */
    static Label label(MapDecoration d) {
        for (Map.Entry<Label, DeferredHolder<MapDecorationType, MapDecorationType>> e : PlaceMaps.TYPE.entrySet()) {
            if (d.type().is(e.getValue().getKey())) {
                return e.getKey();
            }
        }
        return null;
    }

    /** Whether this decoration is a place name we letter. */
    static boolean lettered(MapDecoration d) {
        return label(d) != null;
    }

    /** Regions, seas and lands: the names an atlas letters even zoomed far out. */
    static boolean large(MapDecoration d) {
        Label l = label(d);
        return l == Label.REGION || l == Label.SEA || l == Label.LAND;
    }

    /**
     * Letters a place name on a screen at a fixed size whatever the zoom (the atlas screen): centred on (x, y), or
     * under the icon for named places, whose icon reaches {@code iconHalf} pixels below the point.
     */
    static void letter(GuiGraphics g, MapDecoration d, float x, float y, float iconHalf) {
        Style style = STYLES.get(label(d));
        if (style == null || d.name().isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        Component name = style.italic ? d.name().get().copy().withStyle(ChatFormatting.ITALIC) : d.name().get();
        FormattedCharSequence text = name.getVisualOrderText();
        float scale = style.scale * 2; // a sheet's half-scale names, read at the screen's own size
        float w = font.width(text) * scale;
        float top = style.icon ? y + iconHalf + 1 : y - 4.5f * scale;
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x - w / 2, top, 40);
        pose.scale(scale, scale, 1);
        font.drawInBatch8xOutline(text, 0, 0, style.ink, style.halo, pose.last().pose(), g.bufferSource(), LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** A named place's icon on a screen, {@code size} pixels square, centred on (x, y); nothing for a bare name. */
    static void icon(GuiGraphics g, MapDecoration d, float x, float y, int size) {
        Style style = STYLES.get(label(d));
        if (style == null || !style.icon) {
            return;
        }
        TextureAtlasSprite s = Minecraft.getInstance().getMapDecorationTextures().get(d);
        g.blit(Math.round(x - size / 2f), Math.round(y - size / 2f), 40, size, size, s);
    }

    /**
     * The screen box (x0, y0, x1, y1) {@link #letter} and {@link #icon} fill for this decoration at (x, y), icon
     * included; null if it isn't one of ours.
     */
    static float[] bounds(MapDecoration d, float x, float y, float iconHalf) {
        Style style = STYLES.get(label(d));
        if (style == null || d.name().isEmpty()) {
            return null;
        }
        Font font = Minecraft.getInstance().font;
        float scale = style.scale * 2;
        float w = font.width(d.name().get()) * scale + (style.italic ? scale : 0);
        float top = style.icon ? y + iconHalf + 1 : y - 4.5f * scale;
        float[] box = {x - w / 2 - scale, top - scale, x + w / 2 + scale, top + 9 * scale};
        if (style.icon) {
            box[0] = Math.min(box[0], x - iconHalf);
            box[1] = y - iconHalf;
            box[2] = Math.max(box[2], x + iconHalf);
        }
        return box;
    }

    /** The decoration's icon, centred, as vanilla draws its own (a quad from -1 to 1 under the pose's scale). */
    private static void sprite(Matrix4f m, MultiBufferSource buffers, TextureAtlasSprite s, int light, int index) {
        VertexConsumer v = buffers.getBuffer(RenderType.text(s.atlasLocation()));
        float z = index * -0.001f;
        v.addVertex(m, -1, 1, z).setColor(-1).setUv(s.getU0(), s.getV1()).setLight(light);
        v.addVertex(m, 1, 1, z).setColor(-1).setUv(s.getU1(), s.getV1()).setLight(light);
        v.addVertex(m, 1, -1, z).setColor(-1).setUv(s.getU1(), s.getV0()).setLight(light);
        v.addVertex(m, -1, -1, z).setColor(-1).setUv(s.getU0(), s.getV0()).setLight(light);
    }
}
