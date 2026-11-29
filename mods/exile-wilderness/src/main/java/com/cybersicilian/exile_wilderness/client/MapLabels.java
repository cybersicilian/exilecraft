package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.places.PlaceMaps;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.MapDecorationTextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.client.gui.map.IMapDecorationRenderer;
import net.neoforged.neoforge.client.gui.map.RegisterMapDecorationRenderersEvent;
import org.joml.Matrix4f;

/**
 * Letters the place names {@link PlaceMaps} puts on maps the way a surveyor would: ink on the parchment with a pale
 * halo so it reads over any ground, regions in brown, water in blue italics, each a fixed size (vanilla squeezes a
 * decoration's name to 25 pixels, too small for "The Harrowthorn Heights"). Peaks, villages and landmarks get a small
 * inked icon with their name under it.
 */
final class MapLabels {
    /** Set while the minimap draws: icons only, no names (too small to read there). */
    static boolean quiet;

    private record Style(int ink, int halo, float scale, boolean italic, boolean icon) implements IMapDecorationRenderer {
        @Override
        public boolean render(MapDecoration d, PoseStack pose, MultiBufferSource buffers, MapItemSavedData data,
                              MapDecorationTextureManager textures, boolean inFrame, int light, int index) {
            float x = d.x() / 2f + 64;
            float y = d.y() / 2f + 64;
            float z = -0.02f - index * 0.001f;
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

    static void register(RegisterMapDecorationRenderersEvent event) {
        style(event, Label.REGION, new Style(0xFF4A2F18, PARCHMENT, 0.5f, false, false));
        style(event, Label.SEA, new Style(0xFF1E3E6E, 0xFFCFE0EE, 0.5f, true, false));
        style(event, Label.WATER, new Style(0xFF1E4A80, PARCHMENT, 0.4f, true, false));
        style(event, Label.PEAK, new Style(0xFF3A2A1C, PARCHMENT, 0.4f, false, true));
        style(event, Label.VILLAGE, new Style(0xFF2E4A1E, PARCHMENT, 0.4f, false, true));
        style(event, Label.LANDMARK, new Style(0xFF6A2418, PARCHMENT, 0.4f, false, true));
    }

    private static void style(RegisterMapDecorationRenderersEvent event, Label label, Style style) {
        event.register(PlaceMaps.TYPE.get(label).get(), style);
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
