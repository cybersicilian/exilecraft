package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The bestiary's sketches: creatures stood on a page, each in its own frame, at a size and facing the page asks for, and
 * all of them inked at once ({@link PlateInk}), each over as much watercolour as the reader has studied it
 * ({@link #studied}, {@link PlateInk#wash}; you and the people fully painted); the fish gallery draws its fish with it
 * too. A creature that cannot be made or drawn is left out from then on.
 */
public final class BestiaryPlates {
    /** Facing the reader, its side and its back (body yaw). */
    public static final float FRONT = 180f, SIDE = 90f, BACK = 0f;
    private static final int MODELS = 12;

    /** You, beside a creature to show its size. */
    static final String YOU = "you";

    /** One creature in the frame {@code x, y, w, h}, its feet at ({@code cx}, {@code feet}), {@code perBlock} page units to a block. */
    private record Figure(String id, LivingEntity who, int x, int y, int w, int h, float cx, float feet, float perBlock, float yaw) {}

    private final List<Figure> figures = new ArrayList<>();
    private final Set<String> unrenderable = new HashSet<>();
    private final Map<String, PlateInk.Box> reaches = new HashMap<>();
    private Map<String, Float> washes = Map.of();
    private @Nullable BestiaryView studied;
    private final Map<String, LivingEntity> models = new LinkedHashMap<>(MODELS, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, LivingEntity> eldest) { return size() > MODELS; }
    };

    /** Reads how far each creature has been studied from {@code view}, for the washes; cheap when the view is the last one. */
    public void studied(BestiaryView view) {
        if (view == studied) return;
        studied = view;
        Map<String, Float> out = new HashMap<>();
        for (BestiaryView.Page p : view.pages()) out.put(p.entity(), PlateInk.wash(p.track()));
        washes = out;
    }

    private float wash(String id) {
        return id.equals(YOU) || id.equals(Ecology.PEOPLE) ? 1f : washes.getOrDefault(id, 0f);
    }

    /** The creature itself, made once; null when it cannot be. */
    public @Nullable LivingEntity model(String entity) {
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

    /** How far the creature's drawing reaches round its feet, in blocks, turned to {@code yaw}; y runs down the page. */
    PlateInk.Box reach(String id, LivingEntity who, float yaw) {
        return reaches.computeIfAbsent(id + " " + yaw, k -> {
            List<Vector2f> seen = points(id, who, 0, 0, 1, yaw);
            float half = who.getBbWidth() / 2;
            return seen.isEmpty() ? new PlateInk.Box(-half, -who.getBbHeight(), half, 0) : PlateInk.Box.of(seen);
        });
    }

    /** Stands the creature in the middle of a frame, as large as fits, turned to {@code yaw}. */
    public void stand(String id, LivingEntity who, int x, int y, int w, int h, float yaw) { figures.add(figure(id, who, x, y, w, h, yaw)); }

    private Figure figure(String id, LivingEntity who, int x, int y, int w, int h, float yaw) {
        PlateInk.Box reach = reach(id, who, yaw);
        float s = Math.min(w * 0.92f / Math.max(0.1f, reach.x1() - reach.x0()), h * 0.92f / Math.max(0.1f, reach.y1() - reach.y0()));
        float cx = x + w / 2f - s * (reach.x0() + reach.x1()) / 2, feet = y + h / 2f - s * (reach.y0() + reach.y1()) / 2;
        return new Figure(id, who, x, y, w, h, cx, feet, s, yaw);
    }

    /** Points all over the creature, where they land on the page, stood as {@link #stand} stands it; none when it cannot be drawn. */
    List<Vector2f> outline(String id, LivingEntity who, int x, int y, int w, int h, float yaw) {
        Figure f = figure(id, who, x, y, w, h, yaw);
        return points(id, who, f.cx, f.feet, f.perBlock, yaw);
    }

    private List<Vector2f> points(String id, LivingEntity who, float cx, float feet, float s, float yaw) {
        Figure f = new Figure(id, who, 0, 0, 0, 0, cx, feet, s, yaw);
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        List<Vector2f> out = new ArrayList<>();
        posed(f, () -> {
            PlateOutline pen = new PlateOutline(dispatcher.getRenderer(who).getTextureLocation(who));
            PoseStack at = new PoseStack();
            at.translate(cx, feet, 0);
            at.scale(s, s, -s);
            at.mulPose(new Quaternionf().rotateZ((float) Math.PI));
            dispatcher.overrideCameraOrientation(new Quaternionf().rotateY((float) Math.PI));
            dispatcher.setRenderShadow(false);
            dispatcher.render(who, 0, 0, 0, 0f, 1f, at, pen::pen, LightTexture.FULL_BRIGHT);
            dispatcher.setRenderShadow(true);
            out.addAll(pen.points());
        });
        return out;
    }

    void add(String id, LivingEntity who, int x, int y, int w, int h, float cx, float feet, float perBlock, float yaw) {
        figures.add(new Figure(id, who, x, y, w, h, cx, feet, perBlock, yaw));
    }

    /** Inks every creature stood since the last call, inside the page box {@code x, y, w, h}. */
    public void ink(GuiGraphics g, int x, int y, int w, int h) {
        if (figures.isEmpty()) return;
        Map<Float, List<Figure>> byWash = new TreeMap<>();   // one pass per depth of study on the page
        for (Figure f : figures) byWash.computeIfAbsent(wash(f.id), k -> new ArrayList<>()).add(f);
        figures.clear();
        byWash.forEach((wash, all) -> PlateInk.draw(g, x, y, w, h, wash, (page, at) -> all.forEach(f -> draw(page, at, f))));
    }

    /** Fit once at a fixed angle so an animated turn neither pumps the scale nor caches every frame. */
    public void portrait(GuiGraphics g, String id, LivingEntity who, int x, int y, int size, float turn) {
        float angle = 135f;
        Figure fit = figure(id, who, x + 5, y + 5, size - 10, size - 10, angle);
        Figure pose = new Figure(id, who, x, y, size, size, fit.cx, fit.feet, fit.perBlock, angle + turn);
        g.enableScissor(x, y, x + size, y + size);
        try {
            Minecraft mc = Minecraft.getInstance();
            GuiGraphics pen = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            posed(pose, () -> InventoryScreen.renderEntityInInventory(pen, fit.cx, fit.feet, fit.perBlock,
                    new Vector3f(), new Quaternionf().rotateZ((float) Math.PI), new Quaternionf(), who));
        } finally {
            g.disableScissor();
        }
    }

    private void draw(GuiGraphics page, PlateInk.Page at, Figure f) {
        at.scissor(page, f.x, f.y, f.w, f.h);
        Minecraft mc = Minecraft.getInstance();
        posed(f, () -> {
            // a pen of its own, so a renderer that throws half way leaves the page's pose alone
            GuiGraphics pen = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            InventoryScreen.renderEntityInInventory(pen, at.x(f.cx), at.y(f.feet), f.perBlock * at.k(), new Vector3f(),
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
}
