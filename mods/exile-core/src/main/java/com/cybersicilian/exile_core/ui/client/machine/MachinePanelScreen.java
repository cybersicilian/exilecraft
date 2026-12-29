package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.fit;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.works.client.WorksBeam;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Row;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A live, non-pausing view. Status and hand stay pinned while complete rows scroll between them. */
public final class MachinePanelScreen extends Screen {
    static final int ROW = 20;
    private static final int HEAD = 43, TABS = 20, GUTTER = 15, MARGIN = 10, DIVIDE = 12;
    private static final int SINGLE = 398, SPLIT_AT = 584, DOUBLE = 724;
    private static final MachinePage WORK = MachinePage.WORK;
    private static final String PANEL = "work/at_plate";
    private record Hit(int x, int y, Cell cell) {
        boolean over(double mx, double my) {
            return mx >= x && mx < x + cell.width() && my >= y && my < y + 18;
        }
    }

    /** Each page keeps its own position. The column headings on the Ports page stay in place. */
    private record Pane(MachinePage page, int x, int width, List<Row> rows, int limit) {
        int visible() { return Math.min(limit, rows.size()); }
        int fixed() { return page == MachinePage.PORTS || page == MachinePage.JOBS ? 1 : 0; }
        int last() { return rows.size() - visible(); }
        int room() { return width - (last() > 0 ? GUTTER : 0); }
    }

    private MachinePanel panel;
    private final List<Hit> hits = new ArrayList<>();
    private final EnumMap<MachinePage, Integer> positions = new EnumMap<>(MachinePage.class);
    private List<Cell> switches = List.of();
    private List<MachinePage> pages = List.of(WORK);
    private List<Pane> panes = List.of();
    private MachinePage page = WORK;
    private PortTable.Sort sort = new PortTable.Sort(PortTable.Column.TYPE, false);
    private boolean closed, stoppedOnly, hotbar, docked, beltChosen, beltOpen;
    private int beltRows, maxBelt, anchorRows;
    private MachinePage scrollPage = WORK;
    private int left, top, wide, tall, body, focus = -1, peek;
    private Component marker = Component.empty();
    private MachineSketch sketch;

    MachinePanelScreen(MachinePanel panel) {
        super(panel.name());
        this.panel = panel;
    }

    public static void install() {
        MachinePanels.onShow = MachinePanelScreen::show;
        MachinePanels.onRemoved = () -> {
            if (Minecraft.getInstance().screen instanceof MachinePanelScreen open) {
                open.closed = true;
                open.onClose();
            }
        };
        HostPlateRenderer.install();
    }

    static void show(MachinePanel p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof MachinePanelScreen open && open.panel.at().equals(p.at())) {
            open.refresh(p);
        } else if (p.opens()) {
            mc.setScreen(new MachinePanelScreen(p));
            Moves.moment(WorkBeat.PLATE.moment());
            Moves.play(WorkBeat.PLATE.moment());
            Moves.condition(PANEL, true);
        }
    }

    @Override
    protected void init() {
        sketch = MachineSketch.of(minecraft, panel);
        anchorRows = 0;
        arrange();
    }
    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        if (peek > 0) peek--;
        if (hotbar && availableRows() != maxBelt) arrange();
        if (minecraft != null && minecraft.player != null
                && !MachinePanels.inReach(minecraft.player, panel.at())) onClose();
    }

    @Override
    public void removed() {
        if (!closed) {
            PacketDistributor.sendToServer(new MachinePanels.Act(panel.at(), MachinePanels.CLOSE, "", 0));
            closed = true;
        }
        Moves.condition(PANEL, false);
    }

    void refresh(MachinePanel next) {
        panel = next;
        arrange();
    }

    private List<Row> rows(MachinePage tab, int room) {
        var sheet = new MachineRows(font, room, panel);
        return switch (tab) {
            case WORK -> sheet.work(this::locate, () -> selectPage(MachinePage.PORTS), docked);
            case PORTS -> new PortTable(font, room, panel.at(), this::locate).arrange(panel.ports(), sort, this::sort);
            case SETUP -> sheet.setup(this::locate);
            case JOBS -> sheet.orders(stoppedOnly, this::filter, this::locate);
        };
    }

    private Pane layout(MachinePage tab, int x, int room, int capacity, @javax.annotation.Nullable List<Row> prepared) {
        var rows = prepared == null ? rows(tab, room) : prepared;
        if (rows.size() > capacity) rows = rows(tab, room - GUTTER);
        var pane = new Pane(tab, x, room, rows, capacity);
        positions.put(tab, Math.clamp(positions.getOrDefault(tab, 0), 0, pane.last()));
        return pane;
    }

    private int availableRows() {
        return InventoryLock.shownRows(minecraft == null ? null : minecraft.player);
    }

    private void toggleBelt() {
        beltOpen = beltRows <= 1;
        beltChosen = true;
        focus = -1;
        arrange();
    }

    private void arrange() {
        hits.clear();
        pages = MachinePage.pages(panel);
        docked = width >= SPLIT_AT && pages.size() > 1;
        if (!pages.contains(page)) page = WORK;
        if (docked && page == WORK) scrollPage = page = pages.get(1);
        wide = Math.min(docked ? DOUBLE : SINGLE, width - 10);
        left = (width - wide) / 2;
        int x = left + MARGIN, room = wide - 2 * MARGIN;
        switches = new MachineRows(font, room, panel).switches(Math.min(176, room / 2));
        boolean hand = panel.flow().in().stream().anyMatch(b -> b.allows(MachinePanel.Buffer.PUT | MachinePanel.Buffer.ORDER));
        hotbar = (page == WORK || docked) && hand;
        int head = HEAD + (pages.size() > 1 ? TABS : 0);
        int capacity = Math.max(2, (height - head - 15) / ROW);
        int primary = docked ? (room - DIVIDE) / 2 : room;
        maxBelt = availableRows();
        int extra = Math.min(maxBelt, Math.max(0, capacity - 3));
        // Prefer showing the full belt without displacing the process. The latch overrides this until closed.
        var initial = hotbar ? rows(WORK, primary) : null;
        if (!beltChosen && initial != null) beltOpen = initial.size() + 1 + extra <= capacity;
        beltRows = hotbar ? 1 + (beltOpen ? extra : 0) : 0;
        int workLimit = Math.max(1, capacity - beltRows);
        int high;
        if (docked) {
            Pane work = layout(WORK, x, primary, workLimit, initial);
            Pane detail = layout(page, x + primary + DIVIDE, room - primary - DIVIDE, capacity, null);
            panes = List.of(work, detail);
            high = Math.max(work.visible() + beltRows, detail.visible());
        } else {
            Pane single = layout(page, x, room, page == WORK ? workLimit : capacity, initial);
            panes = List.of(single);
            high = single.visible() + beltRows;
        }
        tall = head + ROW * high + 7;
        // Measure other pages only on opening or resize. Live progress and a shorter tab must not move the selector.
        if (anchorRows == 0) {
            anchorRows = high;
            for (var tab : pages) {
                if (tab == page || docked && tab == WORK || anchorRows >= capacity) continue;
                int count = tab == MachinePage.PORTS ? panel.ports().size() + 1 : rows(tab, primary).size();
                if (tab == WORK && hand) count += 1 + extra;
                anchorRows = Math.max(anchorRows, count);
            }
            if (hand && hotbar) anchorRows = Math.max(anchorRows, panes.getFirst().rows().size() + 1 + extra);
        }
        anchorRows = Math.min(capacity, Math.max(anchorRows, high));
        top = Math.max(2, (height - head - ROW * anchorRows - 7) / 2);
        body = top + head;
    }

    private void selectPage(MachinePage tab) {
        if (page == tab || !pages.contains(tab) || docked && tab == WORK) return;
        page = tab;
        scrollPage = tab;
        focus = -1;
        arrange();
    }

    private void sort(PortTable.Sort value) {
        sort = value;
        focus = -1;
        positions.put(MachinePage.PORTS, 0);
        arrange();
    }

    private void filter() {
        stoppedOnly = !stoppedOnly;
        focus = -1;
        positions.put(MachinePage.JOBS, 0);
        arrange();
    }

    private void locate(MachinePanel.Port port) {
        locate(port.at(), PortTable.name(port));
    }

    private void locate(BlockPos pos, Component name) {
        WorksBeam.showPart(pos);
        marker = name.copy().append(" · " + pos.toShortString());
        peek = 32;
        hits.clear();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        if (peek == 0) g.fill(0, 0, width, height, DuskArt.argb(Dusk.EDGE, 96));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        hits.clear();
        if (peek > 0) {
            int size = Math.min(wide, font.width(marker) + 30);
            DuskArt.panel(g, (width - size) / 2, height - 34, size, 24, 243);
            g.drawCenteredString(font, fit(font, marker, size - 22), width / 2, height - 26, DuskArt.opaque(Dusk.HEADING));
            return;
        }
        DuskArt.panel(g, left, top, wide, tall, 249);
        header(g, mx, my);
        if (pages.size() > 1) tabs(g, mx, my);
        if (docked) {
            int division = panes.get(1).x() - DIVIDE / 2;
            g.fill(division, body - TABS, division + 1, top + tall - 7, DuskArt.opaque(Dusk.LINE));
        }
        for (var pane : panes) drawPane(g, mx, my, pane);
        if (hotbar && minecraft != null && minecraft.player != null) hotbar(g, mx, my, minecraft.player.getInventory());
        if (focus >= hits.size()) focus = -1;
        Hit over = focus < 0 ? under(mx, my) : hits.get(focus);
        if (sketch != null) {
            BlockPos pin = over != null && over.cell().target() != null ? over.cell().target() : panel.state().at();
            sketch.draw(g, left + MARGIN, top + 7, pin);
        }
        if (over != null) {
            var cell = over.cell();
            if (cell.click() != null || cell.shift() != null || focus >= 0)
                DuskArt.box(g, over.x() - 1, over.y() - 1, cell.width() + 2, 20, DuskArt.opaque(Dusk.GILT_HI));
            int tx = focus < 0 ? mx : over.x() + cell.width() / 2, ty = focus < 0 ? my : over.y() + 9;
            if (!cell.item().isEmpty() && minecraft != null) {
                // Pass through NeoForge's item-aware route, including Tinkers' component and modifier details.
                var stack = cell.item();
                var text = new ArrayList<>(getTooltipFromItem(minecraft, stack));
                int next = Math.min(1, text.size());
                if (!cell.name().getString().equals(stack.getHoverName().getString())) text.add(next++, cell.name());
                if (cell.hint() != null) text.add(next, cell.hint().copy().withColor(Dusk.GILT_HI));
                g.renderTooltip(font, text, stack.getTooltipImage(), stack, tx, ty);
                return;
            }
            List<FormattedCharSequence> lines = new ArrayList<>();
            int wrap = Math.min(236, width - 32);
            lines.addAll(font.split(cell.name(), wrap));
            if (cell.hint() != null) lines.addAll(font.split(cell.hint().copy().withColor(Dusk.GILT_HI), wrap));
            g.renderTooltip(font, lines, tx, ty);
        }
    }

    private void tabs(GuiGraphics g, int mx, int my) {
        int y = top + HEAD;
        if (docked) {
            Pane work = panes.getFirst();
            MachineKit.tab(g, font, work.x(), y, work.width(), WORK, panel, true, false);
        }
        Pane p = panes.getLast();
        int first = docked ? 1 : 0, n = pages.size() - first;
        for (int i = 0; i < n; i++) {
            MachinePage tab = pages.get(first + i);
            int x = p.x() + i * p.width() / n;
            int w = p.x() + (i + 1) * p.width() / n - x - (i == n - 1 ? 0 : 2);
            var name = tab.label().copy();
            if (tab == page) name.append(" · ").append(tr("tab.selected"));
            draw(g, mx, my, x, y, new Cell(w, name, tab.description(panel), () -> selectPage(tab), null, null,
                    (ink, tx, ty, lit) -> MachineKit.tab(ink, font, tx, ty, w, tab, panel, tab == page, lit)));
        }
    }

    private void header(GuiGraphics g, int mx, int my) {
        int x = left + MARGIN + (sketch == null ? 0 : MachineSketch.SPACE);
        int y = top + 5, right = left + wide - MARGIN;
        var state = panel.state();
        int stop = right - 18;
        for (var cell : switches) stop -= cell.width() + MachineRows.GAP;
        int available = stop - x;
        int indent = sketch == null ? 20 : 2;
        var name = fit(font, panel.name(), available - indent - 2);
        var title = new Cell(available, panel.name(), tr("state." + state.kind().id()), null, null, null, (ink, tx, ty, lit) -> {
            if (sketch == null) MachineKit.stateMark(ink, tx + 8, ty + 9, state.kind());
            ink.drawString(font, name, tx + indent, ty + 5, DuskArt.opaque(Dusk.GILT_HI), false);
        });
        draw(g, mx, my, x, y, title);
        for (var cell : switches) {
            draw(g, mx, my, stop, y, cell);
            stop += cell.width() + MachineRows.GAP;
        }
        var close = new Cell(18, tr("action.close"), this::onClose, (ink, tx, ty, lit) ->
                ink.drawCenteredString(font, "×", tx + 9, ty + 5, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.MUTED)));
        draw(g, mx, my, right - 18, y, close);
        var text = tr("state." + state.kind().id()).copy();
        if (!state.why().getString().isBlank()) text.append(" · ").append(state.why());
        Runnable show = state.at() == null ? null : () -> {
            PacketDistributor.sendToServer(new MachinePanels.Act(panel.at(), MachinePanels.WHY, "", 0));
            WorksBeam.showPart(state.at());
            marker = state.why();
            peek = 32;
            hits.clear();
        };
        int room = right - x;
        var why = new Cell(room, text, show == null ? null : tr("action.show"), show, null, null, (ink, tx, ty, lit) -> {
            ink.fill(tx, ty, tx + room, ty + 17, DuskArt.opaque(lit && show != null ? Dusk.BUTTON : Dusk.BUTTON_DARK));
            if (sketch == null) ink.fill(tx, ty, tx + 2, ty + 17, DuskArt.opaque(MachineKit.colour(state.kind())));
            else MachineKit.stateMark(ink, tx + 8, ty + 8, state.kind());
            int start = sketch == null ? 6 : 20;
            if (!state.wanted().isEmpty()) {
                ink.renderItem(state.wanted(), tx + start - 1, ty + 1);
                start += 18;
            }
            MachineKit.twoLines(ink, font, text, tx + start, ty, room - start - (show == null ? 3 : 18), DuskArt.opaque(Dusk.TEXT));
            if (show != null) MachineKit.whyMark(ink, font, tx + room - 14, ty + 3, lit);
        });
        draw(g, mx, my, x, y + 19, why);
    }

    private void drawPane(GuiGraphics g, int mx, int my, Pane pane) {
        int offset = positions.get(pane.page());
        for (int i = 0; i < pane.visible(); i++) {
            var row = pane.rows().get(i < pane.fixed() ? i : offset + i);
            int y = body + i * ROW;
            int x = pane.x();
            if (row.label() != null) {
                rule(g, x, y, pane.room(), row.label());
                x += MachineRows.LABEL;
            } else if (i > 0 && pane.page() != WORK) rule(g, x, y, pane.room(), null);
            for (var cell : row.cells()) {
                draw(g, mx, my, x, y + 1, cell);
                x += cell.width() + row.gap();
            }
        }
        if (pane.last() > 0) scrollBar(g, mx, my, pane, offset);
    }

    private void rule(GuiGraphics g, int x, int y, int room, Component label) {
        if (label == null) g.fill(x, y, x + room, y + 1, DuskArt.opaque(Dusk.SLOT_EDGE));
        if (label != null) g.drawString(font, fit(font, label, MachineRows.LABEL - 4), x, y + 6, DuskArt.opaque(Dusk.HEADING), false);
    }

    void hotbar(GuiGraphics g, int mx, int my, Inventory inventory) {
        Pane work = panes.getFirst();
        int foot = top + tall - 7 - ROW;
        int left = work.x() + (work.width() - 9 * DuskSlots.PITCH) / 2;
        int side = left - work.x() - 5;
        MachineInstruments.rule(g, work.x(), foot - (beltRows - 1) * ROW, work.width());
        if (maxBelt > 0)
            draw(g, mx, my, work.x(), foot + 1, MachineBelt.latch(font, side, beltRows > 1, this::toggleBelt));
        for (int row = beltRows - 1; row >= 0; row--) {
            int start = row == 0 ? 0 : 36 - row * 9;
            for (int col = 0; col < 9; col++) {
                int y = foot - row * ROW + 1;
                draw(g, mx, my, left + col * DuskSlots.PITCH, y, MachineBelt.tile(font, inventory, start + col, minecraft));
            }
        }
        var hand = inventory.getSelected();
        var name = hand.isEmpty() ? tr("empty") : hand.getHoverName();
        var label = fit(font, name, side);
        var selected = new Cell(side, name, tr("bag.use"), null, null, null, (ink, x, y, lit) -> {
            ink.drawString(font, fit(font, tr("bag.hand"), side), x, y, DuskArt.opaque(Dusk.HEADING), false);
            ink.drawString(font, label, x, y + 10, DuskArt.opaque(Dusk.TEXT), false);
        });
        draw(g, mx, my, left + 9 * DuskSlots.PITCH + 5, foot + 1, selected);
    }

    private void scrollBar(GuiGraphics g, int mx, int my, Pane pane, int offset) {
        int y = body, x = pane.x() + pane.width() - 13, track = pane.visible() * ROW - 40;
        if (track > 0) {
            int thumb = Math.max(4, track * pane.visible() / pane.rows().size());
            int start = y + 20 + (track - thumb) * offset / pane.last();
            g.fill(x + 5, y + 20, x + 8, y + 20 + track, DuskArt.opaque(Dusk.SLOT_EDGE));
            g.fill(x + 5, start, x + 8, start + thumb, DuskArt.opaque(Dusk.GILT));
        }
        if (offset > 0) draw(g, mx, my, x, y + 1, arrow(pane, -1));
        if (offset < pane.last()) draw(g, mx, my, x, y + pane.visible() * ROW - 19, arrow(pane, 1));
    }

    private Cell arrow(Pane pane, int direction) {
        return new Cell(13, tr(direction > 0 ? "action.down" : "action.up"), () -> scroll(pane, direction),
                (g, x, y, lit) -> MachineKit.caret(g, x + 6, y + 9, direction > 0, DuskArt.opaque(lit ? Dusk.GILT_HI : Dusk.GILT)));
    }

    private void draw(GuiGraphics g, int mx, int my, int x, int y, Cell cell) {
        Hit hit = new Hit(x, y, cell);
        cell.paint().draw(g, x, y, focus < 0 ? hit.over(mx, my) : focus == hits.size());
        hits.add(hit);
    }

    private Hit under(double mx, double my) {
        for (Hit hit : hits) if (hit.over(mx, my)) return hit;
        return null;
    }

    private boolean activate(Hit hit, boolean secondary) {
        if (hit == null) return false;
        Runnable action = hit.cell().action(secondary, hasShiftDown());
        if (action == null) return false;
        action.run();
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        return true;
    }

    @Override public void mouseMoved(double x, double y) { focus = -1; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (peek > 0) { peek = 0; return true; }
        focus = -1;
        return (button == 0 || button == 1) && activate(under(mx, my), button == 1) || super.mouseClicked(mx, my, button);
    }

    private boolean scroll(Pane pane, int delta) {
        int from = positions.get(pane.page());
        int to = Math.clamp(from + delta, 0, pane.last());
        if (to == from) return false;
        scrollPage = pane.page();
        positions.put(pane.page(), to);
        focus = -1;
        hits.clear();
        return true;
    }

    private Pane paneAt(double x) {
        if (docked && x < panes.getLast().x() - DIVIDE / 2) return panes.getFirst();
        return panes.getLast();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (peek > 0) return true;
        return dy != 0 && scroll(paneAt(x), dy < 0 ? 1 : -1) || super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (peek > 0 && key != GLFW.GLFW_KEY_ESCAPE) { peek = 0; return true; }
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (hotbar && minecraft != null)
            for (int i = 0; i < 9; i++) if (minecraft.options.keyHotbarSlots[i].matches(key, scan)) {
                MachineBelt.select(minecraft, i);
                return true;
            }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            int first = docked ? 1 : 0, direction = key == GLFW.GLFW_KEY_LEFT ? -1 : 1;
            int index = Math.floorMod(pages.indexOf(page) - first + direction, pages.size() - first);
            selectPage(pages.get(first + index));
            return true;
        }
        Pane pane = focus >= 0 && focus < hits.size() ? paneAt(hits.get(focus).x())
                : docked && scrollPage == WORK ? panes.getFirst() : panes.getLast();
        int step = Math.max(1, pane.visible() - pane.fixed());
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_UP) return scroll(pane, key == GLFW.GLFW_KEY_UP ? -1 : -step);
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_DOWN) return scroll(pane, key == GLFW.GLFW_KEY_DOWN ? 1 : step);
        if (key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) return scroll(pane, key == GLFW.GLFW_KEY_HOME ? -pane.last() : pane.last());
        if (key == GLFW.GLFW_KEY_TAB && !hits.isEmpty()) {
            boolean reverse = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
            focus = Math.floorMod(focus < 0 ? reverse ? -1 : 0 : focus + (reverse ? -1 : 1), hits.size());
            return true;
        }
        if (focus >= 0 && focus < hits.size() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER
                || key == GLFW.GLFW_KEY_SPACE)) return activate(hits.get(focus), key == GLFW.GLFW_KEY_SPACE);
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, panel.name().copy().append(" · ").append(page.label()));
        if (peek > 0) out.add(NarratedElementType.HINT, marker);
        else if (focus >= 0 && focus < hits.size()) {
            var cell = hits.get(focus).cell();
            out.add(NarratedElementType.HINT, cell.name());
            if (cell.hint() != null) out.add(NarratedElementType.USAGE, cell.hint());
        } else {
            out.add(NarratedElementType.HINT, panel.state().why());
            out.add(NarratedElementType.USAGE, tr("action.keys"));
        }
    }
}
