package com.cybersicilian.exile_command.client;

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

/**
 * The roster (Tab): a table of the units in sight with a town line and the town's squads ({@link SquadTable}) above
 * it. Click a row to select the unit and turn to it (shift adds rows); click a role to cycle it, for every selected
 * row when the clicked one is selected; click a squad to select the whole squad; click a header to sort by it (again
 * to reverse). The roster is the post's use out of combat. Its Districts tab ({@link DistrictTable}, #2463) lists the
 * town's districts instead.
 */
final class RosterPanel {
    private static final int X = 6, Y = 36, ROW = 11, HEADER = 12, PAD = 3;
    private static final int BG = 0xB0101418, HEAD_BG = 0xD0202830, ROW_SELECTED = 0x6055FF55, TEXT = 0xFFE8E8E8, DIM = 0xFFA0A0A0;

    /** A table column: its header key, width, how it sorts and what it shows. */
    private enum Column {
        NAME("name", 96), ROLE("role", 56), SQUAD("squad", 64), TASK("task", 92), STATION("station", 72), HEALTH("health", 40), DISTANCE("distance", 34);

        final String key;
        final int width;

        Column(String key, int width) {
            this.key = key;
            this.width = width;
        }

        Component header() {
            return Component.translatable("roster.exile_command." + key);
        }
    }

    private static final int WIDTH = totalWidth();

    private final TacticalScreen screen;
    private final SquadTable squads;
    boolean open;
    private final DistrictTable districtTab = new DistrictTable();
    /** The Districts tab is showing instead of the units. */
    private boolean districtsShown;
    private static final int TAB_H = 12, TAB_W = 64;
    private Column sort = Column.DISTANCE;
    private boolean descending;
    private int scroll;

    RosterPanel(TacticalScreen screen) {
        this.screen = screen;
        this.squads = new SquadTable(screen);
    }

    private static int totalWidth() {
        int w = 0;
        for (Column c : Column.values()) w += c.width;
        return w + PAD * 2;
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
        rows.sort(descending ? by.reversed() : by);
        return rows;
    }

    private int visibleRows() {
        return Math.max(1, (screen.height - Y - townHeight() - squads.height() - HEADER - 40) / ROW);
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
        if (!open) return;
        tabs(g, font);
        if (districtsShown) {
            int rows = districtRows();
            g.fill(X, Y, X + DistrictTable.WIDTH + PAD * 2, Y + districtTab.height(rows) + PAD * 2, BG);
            districtTab.render(g, font, X + PAD, Y + PAD, rows, mouseX, mouseY);
            return;
        }
        List<PathfinderMob> rows = rows();
        scroll = Math.max(0, Math.min(scroll, rows.size() - visibleRows()));
        int shown = Math.min(rows.size() - scroll, visibleRows());
        int top = tableTop(), bottom = top + HEADER + shown * ROW + PAD;
        g.fill(X, Y, X + WIDTH, bottom, BG);
        townLine(g, font);
        squads.render(g, font, X + PAD, Y + townHeight(), mouseX, mouseY);
        g.fill(X, top, X + WIDTH, top + HEADER, HEAD_BG);
        int cx = X + PAD;
        for (Column c : Column.values()) {
            String arrow = c == sort ? (descending ? " v" : " ^") : "";
            g.drawString(font, c.header().getString() + arrow, cx, top + 2, c == sort ? 0xFFFFD27F : TEXT);
            cx += c.width;
        }
        for (int i = 0; i < shown; i++) {
            PathfinderMob e = rows.get(scroll + i);
            int y = top + HEADER + i * ROW;
            if (screen.selected.contains(e.getId())) g.fill(X, y, X + WIDTH, y + ROW, ROW_SELECTED);
            else if (mouseY >= y && mouseY < y + ROW && mouseX >= X && mouseX < X + WIDTH) g.fill(X, y, X + WIDTH, y + ROW, 0x30FFFFFF);
            cx = X + PAD;
            for (Column c : Column.values()) {
                g.drawString(font, font.plainSubstrByWidth(cell(c, e), c.width - 4), cx, y + 2, c == Column.ROLE ? 0xFF9FD8FF : TEXT);
                cx += c.width;
            }
        }
        if (rows.size() > shown) {
            g.drawString(font, Component.translatable("roster.exile_command.more", scroll + 1, scroll + shown, rows.size()), X + PAD, bottom + 1, DIM);
        }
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

    /** "Idle 3 · Working 5 · Sheltering 1 · Repairs 12 · To build 30" and, below it, "Stores lack: 4 Oak Planks, …". */
    private void townLine(GuiGraphics g, Font font) {
        int idle = 0, sheltering = 0, working = 0;
        for (PathfinderMob e : screen.inSight) {
            Task t = task(e);
            if (t.free()) idle++;                                       // at leisure counts as idle
            else if (t == Task.SHELTERING) sheltering++;
            else if (t != Task.ORDERED && t != Task.FIGHTING) working++; // under orders or in a fight is not work
        }
        g.drawString(font, Component.translatable("roster.exile_command.town", idle, working, sheltering, UnitBook.repairs(),
                UnitBook.planned()), X + PAD, Y + PAD, TEXT);
        if (!UnitBook.lacking().isEmpty()) {
            String lack = Component.translatable("roster.exile_command.lacking", lacking()).getString();
            g.drawString(font, font.plainSubstrByWidth(lack, WIDTH - PAD * 2), X + PAD, Y + PAD + ROW, 0xFFFFB070);
        }
    }

    private static String lacking() {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> e : UnitBook.lacking().entrySet()) {
            parts.add(e.getValue() + " " + BuiltInRegistries.ITEM.get(e.getKey()).getDescription().getString());
        }
        return String.join(", ", parts);
    }

    private int townHeight() {
        return PAD + ROW + (UnitBook.lacking().isEmpty() ? 0 : ROW);
    }

    private int tableTop() {
        return Y + townHeight() + squads.height() + 1;
    }

    /** The two tabs over the panel: Units and Districts. */
    private void tabs(GuiGraphics g, Font font) {
        for (int i = 0; i < 2; i++) {
            boolean on = (i == 1) == districtsShown;
            int x = X + i * TAB_W;
            g.fill(x, Y - TAB_H, x + TAB_W - 2, Y, on ? HEAD_BG : BG);
            g.drawCenteredString(font, Component.translatable(i == 1 ? "roster.exile_command.tab_districts" : "roster.exile_command.tab_units"),
                    x + TAB_W / 2, Y - TAB_H + 2, on ? 0xFFFFD27F : DIM);
        }
    }

    private int districtRows() {
        return Math.max(1, (screen.height - Y - HEADER - 40) / ROW);
    }

    /** True while a squad's or a district's name is being typed: the keys are the name's. */
    boolean typing() {
        return squads.typing() || districtTab.typing();
    }

    boolean key(int key) {
        return districtTab.key(key) || squads.key(key);
    }

    boolean typed(char c) {
        return districtTab.typed(c) || squads.typed(c);
    }

    // --- input ---

    boolean contains(double x, double y) {
        if (!open) return false;
        if (y >= Y - TAB_H && y < Y && x >= X && x < X + TAB_W * 2) return true;
        if (districtsShown) return x >= X && x < X + DistrictTable.WIDTH + PAD * 2 && y >= Y && y < Y + districtTab.height(districtRows()) + PAD * 2;
        return x >= X && x < X + WIDTH && y >= Y && y < tableTop() + HEADER + visibleRows() * ROW + PAD;
    }

    /** Handles a click inside the panel; returns false for a click elsewhere. */
    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        if (y < Y) {
            districtsShown = x >= X + TAB_W;
            return true;
        }
        if (districtsShown) {
            districtTab.click(x, y, X + PAD, Y + PAD, districtRows(), button);
            return true;
        }
        int top = tableTop();
        if (y < top) {
            squads.click(x, y, X + PAD, Y + townHeight());
            return true;
        }
        Column col = columnAt(x);
        if (y < top + HEADER) {
            if (col != null) {
                descending = col == sort && !descending;
                sort = col;
            }
            return true;
        }
        int index = scroll + (int) ((y - top - HEADER) / ROW);
        List<PathfinderMob> rows = rows();
        if (index < 0 || index >= rows.size() || index >= scroll + visibleRows()) return true;
        PathfinderMob e = rows.get(index);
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

    private Column columnAt(double x) {
        int cx = X + PAD;
        for (Column c : Column.values()) {
            if (x >= cx && x < cx + c.width) return c;
            cx += c.width;
        }
        return null;
    }

    boolean scroll(double x, double y, double amount) {
        if (!contains(x, y)) return false;
        if (districtsShown) districtTab.scroll(amount);
        else scroll = Math.max(0, scroll - (int) Math.signum(amount));
        return true;
    }
}
