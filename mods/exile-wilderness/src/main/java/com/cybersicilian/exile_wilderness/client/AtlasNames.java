package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The open atlas's place names and their icons ({@link AtlasScreen}), lettered as a printed atlas sets type: one size
 * whatever the zoom, each place once (a region spanning several sheets is lettered on each of them), and never one
 * name over another. The sheets themselves draw none of ours ({@link MapLabels#bare}), so an icon doesn't swell to a
 * thumbnail zoomed in or shrink to a speck zoomed out.
 *
 * Names go down in order of rank: lands, regions and seas first (few, and what makes the plate read as an atlas), then
 * towns, landmarks, peaks, waters and sites. A name that would touch one already down is left off, its icon too, so a
 * crowded corner thins out as you zoom out and fills in as you zoom in.
 */
final class AtlasNames {
    /** Names smaller than regions and seas are lettered only this close in. */
    static final float SMALL_NAMES = 0.25f;
    /** On screen, the icon a named place carries, and the clear space kept round each name. */
    private static final int ICON = 8;
    private static final float GAP = 2;
    private static final List<Label> RANK = List.of(Label.LAND, Label.REGION, Label.SEA, Label.VILLAGE, Label.CAVERN,
            Label.LANDMARK, Label.PEAK, Label.WATER, Label.SITE);

    private record Name(MapDecoration d, Label label, String text, float x, float y) {
    }

    private AtlasNames() {
    }

    /**
     * Letters the sheets' places over the plate {@code p} (x0, y0, x1, y1), centred on block (cx, cz) at {@code ppb}
     * GUI pixels a block.
     */
    static AtlasPhotos.Target draw(GuiGraphics g, ClientLevel level, int[] p, List<AtlasContents.Sheet> sheets, double cx, double cz, float ppb, int mouseX, int mouseY) {
        AtlasPhotos.Target hovered = null;
        float midX = (p[0] + p[2]) / 2f;
        float midY = (p[1] + p[3]) / 2f;
        List<Name> names = new ArrayList<>();
        Map<String, List<float[]>> placed = new HashMap<>();
        for (AtlasContents.Sheet s : sheets) {
            float k = ppb * (1 << s.scale());
            float left = midX + (float) ((s.x() - s.half() - cx) * ppb);
            float top = midY + (float) ((s.z() - s.half() - cz) * ppb);
            float size = 128 * k;
            if (left > p[2] + 60 || top > p[3] + 20 || left + size < p[0] - 60 || top + size < p[1] - 20) {
                continue; // off the plate
            }
            MapItemSavedData data = level.getMapData(new MapId(s.id()));
            if (data == null) {
                continue;
            }
            for (MapDecoration d : data.getDecorations()) {
                Label label = MapLabels.label(d);
                if (label == null || d.name().isEmpty() || (ppb < SMALL_NAMES && !MapLabels.large(d))) {
                    continue;
                }
                float x = left + (d.x() / 2f + 64) * k;
                float y = top + (d.y() / 2f + 64) * k;
                String text = d.name().get().getString();
                if (x < p[0] - 40 || x > p[2] + 40 || y < p[1] - 10 || y > p[3] + 10 || again(placed, text, x, y)) {
                    continue;
                }
                placed.computeIfAbsent(text, t -> new ArrayList<>()).add(new float[] {x, y});
                names.add(new Name(d, label, text, x, y));
            }
        }
        names.sort(Comparator.comparingInt((Name n) -> RANK.indexOf(n.label())));
        List<float[]> taken = new ArrayList<>();
        for (Name n : names) {
            float[] box = MapLabels.bounds(n.d(), n.x(), n.y(), ICON / 2f);
            if (box == null || clashes(taken, box)) {
                continue;
            }
            taken.add(box);
            if (mouseX >= p[0] && mouseX < p[2] && mouseY >= p[1] && mouseY < p[3]
                    && mouseX >= box[0] && mouseX <= box[2] && mouseY >= box[1] && mouseY <= box[3]) {
                hovered = new AtlasPhotos.Target(n.label(), n.text(),
                        (int) Math.floor(cx + (n.x() - midX) / ppb), (int) Math.floor(cz + (n.y() - midY) / ppb));
            }
            MapLabels.icon(g, n.d(), n.x(), n.y(), ICON);
            MapLabels.letter(g, n.d(), n.x(), n.y(), ICON / 2f);
        }
        g.flush();
        return hovered;
    }

    /** The same name already lettered close by: the same place on a neighbouring sheet. */
    private static boolean again(Map<String, List<float[]>> placed, String text, float x, float y) {
        for (float[] at : placed.getOrDefault(text, List.of())) {
            if (Math.abs(at[0] - x) < 120 && Math.abs(at[1] - y) < 60) {
                return true;
            }
        }
        return false;
    }

    private static boolean clashes(List<float[]> taken, float[] b) {
        for (float[] t : taken) {
            if (b[0] - GAP < t[2] && t[0] < b[2] + GAP && b[1] - GAP < t[3] && t[1] < b[3] + GAP) {
                return true;
            }
        }
        return false;
    }
}
