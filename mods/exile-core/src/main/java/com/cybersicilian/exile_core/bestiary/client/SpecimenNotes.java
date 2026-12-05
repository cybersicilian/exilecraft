package com.cybersicilian.exile_core.bestiary.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import org.joml.Vector2f;

/**
 * The notes pointed at a plant's or a mineral's sketch, {@code exile_cabinet.note.<page>.<part>}: written for the page or
 * for a rank over it ({@code tools/bestiary/cabinet_notes.csv}), and settled for each page when the book is generated.
 */
final class SpecimenNotes {
    /** A part, and where to look for it on the figure, from -1 (its left, or its foot) to 1 (its right, or its top). */
    private enum Part {
        CROWN(0f, 1f), LEAF(-0.7f, 0.4f), BUD(0.3f, 0.8f), FLOWER(0.1f, 0.9f), FRUIT(0.6f, 0.3f), SEED(0.3f, -0.2f), BARK(0.1f, -0.5f),
        STEM(0f, -0.4f), THORN(-0.4f, -0.2f), ROOT(0f, -1f), CAP(0.2f, 0.9f), GILL(-0.4f, 0.3f), FROND(0.8f, 0.5f),
        TOP(0f, 1f), FACE(-0.5f, -0.2f), EDGE(1f, 0.2f), VEIN(0.5f, -0.4f), HEART(0f, 0f), GRAIN(-0.3f, -0.6f), BASE(0.2f, -1f);

        final float across, up;

        Part(float across, float up) {
            this.across = across;
            this.up = up;
        }

        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private String notesOf = "", pointsOf = "";
    private Map<Part, String> notes = Map.of();
    private List<PlateNotes.Note> placed = List.of();

    /** Whether anything is written for this page's parts. */
    boolean any(String path) {
        if (!path.equals(notesOf)) {
            notesOf = path;
            notes = new EnumMap<>(Part.class);
            for (Part part : Part.values()) {
                String key = "exile_cabinet.note." + path + "." + part.id();
                if (Language.getInstance().has(key)) notes.put(part, Language.getInstance().getOrDefault(key));
            }
        }
        return !notes.isEmpty();
    }

    /** Writes the notes down both sides of the plate {@code x, y, w, h}, whose scene stands in the middle {@code figureW}. */
    void draw(GuiGraphics g, Font font, String path, SpecimenScene scene, int x, int y, int w, int h, int figureW) {
        if (!any(path)) return;
        String at = path + " " + x + " " + y + " " + w + " " + h;
        if (!at.equals(pointsOf)) {
            pointsOf = at;
            placed = place(SpecimenPlates.outline(scene, x + (w - figureW) / 2, y, figureW, h));
        }
        PlateNotes.draw(g, font, placed, x, y, w, h, figureW);
    }

    /** Each note at the drawn point nearest to where its part is. */
    private List<PlateNotes.Note> place(List<Vector2f> outline) {
        PlateInk.Box b = PlateInk.Box.of(outline);
        List<PlateNotes.Note> out = new ArrayList<>();
        for (Map.Entry<Part, String> e : notes.entrySet()) {
            Vector2f at = new Vector2f(b.x0() + (b.x1() - b.x0()) * (1 + e.getKey().across) / 2, b.y0() + (b.y1() - b.y0()) * (1 - e.getKey().up) / 2);
            outline.stream().min(Comparator.comparingDouble(p -> p.distanceSquared(at))).ifPresent(p -> out.add(new PlateNotes.Note(e.getValue(), p)));
        }
        return out;
    }
}
