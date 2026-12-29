package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces;
import com.cybersicilian.exile_wilderness.world.atlas.PartyMap;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces.Mark;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The atlas's Landmarks (#1814): a searchable list, down the right page's edge, of the peaks, villages, landmarks and
 * landforms its sheets letter. Hovering a row rings that place on the plate, or points to it from the plate's edge;
 * clicking it brings it to the middle. {@link AtlasScreen} owns the box and hands over input.
 */
final class LandmarkList {
    static final int WIDTH = 104;
    private static final int INK = 0xFF2A1A0C;
    private static final int RED_INK = 0xFFA8322A;
    private static final int HOVER = 0x40A8322A;
    private static final int ROW = 10;
    private static final float PRINT = 0.75f;

    private record Box(int x, int y, int w, int h, @Nullable Runnable click, @Nullable List<Component> tip) {
        boolean holds(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    /** Handwritten entries have no generated map decoration. */
    record Place(@Nullable Label label, String name, int x, int z) {}
    private List<AtlasPin> readPins = List.of();
    private List<PartyMap.Entry> shared = List.of();
    private String readDimension = "";

    private final Font font;
    private final Consumer<Place> centre;
    private final ListSearch<Place> search = new ListSearch<>(p -> p.name() + " " + kind(p.label()).getString());
    private final List<Box> boxes = new ArrayList<>();
    /** Kept while nothing changes: the search remembers rows by identity. */
    private List<Place> places = List.of();
    @Nullable
    private Place hovered;

    LandmarkList(Font font, Consumer<Place> centre) {
        this.font = font;
        this.centre = centre;
    }

    boolean isEmpty() {
        return places.isEmpty();
    }

    /** Game time of the last read, and how many sheets it read. */
    private long readAt = Long.MIN_VALUE;
    private int readSheets = -1;
    /** Ticks between reads: the server sends maps a half second apart, and a read walks every sheet's lettering. */
    private static final int READ_EVERY = 10;

    /**
     * Reads the sheets' lettering; far sheets arrive a moment after the atlas opens. Asked every frame, it reads
     * every {@link #READ_EVERY} ticks or when the sheets change (it used to walk every name of every sheet each frame).
     */
    void read(ClientLevel level, List<AtlasContents.Sheet> sheets, List<AtlasPin> pins) {
        String dim = level.dimension().location().toString();
        long now = level.getGameTime();
        var entries = PartyInk.entries(dim);
        if (shared == entries && readDimension.equals(dim) && pins.equals(readPins) && sheets.size() == readSheets && now >= readAt && now - readAt < READ_EVERY) {
            return;
        }
        shared = entries;
        readPins = pins;
        readDimension = dim;
        readAt = now;
        readSheets = sheets.size();
        List<AtlasPlaces.Seen> seen = new ArrayList<>();
        for (AtlasContents.Sheet s : sheets) {
            MapItemSavedData data = level.getMapData(new MapId(s.id()));
            if (data == null) {
                continue;
            }
            for (MapDecoration d : data.getDecorations()) {
                Label label = MapLabels.label(d);
                if (label != null && AtlasPlaces.listed(label) && d.name().isPresent()) {
                    double blocks = (1 << s.scale()) / 2.0; // a decoration counts half map pixels
                    seen.add(new AtlasPlaces.Seen(label, d.name().get().getString(), s.x() + d.x() * blocks, s.z() + d.y() * blocks, s.scale()));
                }
            }
        }
        List<Place> merged = new ArrayList<>();
        for (AtlasPin pin : pins) {
            if (pin.dimension().equals(dim)) merged.add(new Place(null, pin.name(), pin.x(), pin.z()));
        }
        for (var entry : shared) {
            var pin = entry.pin();
            if (entry.ping() || pins.contains(pin)) continue;
            String label = AtlasSymbols.text("shared_by", pin.name(), entry.by()).getString();
            merged.add(new Place(null, label, pin.x(), pin.z()));
        }
        for (var place : AtlasPlaces.merge(seen)) {
            merged.add(new Place(place.label(), place.name(), place.x(), place.z()));
        }
        if (!merged.equals(places)) {
            places = merged;
        }
    }

    /** Draws the list in its box (x0, y0, x1, y1) and notes the row under the mouse. */
    void draw(GuiGraphics g, int[] box, int mouseX, int mouseY) {
        boxes.clear();
        hovered = null;
        int w = box[2] - box[0];
        g.drawString(font, Component.translatable("screen.exile_wilderness.atlas.landmarks"), box[0], box[1], INK, false);
        g.fill(box[0], box[1] + 10, box[2], box[1] + 11, INK);
        int y = search.draw(g, font, box[0], box[1] + 15, w, places, filters(), (bx, by, bw, bh, click, tip) -> boxes.add(new Box(bx, by, bw, bh, click, tip)));
        List<Place> kept = search.kept();
        int rows = Math.max(1, (box[3] - 10 - y) / ROW);
        int from = search.scroll().from(kept.size(), rows, box[0], y, w, box[3] - y);
        search.scroll().arrows(g, font, box[0], box[3] - 9, rows, (bx, by, bw, bh, click, tip) -> boxes.add(new Box(bx, by, bw, bh, click, tip)));
        for (Place p : kept.subList(from, Math.min(kept.size(), from + rows))) {
            Box row = new Box(box[0], y, w, ROW, () -> centre.accept(p), List.of(Component.literal(p.name()), kind(p.label())));
            boxes.add(row);
            if (row.holds(mouseX, mouseY)) {
                hovered = p;
                g.fill(box[0], y, box[2], y + ROW, HOVER);
            }
            row(g, p, box[0], y, w);
            y += ROW;
        }
    }

    private void row(GuiGraphics g, Place p, int x, int y, int w) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x + 1, y + 1, 0);
        pose.scale(0.5f, 0.5f, 1);
        g.renderItem(new ItemStack(icon(p.label())), 0, 0);
        pose.popPose();
        pose.pushPose();
        pose.translate(x + 11, y + 2, 0);
        pose.scale(PRINT, PRINT, 1);
        g.drawString(font, font.plainSubstrByWidth(p.name(), Math.round((w - 12) / PRINT)), 0, 0, INK, false);
        pose.popPose();
    }

    AtlasPhotos.Target photoTarget() {
        if (hovered == null || hovered.label() == null) return null;
        return new AtlasPhotos.Target(hovered.label(), hovered.name(), hovered.x(), hovered.z());
    }

    void tooltip(GuiGraphics g, int mouseX, int mouseY) {
        for (Box b : boxes) {
            if (b.tip() != null && b.holds(mouseX, mouseY)) {
                g.renderComponentTooltip(font, b.tip(), mouseX, mouseY);
                return;
            }
        }
    }

    /** Rings the hovered place on the plate and names it, or points to it from the plate's edge. */
    void highlight(GuiGraphics g, int[] plate, double cx, double cz, float ppb) {
        if (hovered == null) {
            return;
        }
        Mark m = AtlasPlaces.onPlate(plate, (plate[0] + plate[2]) / 2.0 + (hovered.x() + 0.5 - cx) * ppb,
                (plate[1] + plate[3]) / 2.0 + (hovered.z() + 0.5 - cz) * ppb, 8);
        int r = 7 + (int) Math.round(1.5 * Math.sin(System.currentTimeMillis() / 180.0));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(m.x(), m.y(), 80);
        if (m.inside()) {
            g.renderOutline(-r - 1, -r - 1, 2 * r + 3, 2 * r + 3, RED_INK);
            g.renderOutline(-r, -r, 2 * r + 1, 2 * r + 1, RED_INK);
        } else {
            g.fill(-3, -3, 4, 4, RED_INK);
        }
        pose.popPose();
        int half = font.width(hovered.name()) / 2 + 2;
        int nx = Math.max(plate[0] + half, Math.min(plate[2] - half, Math.round(m.x())));
        int ny = m.y() + r + 14 > plate[3] ? Math.round(m.y()) - r - 13 : Math.round(m.y()) + r + 4;
        pose.pushPose();
        pose.translate(0, 0, 80);
        g.fill(nx - half, ny - 1, nx + half, ny + 9, 0xE0E9DDBA);
        g.drawString(font, hovered.name(), nx - half + 2, ny, RED_INK, false);
        pose.popPose();
    }

    // ---- input ----

    boolean clicked(double mx, double my) {
        search.focus(false);
        for (Box b : List.copyOf(boxes)) {
            if (b.click() != null && b.holds(mx, my)) {
                b.click().run();
                return true;
            }
        }
        return false;
    }

    boolean scrolled(double mx, double my, double dy) {
        return search.scrolled(mx, my, dy);
    }

    boolean charTyped(char ch, int modifiers) {
        return search.charTyped(ch, modifiers);
    }

    boolean keyPressed(int key, int scan, int modifiers) {
        return search.keyPressed(key, scan, modifiers);
    }

    private static List<Filter<Place>> filters() {
        List<Filter<Place>> out = new ArrayList<>();
        out.add(new Filter<>("kind", "pin", icon(null), kind(null), p -> p.label() == null));
        for (Label l : Label.values()) {
            if (AtlasPlaces.listed(l) && l != Label.CAVERN) { // towns below the ground stay under Villages: one filter for towns
                out.add(new Filter<>("kind", l.name(), icon(l), kind(l), p -> p.label() == l || l == Label.VILLAGE && p.label() == Label.CAVERN));
            }
        }
        return out;
    }

    private static Component kind(@Nullable Label l) {
        if (l == null) return AtlasSymbols.text("kind.pin");
        return Component.translatable("screen.exile_wilderness.atlas.kind." + l.name().toLowerCase(Locale.ROOT));
    }

    private static ItemLike icon(@Nullable Label l) {
        if (l == null) return Items.RED_BANNER;
        return switch (l) {
            case PEAK -> Items.STONE;
            case VILLAGE, CAVERN -> Items.BELL;
            case SITE -> Items.GRASS_BLOCK;
            default -> Items.BRICKS;
        };
    }
}
