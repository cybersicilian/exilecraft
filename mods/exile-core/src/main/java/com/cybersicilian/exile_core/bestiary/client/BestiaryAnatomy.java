package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile.rules.bestiary.Taxon;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector2f;

/**
 * The notes pointed at a creature's sketch: a learned term and a remark for a part of the body, joined to that part by a
 * line. A note is written for a creature or for any rank of its lineage ({@code tools/bestiary/anatomy.csv}); a page takes
 * the closest rank's notes first, then fills up from the ranks above, one for each part.
 */
final class BestiaryAnatomy {
    /** Turned a little from the side, so a head and a tail both show. */
    static final float POSE = 215f;
    private static final int MOST = 4;

    /** A part of the body: where to look for it on the figure, from 1 (its front, or its top) to -1 (its back, or its feet). */
    private enum Part {
        HEAD(0.7f, 1f), EYE(0.8f, 0.75f), MOUTH(1f, 0.5f), NECK(0.3f, 0.6f), ARM(0.6f, 0.1f), WING(-0.5f, 0.9f), BACK(-0.2f, 0.7f),
        BELLY(0f, -0.2f), LEG(0.3f, -0.6f), FOOT(0.2f, -1f), TAIL(-1f, 0.2f);

        final float front, up;

        Part(float front, float up) {
            this.front = front;
            this.up = up;
        }

        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private record Note(Part part, String text) {}

    private String notesOf = "", pointsOf = "";
    private List<Note> notes = List.of();
    private Map<Part, Vector2f> points = Map.of();

    /** Whether anything is written for this creature's body. */
    boolean any(String entity) {
        if (!entity.equals(notesOf)) {
            notesOf = entity;
            notes = find(entity);
        }
        return !notes.isEmpty();
    }

    /**
     * Writes the notes down both sides of the plate {@code x, y, w, h}, whose figure stands in the middle {@code figureW},
     * half on each side as the parts lie.
     */
    void draw(GuiGraphics g, Font font, BestiaryPlates plates, String entity, LivingEntity model, int x, int y, int w, int h, int figureW) {
        if (!any(entity)) return;
        String at = entity + " " + x + " " + y + " " + w + " " + h;
        if (!at.equals(pointsOf)) {
            pointsOf = at;
            points = points(plates.outline(entity, model, x + (w - figureW) / 2, y, figureW, h, POSE));
        }
        if (points.isEmpty()) return;
        PlateNotes.draw(g, font, notes.stream().map(n -> new PlateNotes.Note(n.text, points.get(n.part))).toList(), x, y, w, h, figureW);
    }

    /** Each part's place: the drawn point nearest to where that part of a body is. The figure's front is on the left. */
    private static Map<Part, Vector2f> points(List<Vector2f> outline) {
        if (outline.isEmpty()) return Map.of();
        float x0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y0 = Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (Vector2f p : outline) {
            x0 = Math.min(x0, p.x);
            x1 = Math.max(x1, p.x);
            y0 = Math.min(y0, p.y);
            y1 = Math.max(y1, p.y);
        }
        Map<Part, Vector2f> out = new EnumMap<>(Part.class);
        for (Part part : Part.values()) {
            Vector2f at = new Vector2f(x0 + (x1 - x0) * (1 - part.front) / 2, y0 + (y1 - y0) * (1 - part.up) / 2);
            outline.stream().min(Comparator.comparingDouble(p -> p.distanceSquared(at))).ifPresent(p -> out.put(part, p));
        }
        return out;
    }

    /** This creature's notes: its own, its species', then each rank's above, no part twice. */
    private static List<Note> find(String entity) {
        Map<Part, String> out = new EnumMap<>(Part.class);
        for (String of : ranks(entity)) {
            for (Part part : Part.values()) {
                String key = key(of, part);
                if (out.size() < MOST && Language.getInstance().has(key)) out.putIfAbsent(part, Language.getInstance().getOrDefault(key));
            }
        }
        return out.entrySet().stream().map(e -> new Note(e.getKey(), e.getValue())).toList();
    }

    /** The entity, then its names from the species up: {@code Canis lupus hiemalis}, {@code Canis lupus}, {@code Canis}, the family, and so on. */
    private static List<String> ranks(String entity) {
        List<String> out = new ArrayList<>(List.of(entity.replace(':', '.')));
        List<String> lineage = TaxonTooltips.systema().lineage(entity);
        for (int i = lineage.size() - 1; i >= 0; i--) {
            out.add(lineage.get(i));
            Optional<Taxon> t = i == lineage.size() - 1 ? TaxonTooltips.systema().taxon(entity) : Optional.empty();
            t.map(n -> n.genus() + " " + n.species()).filter(n -> !n.equals(lineage.get(lineage.size() - 1))).ifPresent(out::add);
        }
        return out;
    }

    static String key(String of, Part part) {
        return "exile_bestiary.anatomy." + of.toLowerCase(Locale.ROOT).replace(' ', '_').replace('/', '.') + "." + part.id();
    }
}
