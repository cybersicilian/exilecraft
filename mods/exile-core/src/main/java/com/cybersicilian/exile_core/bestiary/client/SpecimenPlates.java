package com.cybersicilian.exile_core.bestiary.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Vector2f;

/**
 * The Herbarium's and the Lapidary's sketches: each scene stood in its frame as large as fits, all inked at once
 * ({@link PlateInk}), over as much watercolour as the page set with {@link #wash} when it was stood.
 */
final class SpecimenPlates {
    private static final float FILLS = 0.84f;

    /** A scene in the frame {@code x, y, w, h}: its own origin's place on the page, and the page units to a block. */
    private record Figure(SpecimenScene scene, int x, int y, int w, int h, float ox, float oy, float perBlock, float wash) {
        static Figure of(SpecimenScene scene, int x, int y, int w, int h) { return of(scene, x, y, w, h, 0f); }

        static Figure of(SpecimenScene scene, int x, int y, int w, int h, float wash) {
            PlateInk.Box b = PlateInk.Box.of(scene.points());
            float s = Math.min(w * FILLS / Math.max(0.1f, b.x1() - b.x0()), h * FILLS / Math.max(0.1f, b.y1() - b.y0()));
            return new Figure(scene, x, y, w, h, x + w / 2f - s * (b.x0() + b.x1()) / 2, y + h / 2f - s * (b.y0() + b.y1()) / 2, s, wash);
        }
    }

    private final List<Figure> figures = new ArrayList<>();
    private float wash;

    /** How much watercolour the scenes stood from now on carry, 0 to 1 ({@link PlateInk#wash}). */
    void wash(float wash) { this.wash = wash; }

    /** Stands a scene in a frame, as large as fits. */
    void stand(SpecimenScene scene, int x, int y, int w, int h) { figures.add(Figure.of(scene, x, y, w, h, wash)); }

    /** Where each point of the scene lands on the page, stood as {@link #stand} stands it. */
    static List<Vector2f> outline(SpecimenScene scene, int x, int y, int w, int h) {
        Figure f = Figure.of(scene, x, y, w, h);
        return scene.points().stream().map(p -> new Vector2f(f.ox + p.x * f.perBlock, f.oy + p.y * f.perBlock)).toList();
    }

    /** Inks every scene stood since the last call, inside the page box {@code x, y, w, h}. */
    void ink(GuiGraphics g, int x, int y, int w, int h) {
        if (figures.isEmpty()) return;
        Map<Float, List<Figure>> byWash = new TreeMap<>();   // one pass per depth of study on the page
        for (Figure f : figures) byWash.computeIfAbsent(f.wash, k -> new ArrayList<>()).add(f);
        figures.clear();
        byWash.forEach((depth, all) -> PlateInk.draw(g, x, y, w, h, depth, (page, at) -> all.forEach(f -> draw(page, at, f))));
    }

    private static void draw(GuiGraphics page, PlateInk.Page at, Figure f) {
        at.scissor(page, f.x, f.y, f.w, f.h);
        PoseStack pose = page.pose();
        pose.pushPose();
        pose.translate(at.x(f.ox), at.y(f.oy), 150);
        float s = f.perBlock * at.k();
        pose.scale(s, -s, s);
        if (f.scene.flatLit()) Lighting.setupForFlatItems();
        else Lighting.setupFor3DItems();
        f.scene.render(pose, page.bufferSource());
        page.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
        page.disableScissor();
    }
}
