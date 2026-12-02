package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.ui.client.SketchFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The bestiary's sketches: creatures stood on a page, each in its own frame, at a size and facing the page asks for, and
 * all of them inked at once as pencil drawings ({@link SketchFrame} reads the whole page's drawing back once, so ten
 * sketches cost what one does). A creature that cannot be made or drawn is left out from then on.
 */
final class BestiaryPlates {
    /** Facing the reader, its side and its back (body yaw). */
    static final float FRONT = 180f, SIDE = 90f, BACK = 0f;
    private static final int MODELS = 12;

    /** One creature in the frame {@code x, y, w, h}, its feet at ({@code cx}, {@code feet}), {@code perBlock} page units to a block. */
    private record Figure(String id, LivingEntity who, int x, int y, int w, int h, float cx, float feet, float perBlock, float yaw) {}

    private final List<Figure> figures = new ArrayList<>();
    private final Set<String> unrenderable = new HashSet<>();
    private final Map<String, LivingEntity> models = new LinkedHashMap<>(MODELS, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, LivingEntity> eldest) { return size() > MODELS; }
    };

    /** The creature itself, made once; null when it cannot be. */
    @Nullable LivingEntity model(String entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || unrenderable.contains(entity)) return null;
        LivingEntity kept = models.get(entity);
        if (kept != null && kept.level() == mc.level) return kept;
        try {
            if (BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(entity)).map(t -> t.create(mc.level)).orElse(null)
                    instanceof LivingEntity made) {
                models.put(entity, made);
                return made;
            }
        } catch (RuntimeException unmakeable) {
            ExileCore.LOGGER.debug("Bestiary: {} cannot be drawn: {}", entity, unmakeable.getMessage());
        }
        unrenderable.add(entity);
        return null;
    }

    /** Page units to a block at which the creature fills most of a frame. */
    static float fit(LivingEntity who, int w, int h) {
        return Math.min(w * 0.72f / Math.max(0.1f, who.getBbWidth()), h * 0.78f / Math.max(0.1f, who.getBbHeight()));
    }

    /** Stands the creature in a frame, as large as fits, turned to {@code yaw}. */
    void stand(String id, LivingEntity who, int x, int y, int w, int h, float yaw) {
        float s = fit(who, w, h);
        add(id, who, x, y, w, h, x + w / 2f, y + h / 2f + who.getBbHeight() * s / 2, s, yaw);
    }

    /** Where each point of the creature lands on the page, stood as {@link #stand} stands it; none when it cannot be drawn. */
    List<Vector2f> outline(String id, LivingEntity who, int x, int y, int w, int h, float yaw) {
        float s = fit(who, w, h);
        Figure f = new Figure(id, who, x, y, w, h, x + w / 2f, y + h / 2f + who.getBbHeight() * s / 2, s, yaw);
        Points pen = new Points(f);
        PoseStack at = new PoseStack();
        at.translate(f.cx, f.feet, 0);
        at.scale(s, s, -s);
        at.mulPose(new Quaternionf().rotateZ((float) Math.PI));
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        posed(f, () -> {
            dispatcher.overrideCameraOrientation(new Quaternionf().rotateY((float) Math.PI));
            dispatcher.setRenderShadow(false);
            dispatcher.render(who, 0, 0, 0, 0f, 1f, at, type -> pen, LightTexture.FULL_BRIGHT);
            dispatcher.setRenderShadow(true);
        });
        return unrenderable.contains(id) ? List.of() : pen.at;
    }

    void add(String id, LivingEntity who, int x, int y, int w, int h, float cx, float feet, float perBlock, float yaw) {
        figures.add(new Figure(id, who, x, y, w, h, cx, feet, perBlock, yaw));
    }

    /** Inks every creature stood since the last call, inside the page box {@code x, y, w, h}. */
    void ink(GuiGraphics g, int x, int y, int w, int h) {
        if (figures.isEmpty()) return;
        // the Ledger draws scaled up, but a scissor box is in screen space: map the page's boxes out of its pose and
        // draw the creatures unscaled there, at the scaled size
        Matrix4f m = g.pose().last().pose();
        float k = m.m00(), tx = m.m30(), ty = m.m31();
        List<Figure> all = List.copyOf(figures);
        figures.clear();
        g.pose().pushPose();
        g.pose().setIdentity();
        SketchFrame.draw(g, Math.round(tx + x * k), Math.round(ty + y * k), Math.round(w * k), Math.round(h * k), LedgerScreen.INK, k,
                page -> all.forEach(f -> draw(page, f, k, tx, ty)));
        g.pose().popPose();
    }

    private void draw(GuiGraphics page, Figure f, float k, float tx, float ty) {
        page.enableScissor(Math.round(tx + f.x * k), Math.round(ty + f.y * k), Math.round(tx + (f.x + f.w) * k), Math.round(ty + (f.y + f.h) * k));
        Minecraft mc = Minecraft.getInstance();
        posed(f, () -> {
            // a pen of its own, so a renderer that throws half way leaves the page's pose alone
            GuiGraphics pen = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            InventoryScreen.renderEntityInInventory(pen, tx + f.cx * k, ty + f.feet * k, f.perBlock * k, new Vector3f(),
                    new Quaternionf().rotateZ((float) Math.PI), new Quaternionf(), f.who);
        });
        page.disableScissor();
    }

    /** Draws a creature turned as its figure says, then as it was; one that throws is left out from then on. */
    private void posed(Figure f, Runnable draw) {
        if (unrenderable.contains(f.id)) return;
        LivingEntity who = f.who;
        float body = who.yBodyRot, yaw = who.getYRot(), pitch = who.getXRot(), head = who.yHeadRot, headO = who.yHeadRotO;
        try {
            who.yBodyRot = f.yaw;
            who.setYRot(f.yaw);
            who.setXRot(0);
            who.yHeadRot = who.yHeadRotO = f.yaw;
            draw.run();
        } catch (RuntimeException undrawable) {
            unrenderable.add(f.id);
            Minecraft.getInstance().getEntityRenderDispatcher().setRenderShadow(true);
            ExileCore.LOGGER.debug("Bestiary: {} cannot be drawn: {}", f.id, undrawable.getMessage());
        } finally {
            who.yBodyRot = body;
            who.setYRot(yaw);
            who.setXRot(pitch);
            who.yHeadRot = head;
            who.yHeadRotO = headO;
        }
    }

    /** A pen that only notes where each point falls, inside the figure's own frame. */
    private static final class Points implements VertexConsumer {
        final List<Vector2f> at = new ArrayList<>();
        private final Figure f;

        Points(Figure f) { this.f = f; }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (x >= f.x && x < f.x + f.w && y >= f.y && y < f.y + f.h) at.add(new Vector2f(x, y));
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override
        public VertexConsumer setUv(float u, float v) { return this; }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
