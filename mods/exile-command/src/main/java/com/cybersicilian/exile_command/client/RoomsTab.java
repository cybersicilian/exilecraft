package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.StationOffers.message;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.net.TownView.Room;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Buildings, then the physical supplies counted at the post. Market inventory has its own Goods table. */
final class RoomsTab {
    private record Line(String key, Component name, CivicGlyph symbol, int count, Component note,
                        List<Room> locations, boolean shortfall) {}
    private final TownPage page;
    private final TableIntent<Line, String> intent = new TableIntent<>(Line::key);
    private final Map<String, Integer> visits = new HashMap<>();
    private String focus = "";
    private TownView lastView;
    private Map<ResourceLocation, Integer> lacking, stored;
    private int repairs, planned;
    private List<Line> rows = List.of();

    RoomsTab(TownPage page) { this.page = page; }

    private static Component title(String raw) {
        StringBuilder label = new StringBuilder();
        for (var part : raw.split("[_ ]+")) {
            if (part.isEmpty()) continue;
            if (!label.isEmpty()) label.append(' ');
            label.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return Component.literal(label.toString());
    }

    private static Line store(ResourceLocation id, int count, boolean shortfall) {
        var label = BuiltInRegistries.ITEM.containsKey(id)
                ? BuiltInRegistries.ITEM.get(id).getDescription() : title(id.getPath());
        return new Line((shortfall ? "need/" : "held/") + id, label, shortfall ? CivicGlyph.WORKS : CivicGlyph.GOODS,
                count, message(shortfall ? "shortfall" : "in_store"), List.of(), shortfall);
    }

    private void refresh() {
        var view = TownLayer.view();
        if (view == lastView && UnitBook.lacking() == lacking && UnitBook.palette() == stored
                && repairs == UnitBook.repairs() && planned == UnitBook.planned()) return;
        lastView = view;
        lacking = UnitBook.lacking();
        stored = UnitBook.palette();
        repairs = UnitBook.repairs();
        planned = UnitBook.planned();
        var groups = new TreeMap<String, List<Room>>();
        for (var room : view.rooms()) groups.computeIfAbsent(room.type(), k -> new ArrayList<>()).add(room);
        var lines = new ArrayList<Line>();
        groups.forEach((type, rooms) -> {
            rooms.sort(Comparator.comparing(Room::min));
            long free = rooms.stream().filter(Room::freeBed).count();
            var symbol = free > 0 ? CivicGlyph.BEDS : CivicGlyph.ROOMS;
            var note = free > 0 ? message("free", free) : message("locate_short");
            lines.add(new Line(type, title(type), symbol, rooms.size(), note, rooms, false));
        });
        if (planned + repairs > 0) lines.add(new Line("queue/", message("queue"), CivicGlyph.WORKS, planned + repairs,
                message("plans", repairs, planned), List.of(), false));
        lacking.forEach((id, count) -> lines.add(store(id, count, true)));
        stored.forEach((id, count) -> lines.add(store(id, count, false)));
        rows = List.copyOf(lines);
    }

    int rows() { refresh(); return rows.size(); }
    void clear() { focus = ""; }
    int index() {
        refresh();
        for (int i = 0; i < rows.size(); i++) if (focus.equals(rows.get(i).key())) return i;
        return -1;
    }

    private int next(Line line) { return visits.getOrDefault(line.key(), 0) % line.locations().size(); }

    private List<Component> describe(Line line) {
        var where = line.locations();
        return List.of(line.name().copy().append("   " + line.count()), line.note(), where.isEmpty()
                ? word("open", TownBar.title(TownPage.Tab.WORKS))
                : message("visit", next(line) + 1, where.size(), where.get(next(line)).min().toShortString()));
    }

    private void follow(Line line) {
        focus = line.key();
        if (line.locations().isEmpty()) {
            page.link(TownPage.Tab.WORKS);
            return;
        }
        int i = next(line);
        var room = line.locations().get(i);
        visits.put(line.key(), i + 1);
        page.lookAt(Vec3.atCenterOf(room.min()).lerp(Vec3.atCenterOf(room.max()), 0.5));
    }

    void click(int index) {
        var line = rows.get(index);
        if (intent.accept(index, line)) follow(line);
        else page.notice(word("pick_again"));
    }

    boolean key(int key, int first, int visible) {
        int at = index(), step = TableWindow.step(key, visible);
        if (step != 0 && !rows.isEmpty()) {
            var row = rows.get(Math.clamp(at < 0 ? first : at + step, 0, rows.size() - 1));
            focus = row.key();
            announce(describe(row));
            return true;
        }
        if (!TableIntent.selected(at, first, visible, rows.size())) return false;
        if (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_KP_ENTER && key != GLFW.GLFW_KEY_F) return false;
        follow(rows.get(at));
        return true;
    }

    void draw(GuiGraphics g, Font f, int x, int y, int w, int first, int count, int mx, int my) {
        refresh();
        int h = TownGrid.ROW, amount = w / 2, note = amount + w / 6;
        int hover = mx < x || mx >= x + w ? -1 : TableIntent.at(first, count, h, my - y - h);
        intent.paint(rows, first, count, hover, mx, my);
        g.fill(x, y, x + w, y + h - 1, HEAD);
        label(g, f, message("col.room_store").getString(), x + 4, y + 5, amount - 6, GOLD);
        label(g, f, message("col.count").getString(), x + amount, y + 5, note - amount - 3, INK);
        label(g, f, message("col.note").getString(), x + note, y + 5, w - note - 4, INK);
        if (rows.isEmpty()) { buildRow(g, f, x, y, w, mx, my, message("no_rooms")); return; }
        for (int i = first; i < Math.min(first + count, rows.size()); i++) {
            var line = rows.get(i);
            int ry = y + h * (i - first + 1);
            row(g, x, ry, w, h - 1, i, hover == i, focus.equals(line.key()));
            line.symbol().draw(g, x + 4, ry + 3);
            label(g, f, line.name().getString(), x + 20, ry + 5, amount - 22, line.shortfall() ? WARN : INK);
            label(g, f, Integer.toString(line.count()), x + amount, ry + 5, note - amount - 3, INK);
            label(g, f, line.note().getString(), x + note, ry + 5, w - note - 20, line.shortfall() ? WARN : PALE);
            if (line.locations().isEmpty()) g.drawCenteredString(f, "›", x + w - 10, ry + 4, GOLD);
            else target(g, x + w - 10, ry + 8, hover == i ? GOLD : DIM);
        }
        if (hover >= 0 && hover < rows.size()) g.renderComponentTooltip(f, describe(rows.get(hover)), mx, my);
    }
}
