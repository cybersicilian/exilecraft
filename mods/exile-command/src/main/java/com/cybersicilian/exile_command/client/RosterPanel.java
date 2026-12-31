package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.RosterGrid.*;
import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import com.cybersicilian.exile.rules.command.SquadUpkeep;
import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.SquadView;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The units in sight, their squad controls and links to the same town pages as the founding Charter.
 * Keep the tactical selection, sort order and scroll offsets while a civic page is open. */
final class RosterPanel {
    private static final TownPage.Tab[] PAGES = {TownPage.Tab.ZONES, TownPage.Tab.WORKERS, TownPage.Tab.JOBS};
    private final TableIntent<PathfinderMob, java.util.UUID> intent = new TableIntent<>(PathfinderMob::getUUID);
    private RosterGrid last;

    private enum Column {
        NAME("name"), ROLE("role"), SQUAD("squad"), TASK("task"), STATION("station"), HEALTH("health"), DISTANCE("distance");

        final String key;

        Column(String key) {
            this.key = key;
        }

        Component header() {
            return Component.translatable("roster.exile_command." + key);
        }
    }

    private static final Column[] COLUMNS = Column.values();

    private final TacticalScreen screen;
    private final SquadTable squads;
    boolean open;
    private Column sort = Column.DISTANCE;
    private boolean descending;
    private int scroll;

    RosterPanel(TacticalScreen screen) {
        this.screen = screen;
        this.squads = new SquadTable(screen);
    }

    private RosterGrid grid() {
        return RosterGrid.fit(screen.width, screen.height, !UnitBook.lacking().isEmpty(), UnitBook.squads().size());
    }

    void toggle() {
        if (!open) {
            screen.closeTools();
            screen.trade.close();
        } else squads.leave();
        intent.reset();
        last = null;
        open = !open;
    }

    boolean showing() {
        return open && !screen.townPage.open && !screen.trade.open && !screen.stamps.open
                && !screen.plans.open && !screen.districts.open;
    }

    // --- rows ---

    private List<PathfinderMob> rows() {
        List<PathfinderMob> rows = new ArrayList<>(screen.inSight);
        Comparator<PathfinderMob> by = switch (sort) {
            case NAME -> Comparator.comparing(e -> Draw.name(e).getString());
            case ROLE -> Comparator.comparing(e -> role(e).ordinal());
            case SQUAD -> Comparator.comparingInt(e -> UnitBook.squadOf(e.getUUID()).map(SquadView::number).orElse(Squads.LAST + 1));
            case TASK -> Comparator.comparing(e -> task(e).ordinal());
            case STATION -> Comparator.comparing(this::station);
            case HEALTH -> Comparator.comparingDouble(e -> e.getHealth() / Math.max(1F, e.getMaxHealth()));
            case DISTANCE -> Comparator.comparingDouble(e -> e.distanceToSqr(Vec3.atCenterOf(screen.post)));
        };
        rows.sort((descending ? by.reversed() : by).thenComparing(PathfinderMob::getUUID));
        return rows;
    }

    private static RoleKind role(PathfinderMob e) {
        return UnitBook.state(e.getId()).map(UnitState::role).orElse(RoleKind.CIVILIAN);
    }

    /** The block a worker works, by name ("-" for anyone without a station). */
    private String station(PathfinderMob e) {
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        return UnitBook.state(e.getId()).flatMap(UnitState::station)
                .map(p -> level == null ? p.toShortString() : level.getBlockState(p).getBlock().getName().getString())
                .orElse("-");
    }

    private static Task task(PathfinderMob e) {
        return UnitBook.state(e.getId()).map(UnitState::task).orElse(Task.IDLE);
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!showing()) return;
        last = grid();
        var rows = rows();
        int top = last.unitsY(), left = X + PAD, width = last.width();
        int bottom = last.bottom(rows.size()), max = last.unitRows();
        scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - max));
        int shown = Math.min(rows.size() - scroll, max);
        int column = last.at(false, mouseX - left);
        int hover = column < 0 ? -1 : TableIntent.at(scroll, shown, ROW, mouseY - top - HEADER);
        intent.paint(rows, scroll, shown, hover, mouseX, mouseY);
        g.fill(X, TOP, X + width + PAD * 2, bottom, BG);
        g.renderOutline(X, TOP, width + PAD * 2, bottom - TOP, SEAM);
        tabs(g, font, mouseX, mouseY);
        townLine(g, font, width, mouseX, mouseY);
        squads.render(g, font, last, mouseX, mouseY);
        g.fill(left, top, left + width, top + HEADER - 1, HEAD);
        var tip = new ArrayList<Component>();
        for (Column c : COLUMNS) {
            int i = c.ordinal(), dx = last.edge(false, i), room = last.edge(false, i + 1) - dx;
            String title = c.header().getString();
            if (i == column && mouseY >= top && mouseY < top + HEADER) tip.add(c.header());
            label(g, font, title, left + dx + 1, top + 3, room - (c == sort ? 10 : 3), c == sort ? GOLD : INK);
            if (c == sort) {
                int x = left + dx + room - 5;
                for (int d = 0; d < 3; d++) {
                    int y = top + (descending ? 8 - d : 5 + d);
                    g.fill(x - d, y, x + d + 1, y + 1, GOLD);
                }
            }
        }
        for (int i = 0; i < shown; i++) {
            PathfinderMob e = rows.get(scroll + i);
            int y = top + HEADER + i * ROW;
            row(g, left, y, width, ROW - 1, i, hover == scroll + i, screen.selected.contains(e.getId()));
            for (Column c : COLUMNS) {
                int k = c.ordinal(), dx = last.edge(false, k), cell = last.edge(false, k+1)-dx;
                String value = cell(c, e);
                boolean action = c == Column.ROLE || c == Column.SQUAD && !value.equals("-");
                boolean warning = c == Column.TASK && upkeep(e).isPresent();
                label(g, font, value, left + dx + 1, y + 3, cell - 3, warning ? WARN : action ? PALE : INK);
                if (c == Column.HEALTH) {
                    int pct = Math.round(e.getHealth() * 100 / Math.max(1, e.getMaxHealth()));
                    meter(g, left + dx, y + 12, cell - 4, Math.clamp(pct, 0, 100), tone(pct));
                }
                if (hover == scroll + i && column == k) {
                    tip.add(Draw.name(e));
                    tip.add(c.header().copy().append("   ").append(value));
                    if (c == Column.ROLE) tip.add(word("role_hint", screen.selected.contains(e.getId()) ? screen.selected.size() : 1));
                    if (c == Column.SQUAD && action) tip.add(word("squad_hint"));
                    if (rows.size() > shown) tip.add(Component.translatable("roster.exile_command.more",
                            scroll + 1, scroll + shown, rows.size()));
                }
            }
        }
        if (shown == 0) label(g, font, word("no_units").getString(), left + 2, top + HEADER + 3, width - 4, DIM);
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    private String cell(Column c, PathfinderMob e) {
        return switch (c) {
            case NAME -> Draw.name(e).getString();
            case ROLE -> Component.translatable(role(e).langKey()).getString();
            case SQUAD -> UnitBook.squadOf(e.getUUID()).map(s -> s.number() + " " + s.name()).orElse("-");
            case TASK -> upkeep(e).orElseGet(() -> UnitBook.state(e.getId()).map(s -> Component.translatable(s.task().langKey()).getString()).orElse("-"));
            case STATION -> station(e);
            case HEALTH -> Math.round(e.getHealth()) + "/" + Math.round(e.getMaxHealth());
            case DISTANCE -> Math.round(Math.sqrt(e.distanceToSqr(Vec3.atCenterOf(screen.post)))) + "m";
        };
    }

    /** A squad soldier short of today's food or wage shows UNFED or UNPAID, as an unpaid station worker shows UNPAID. */
    private static java.util.Optional<String> upkeep(PathfinderMob e) {
        return UnitBook.squadOf(e.getUUID()).flatMap(s -> s.status(e.getUUID())).filter(st -> st != SquadUpkeep.Status.OK)
                .map(st -> Component.translatable(st == SquadUpkeep.Status.UNFED ? "task.exile_command.unfed" : "task.exile_command.unpaid").getString());
    }

    private void townLine(GuiGraphics g, Font font, int width, int mx, int my) {
        int idle = 0, sheltering = 0, working = 0;
        for (PathfinderMob e : screen.inSight) {
            Task t = task(e);
            if (t.free()) idle++;                                       // at leisure counts as idle
            else if (t == Task.SHELTERING) sheltering++;
            else if (t != Task.ORDERED && t != Task.FIGHTING) working++; // under orders or in a fight is not work
        }
        int[] values = {idle, working, sheltering, UnitBook.repairs(), UnitBook.planned()};
        CivicGlyph[] icons = {CivicGlyph.CLOCK, CivicGlyph.EFFORT, CivicGlyph.CAMP, CivicGlyph.BUILD, CivicGlyph.WORKS};
        for (int i = 0; i < values.length; i++) {
            int cx = X + PAD + width*i/values.length;
            icons[i].draw(g, cx + 2, Y + PAD + 1);
            label(g, font, Integer.toString(values[i]), cx + 18, Y + PAD + 3, width / values.length - 20,
                    values[i] == 0 ? DIM : i == 3 ? WARN : INK);
        }
        int next = Y + PAD + ROW;
        if (my >= Y && my < next && mx >= X && mx < X + width + 2 * PAD)
            g.renderTooltip(font, font.split(Component.translatable("roster.exile_command.town",
                    idle, working, sheltering, UnitBook.repairs(), UnitBook.planned()), 215), mx, my);
        if (!UnitBook.lacking().isEmpty()) {
            var need = Component.translatable("roster.exile_command.lacking", lacking());
            label(g, font, need.getString(), X + PAD, next + 3, width, WARN);
            if (my >= next && my < next + ROW && mx >= X && mx < X + width + 2 * PAD)
                g.renderTooltip(font, font.split(need, 216), mx, my);
        }
    }

    private static String lacking() {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> e : UnitBook.lacking().entrySet()) {
            parts.add(e.getValue() + " " + BuiltInRegistries.ITEM.get(e.getKey()).getDescription().getString());
        }
        return String.join(", ", parts);
    }

    private void tabs(GuiGraphics g, Font font, int mx, int my) {
        for (int i = 0; i <= PAGES.length; i++) {
            int x = X + last.tab(i), w = last.tab(i + 1) - last.tab(i);
            var glyph = i == 0 ? CivicGlyph.HELM : PAGES[i - 1].glyph;
            var text = i == 0 ? Component.translatable("roster.exile_command.tab_units") : TownBar.title(PAGES[i - 1]);
            boolean over = mx >= x && mx < x + w && my >= TOP && my < Y;
            g.fill(x + 1, TOP + 1, x + w - 1, Y, i == 0 ? SELECT : over ? HEAD : BED);
            if (i == 0) g.fill(x + 1, Y - 2, x + w - 1, Y, GOLD);
            glyph.draw(g, x + 4, TOP + 3);
            label(g, font, text.getString(), x + 20, TOP + 5, w - 22, i == 0 ? GOLD : INK);
        }
    }

    boolean typing() { return showing() && squads.typing(); }

    boolean key(int key) {
        if (!showing()) return false;
        if (squads.key(key)) return true;
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) { toggle(); return true; }
        return false;
    }

    boolean typed(char c) { return showing() && squads.typed(c); }

    boolean contains(double x, double y) {
        if (!showing()) return false;
        var b = grid();
        return x >= X && x < X + b.width() + PAD * 2 && y >= TOP && y < b.bottom(screen.inSight.size());
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        if (!grid().equals(last) || button < 0 || button > 1) return true;
        if (y < Y) {
            if (button == 0) for (int i = 1; i <= PAGES.length; i++) {
                if (x >= X + last.tab(i) && x < X + last.tab(i+1)) {
                    squads.leave();
                    screen.townPage.openAt(PAGES[i - 1]);
                    break;
                }
            }
            return true;
        }
        int top = last.unitsY();
        if (y < top) {
            if (button == 0) squads.click(x, y, last);
            return true;
        }
        int colIndex = last.at(false, x - X - PAD);
        if (colIndex < 0) return true;
        Column col = COLUMNS[colIndex];
        if (y < top + HEADER) {
            descending = col == sort && !descending;
            sort = col;
            scroll = 0;
            intent.reset();
            return true;
        }
        int index = scroll + (int) ((y - top - HEADER) / ROW);
        var rows = rows();
        if (index < 0 || index >= rows.size() || index >= scroll + last.unitRows()) return true;
        var e = rows.get(index);
        if (!intent.accept(index, e)) {
            screen.toast(word("pick_again"));
            return true;
        }
        if (col == Column.ROLE) cycleRole(e, button == 1 ? -1 : 1);
        else if (col == Column.SQUAD && UnitBook.squadOf(e.getUUID()).isPresent()) {
            screen.input.selectSquad(UnitBook.squadOf(e.getUUID()).get().number(), Screen.hasShiftDown());
        } else select(e);
        return true;
    }

    private void select(PathfinderMob e) {
        if (Screen.hasShiftDown()) {
            if (!screen.selected.remove(e.getId())) screen.selected.add(e.getId());
            return;
        }
        screen.selected.clear();
        screen.selected.add(e.getId());
        TacticalView.lookAt(e.position().add(0, e.getBbHeight() / 2, 0));
    }

    /** Steps the clicked unit's role, and every selected unit's with it when the clicked one is selected. */
    private void cycleRole(PathfinderMob e, int step) {
        RoleKind[] all = RoleKind.values();
        RoleKind next = role(e);
        do next = all[Math.floorMod(next.ordinal() + step, all.length)]; while (!next.pickable()); // a worker needs a station
        List<Integer> units = screen.selected.contains(e.getId()) ? List.copyOf(screen.selected) : List.of(e.getId());
        if (Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new CommandNetwork.SetRole(units, next));
        UnitBook.roleSet(units, next);
    }

    boolean scroll(double x, double y, double amount) {
        if (!contains(x, y)) return false;
        if (last == null || amount == 0) return true;
        if (y >= last.squadY() && y < last.unitsY()) squads.scroll(last, amount);
        else {
            scroll = Math.max(0, scroll - (int) Math.signum(amount));
            intent.reset();
        }
        return true;
    }
}
