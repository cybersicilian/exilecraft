package com.cybersicilian.exile_legends.reeve.client;

import com.cybersicilian.exile_legends.ExileLegends;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Draws on one sheet in its own units: from its upper left corner, y down, {@code z} out toward the reader. The pose
 * itself stays y up, so quads, items and creatures keep their winding; only text is turned over.
 */
final class PosterPainter {
    static final RenderType PAPER = RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "textures/entity/notice_board_sheets.png"));
    private static final float SHEET = 256;
    /** How thin things are pressed onto the paper. */
    private static final float FLAT = 0.03f;
    /** Words are never set smaller than this; what still does not fit is cut. */
    private static final float SMALLEST = 0.3f;

    /** Portraits' sitters by entity type, made once per world; empty for a type that cannot be made or drawn. */
    private static final Map<String, Optional<LivingEntity>> SITTERS = new HashMap<>();
    @Nullable private static ClientLevel sittersOf;

    static {
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (!e.getLevel().isClientSide() || e.getLevel() != sittersOf) return;
            sittersOf = null;
            SITTERS.clear();
        });
    }

    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final int light;

    PosterPainter(PoseStack pose, MultiBufferSource buffers, int light) {
        this.pose = pose;
        this.buffers = buffers;
        this.light = light;
    }

    /** A piece of the sheet of papers, {@code w} by {@code h} of its pixels from (u, v), one unit a pixel. */
    void piece(float x, float y, float z, int w, int h, int u, int v) {
        VertexConsumer vc = buffers.getBuffer(PAPER);
        PoseStack.Pose p = pose.last();
        corner(vc, p, x, -y - h, z, u, v + h);
        corner(vc, p, x + w, -y - h, z, u + w, v + h);
        corner(vc, p, x + w, -y, z, u + w, v);
        corner(vc, p, x, -y, z, u, v);
    }

    private void corner(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(255, 255, 255, 255).setUv(u / SHEET, v / SHEET)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
    }

    /** A picture of an item {@code size} across, its middle at (cx, cy), pressed flat. */
    void item(ItemStack stack, float cx, float cy, float z, float size) {
        if (stack.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(cx, -cy, z);
        pose.scale(size, size, FLAT * size);
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        pose.popPose();
    }

    /** A creature's portrait filling a box, turned a little aside; false when it cannot be drawn. */
    boolean portrait(String type, float x, float y, float z, float w, float h) {
        LivingEntity sitter = sitter(type).orElse(null);
        if (sitter == null) return false;
        float scale = Math.min(w / Math.max(0.6f, sitter.getBbWidth() * 1.3f), h / Math.max(0.6f, sitter.getBbHeight() * 1.1f));
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        pose.pushPose();
        pose.translate(x + w / 2, -y - h + 0.5f, z);
        pose.scale(scale, scale, FLAT * scale);
        pose.mulPose(Axis.YP.rotationDegrees(25));
        dispatcher.setRenderShadow(false);
        try {
            dispatcher.render(sitter, 0, 0, 0, 0, 1, pose, buffers, light);
            return true;
        } catch (RuntimeException e) {   // another mod's renderer that only draws a creature alive in the world
            ExileLegends.LOG.warn("No portrait of {} for the notice board: {}", type, e.toString());
            SITTERS.put(type, Optional.empty());
            return false;
        } finally {
            dispatcher.setRenderShadow(true);
            pose.popPose();
        }
    }

    private static Optional<LivingEntity> sitter(String type) {
        ClientLevel level = Minecraft.getInstance().level;
        if (type.isEmpty() || level == null) return Optional.empty();
        if (level != sittersOf) {
            SITTERS.clear();
            sittersOf = level;
        }
        return SITTERS.computeIfAbsent(type, t -> {
            ResourceLocation id = ResourceLocation.tryParse(t);
            EntityType<?> kind = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
            try {
                return kind != null && kind.create(level) instanceof LivingEntity e ? Optional.of(e) : Optional.empty();
            } catch (RuntimeException e) {
                ExileLegends.LOG.warn("No portrait of {} for the notice board: {}", t, e.toString());
                return Optional.empty();
            }
        });
    }

    /** One line in a box, shrunk to fit it, in its middle. */
    void line(Component words, float x, float y, float z, float w, float h, int colour) {
        Font font = Minecraft.getInstance().font;
        int wide = font.width(words);
        if (wide == 0) return;
        float scale = Math.min(h / font.lineHeight, w / wide);
        write(words.getVisualOrderText(), x + (w - wide * scale) / 2, y + (h - font.lineHeight * scale) / 2, z, scale, colour);
    }

    /** Words wrapped into a box from its top, as large as they fit up to {@code most}. */
    void words(Component words, float x, float y, float z, float w, float h, float most, int colour) {
        Font font = Minecraft.getInstance().font;
        float scale = most;
        List<FormattedCharSequence> lines = font.split(words, (int) (w / scale));
        while (lines.size() * font.lineHeight * scale > h && scale > SMALLEST) {
            scale *= 0.9f;
            lines = font.split(words, (int) (w / scale));
        }
        float step = font.lineHeight * scale;
        for (int i = 0; i < lines.size() && (i + 1) * step <= h + 0.01f; i++) {
            write(lines.get(i), x + (w - font.width(lines.get(i)) * scale) / 2, y + i * step, z, scale, colour);
        }
    }

    private void write(FormattedCharSequence line, float x, float y, float z, float scale, int colour) {
        pose.pushPose();
        pose.translate(x, -y, z);
        pose.scale(scale, -scale, scale);
        Minecraft.getInstance().font.drawInBatch(line, 0, 0.5f, colour, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
