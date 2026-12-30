package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.role.RoleKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Command Post's town page (docs/plans/command-post-rts.md phase 6, #753; O, or the strategy bar's book):
 * <ul>
 *   <li>Header strip: treasury, people &amp; free beds, mood, safety, tier and next-tier requirements (hover).</li>
 *   <li>Goods tab: production chain readout (made/day, used/day, stock, makers, open trade).</li>
 *   <li>Rooms &amp; Stores tab: typed rooms with counts/free beds (click pans to room) and town stockpiles / missing
 *       build blocks.</li>
 *   <li>Stations tab: every station round the post, who works it, its state (worked / short / idle), and a one-click
 *       assign-a-worker button ({@code +}) on each idle station (#2555).</li>
 * </ul>
 */
final class TownPage {
    private static final int PAD = TownGrid.PAD, HEAD_H = TownGrid.HEAD, TAB_H = TownGrid.TABS,
            ROW = TownGrid.ROW, MAX_ROWS = 16, Y = TownGrid.TOP;
    private static final int BG = TownInk.BG, HEAD = TownInk.HEAD,
            LINE = TownInk.RULE, HOVER = TownInk.SELECT, BTN = 0xFF2E4A2E, BTN_HI = 0xFF3E6A3E, BTN_OFF = 0xFF2B2B2B;
    private static final int TEXT = TownInk.INK, DIM = TownInk.DIM, GOLD = TownInk.GOLD, GOOD = TownInk.GREEN,
            WARN = 0xFFFFB030, BAD = 0xFFFF6050;

    enum Tab {
        CAMP("camp"), WORKS("works"), ZONES("zones"), WORKERS("workers"),
        JOBS("jobs"), GOODS("goods"), ROOMS("rooms"), STATIONS("stations");

        final String id;

        Tab(String id) { this.id = id; }
    }

    private final TacticalScreen screen;
    boolean open;
    private Tab tab = Tab.GOODS;
    private int scroll;
    private int goodsScroll;
    private String selected = "";
    private boolean keyboard;
    private boolean findingJob;
    private boolean fromGoods, fromWorks;
    private int worksScroll;
    private int rosterAge;
    private final TableSearch<TownView.Good> find = new TableSearch<>(TownView.Good::id, this::filter);
    private List<TownView.Good> lastGoods;
    private final JobsTab jobs;
    private final SkillsTab workers;
    private final ZonesTab zones;
    private final WorksTab works = new WorksTab();
    final CampTab camp;

    TownPage(TacticalScreen screen) {
        this.screen = screen;
        this.jobs = new JobsTab(screen);
        this.workers = new SkillsTab(screen);
        this.zones = new ZonesTab(screen);
        this.camp = new CampTab(screen);
    }

    TableSearch<?> search() { return open && tab == Tab.GOODS ? find : null; }

    private List<TownView.Good> goods() { return find.rows(TownLayer.view().goods()); }

    private void filter() {
        scroll = 0;
        selected = goods().isEmpty() ? "" : goods().getFirst().id();
        keyboard = true;
    }

    boolean zoning() { return open && tab == Tab.ZONES; }
    int zoneFocus(int mx, int my) {
        if (!zoning()) return -1;
        if (zones.survey.compact()) return zones.highlight(-1, mx, my, !contains(mx, my));
        int left = x0() + PAD, top = Y + PAD + HEAD_H + TAB_H + ROW + 2;
        int at = mx >= left && mx < left + grid().width() ? window().hit(scroll, my, top, ROW) : -1;
        return zones.highlight(at, mx, my, !contains(mx, my) && !screen.districts.open);
    }
    boolean typed(char c) { return zoning() && zones.typed(c); }

    private void workforce() {
        if (JobsTab.town().isPresent()) workers.roster(JobsTab.town().get());
        else JobsTab.ask();
    }

    void notice(Component message) { screen.toast(message); }

    void camp() {
        screen.closeTools();
        screen.trade.close();
        open = true;
        select(Tab.CAMP);
    }

    boolean watchingCamp() { return open && tab == Tab.CAMP; }

    void toggle() {
        camp.cancel();
        open = !open;
        if (watchingCamp()) camp.ask();
        if (open) {
            screen.closeTools();
            screen.trade.close();
        }
        if (open && tab == Tab.JOBS) jobs.refresh();
        if (open && tab == Tab.WORKERS) workforce();
        if (!open) zones.leave();
        if (open && tab == Tab.WORKS) WorksTab.ask();
    }

    /** Opens the page on the works and their bills (an outline's building just went on the ground). */
    void showWorks() {
        screen.closeTools();
        fromWorks = false;
        screen.trade.close();
        open = true;
        fromGoods = false;
        tab = Tab.WORKS;
        scroll = 0;
    }

    boolean watchingWorks() { return open && tab == Tab.WORKS; }

    void tick() {
        if (watchingCamp()) camp.tick();
        else camp.cancel();
        if (watchingWorks()) works.tick();
        else WorksTab.cancelErase();
        if (open && tab == Tab.JOBS && ++rosterAge % 160 == 0) jobs.refresh();
        if (open && tab == Tab.WORKERS) {
            if (!workers.open()) JobsTab.town().ifPresent(workers::roster);
            if (++rosterAge % 60 == 0) {
                if (workers.open()) workers.refresh();
                else JobsTab.ask();
            }
        }
    }

    void toggleWorks() {
        if (watchingWorks()) open = false;
        else {
            showWorks();
            WorksTab.ask();
        }
    }

    void build() { screen.tool(GLFW.GLFW_KEY_N); }

    void topOfJobs() { scroll = 0; findingJob = false; }
    void resumeJob() { findingJob = true; }

    void zones() { select(Tab.ZONES); }

    void staff(String trade) {
        select(Tab.JOBS);
        jobs.focus(trade);
        findingJob = true;
    }

    void builders() {
        worksScroll = scroll;
        fromWorks = true;
        tab = Tab.JOBS;
        scroll = 0;
        jobs.focus("builder");
        findingJob = true;
    }

    void lookAt(Vec3 point) {
        open = false;
        TacticalView.lookAt(point);
        screen.mark(point, GOLD);
    }

    private void select(Tab next) {
        camp.cancel();
        if (next == Tab.CAMP) camp.ask();
        if (tab == Tab.GOODS) goodsScroll = scroll;
        if (next != Tab.WORKERS) workers.close();
        if (next != Tab.ZONES) zones.leave();
        tab = next;
        scroll = tab == Tab.GOODS ? goodsScroll : 0;
        fromWorks = fromGoods = false;
        keyboard = findingJob = false;
        jobs.leave();
        if (tab == Tab.JOBS) JobsTab.ask();
        if (tab == Tab.WORKERS) workforce();
        if (tab == Tab.WORKS) WorksTab.ask();
    }

    void afterPlan(boolean available) {
        if (tab == Tab.CAMP) {
            int previous = scroll;
            camp();
            scroll = previous;
        } else if (tab == Tab.ZONES) {
            screen.closeTools();
            open = true;
        } else if (tab == Tab.JOBS) {
            screen.closeTools();
            open = findingJob = true;
            JobsTab.ask();
        } else if (available) restoreGoods();
        else showRooms();
    }

    boolean key(int key) {
        if (zoning() && zones.editing()) return zones.key(key, scroll, bodyRows());
        if (key == GLFW.GLFW_KEY_O) {
            toggle();
            return true;
        }
        if (!open) return false;
        if (key == GLFW.GLFW_KEY_Z && !zoning()) { select(Tab.ZONES); return true; }
        if (key == GLFW.GLFW_KEY_V && tab != Tab.JOBS) {
            if (tab != Tab.WORKERS) select(Tab.WORKERS);
            else if (workers.open()) workers.flip();
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            int step = net.minecraft.client.gui.screens.Screen.hasShiftDown() ? -1 : 1;
            select(Tab.values()[Math.floorMod(tab.ordinal() + step, Tab.values().length)]);
            return true;
        }
        if (tab == Tab.ZONES && zones.key(key, scroll, bodyRows())) {
            scroll = window().reveal(scroll, zones.index());
            return true;
        }
        if (tab == Tab.WORKERS && workers.open()) {
            if (key == GLFW.GLFW_KEY_ESCAPE && !workers.matrix()) { workers.flip(); return true; }
            if (workers.key(key, scroll, bodyRows())) {
                scroll = window().reveal(scroll, workers.index());
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (tab == Tab.JOBS && jobs.back()) return true;
            if (tab == Tab.CAMP && camp.cancel()) return true;
            if (tab == Tab.WORKS && WorksTab.cancelErase()) return true;
            if (fromWorks) {
                showWorks();
                scroll = worksScroll;
                WorksTab.ask();
            } else if (fromGoods) restoreGoods();
            else open = false;
            return true;
        }
        if (!(tab == Tab.JOBS && jobs.comparing()) && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
            int step = key == GLFW.GLFW_KEY_LEFT ? -1 : 1;
            select(Tab.values()[Math.floorMod(tab.ordinal() + step, Tab.values().length)]);
            return true;
        }
        if (tab == Tab.CAMP && camp.key(key, scroll, bodyRows())) {
            if (watchingCamp()) scroll = window().reveal(scroll, camp.focus());
            return true;
        }
        if (tab == Tab.JOBS && jobs.key(key, scroll, bodyRows())) {
            if (open && jobs.focusIndex() >= 0) scroll = window().reveal(scroll, jobs.focusIndex());
            return true;
        }
        if (tab == Tab.WORKS) return works.key(this, key, scroll, bodyRows());
        if (tab != Tab.GOODS) return false;
        var goods = goods();
        if (goods.isEmpty()) return false;
        int at = selectedIndex(goods);
        int dir = switch (key) {
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_PAGE_DOWN -> window().rows();
            case GLFW.GLFW_KEY_PAGE_UP -> -window().rows();
            default -> 0;
        };
        if (dir != 0) {
            at = at < 0 ? window().clamp(scroll) : Mth.clamp(at + dir, 0, goods.size() - 1);
            keyboard = true;
            selected = goods.get(at).id();
            scroll = window().reveal(scroll, at);
            return true;
        }
        if (at >= 0 && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            act(goods.get(at), true);
            return true;
        }
        return false;
    }

    private TownGrid grid() { return TownGrid.fit(screen.width); }
    private int x0() { return grid().left(screen.width); }

    private int extra() {
        if (tab == Tab.ZONES) return ZonesTab.PALETTE;
        if (tab == Tab.WORKERS && workers.matrix()) return TownGrid.DETAILS;
        return 0;
    }

    private TableWindow window() {
        int fixed = Y + PAD * 2 + HEAD_H + TAB_H + ROW + 4 + extra();
        return TableWindow.aboveTools(totalRows(), screen.height, fixed, ROW, MAX_ROWS);
    }

    private int bodyRows() { return window().rows(); }

    private int selectedIndex(List<TownView.Good> goods) {
        for (int i = 0; i < goods.size(); i++) if (goods.get(i).id().equals(selected)) return i;
        return -1;
    }

    void showRooms() {
        screen.closeTools();
        open = true;
        tab = Tab.ROOMS;
        scroll = 0;
    }

    void restoreGoods() {
        open = true;
        tab = Tab.GOODS;
        scroll = window().reveal(goodsScroll, selectedIndex(goods()));
        fromGoods = false;
    }

    private void act(TownView.Good row, boolean advice) {
        selected = row.id();
        goodsScroll = scroll;
        fromGoods = true;
        if (advice) {
            switch (row.cause()) {
                case STAFF, CLOSED, BUSY -> {
                    tab = Tab.JOBS;
                    scroll = 0;
                    jobs.focus(row.subject());
                    findingJob = true;
                    return;
                }
                case ROOM -> {
                    screen.stamps.forRoom(row.subject());
                    return;
                }
                case PHYSICAL -> {
                    tab = Tab.STATIONS;
                    scroll = 0;
                    screen.toast(SupplyTable.action(row));
                    return;
                }
                default -> { }
            }
        }
        if (screen.planning) {
            screen.toast(CampTab.text("post"));
            return;
        }
        open = false;
        screen.trade.show(advice && row.cause() == com.cybersicilian.exile.rules.work.SupplyCause.INPUT
                ? row.subject() : row.id());
    }

    private int totalRows() {
        TownView v = TownLayer.view();
        return switch (tab) {
            case GOODS -> goods().size();
            case ROOMS -> roomSummary(v.rooms()).size() + storeSummary().size();
            case STATIONS -> v.stations().size();
            case JOBS -> jobs.rows();
            case WORKERS -> workers.rows();
            case ZONES -> zones.rows();
            case WORKS -> works.rows();
            case CAMP -> camp.rows();
        };
    }

    private int height() {
        return PAD * 2 + HEAD_H + TAB_H + ROW * (bodyRows() + 1) + 4 + extra();
    }

    void reserve(MapCaptions captions) {
        if (zoning() && zones.survey.compact()) zones.survey.reserve(captions);
        else if (open) captions.reserve(x0(), Y, grid().outer(), height());
    }

    boolean contains(double x, double y) {
        if (zoning() && zones.survey.compact()) return zones.survey.contains(x, y);
        return open && x >= x0() && x < x0() + grid().outer() && y >= Y && y < Y + height();
    }

    boolean scroll(double x, double y, double delta) {
        if (!contains(x, y)) return false;
        if (zoning() && zones.survey.compact()) return true;
        if (delta != 0) scroll = window().clamp(scroll + (delta < 0 ? 1 : -1));
        if (tab == Tab.GOODS) { selected = ""; keyboard = false; }
        if (tab == Tab.JOBS) { jobs.clearFocus(); findingJob = false; }
        if (tab == Tab.CAMP) camp.clearFocus();
        if (tab == Tab.ZONES) zones.scroll();
        if (tab == Tab.WORKERS) workers.unfocus();
        return true;
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        if (zoning() && zones.survey.compact()) {
            if (button == 0) zones.overview();
            return true;
        }
        if (button != 0 && tab != Tab.JOBS && tab != Tab.GOODS && tab != Tab.WORKERS && tab != Tab.ZONES) {
            if (tab == Tab.CAMP) camp.cancel();
            if (tab == Tab.WORKS) WorksTab.cancelErase();
            return true;
        }
        int x0 = x0(), tabY = Y + PAD + HEAD_H;
        if (y >= tabY && y < tabY + TAB_H) {
            int idx = grid().tabAt((int) x - x0 - PAD, Tab.values().length);
            if (button == 0 && idx >= 0 && idx < Tab.values().length) {
                select(Tab.values()[idx]);
            }
            return true;
        }
        int rowsTop = tabY + TAB_H + ROW + 2;
        int dx = (int) x - x0 - PAD;
        jobs.size(grid().width());
        works.size(grid().width());
        if (dx < 0 || dx >= grid().width()) return true;
        if (tab == Tab.ZONES && y >= rowsTop + bodyRows() * ROW + 2) {
            if (button == 0) zones.palette(dx, grid());
            return true;
        }
        if (y < rowsTop) {
            if (zoning() && button == 0 && y >= rowsTop - ROW && dx >= grid().locate()
                    && (zones.rows() > 0 || zones.survey.active())) {
                zones.overview();
                return true;
            }
            if (tab == Tab.GOODS && y >= rowsTop - ROW && x < x0 + PAD + SupplyTable.FIND) {
                if (button == 0) find.start();
                else if (button == 1) find.clear();
            }
            if (tab == Tab.WORKERS && button == 0 && y >= rowsTop - ROW && workers.open()) {
                workers.size(grid());
                if (!workers.matrix() && dx < SkillTable.LEFT) workers.flip();
                else workers.header(dx);
            }
            if (tab == Tab.JOBS && button == 0 && y >= rowsTop - ROW) jobs.header((int) x - x0 - PAD);
            if (tab == Tab.WORKS && y >= rowsTop - ROW) works.header(this, (int) x - x0 - PAD);
            return true;
        }
        int idx = window().hit(scroll, y, rowsTop, ROW);
        if (idx < 0) return true;
        if (tab == Tab.ZONES) { zones.click(idx, dx, button, grid()); return true; }
        if (tab == Tab.WORKERS) {
            workers.size(grid());
            if (workers.open()) workers.click(idx, dx, button);
            return true;
        }
        if (tab == Tab.GOODS) {
            keyboard = false;
            if (button == 0) act(goods().get(idx), x >= x0 + PAD + SupplyTable.NEXT);
            return true;
        }
        if (tab == Tab.CAMP) {
            camp.click(idx);
            return true;
        }
        if (tab == Tab.WORKS) {
            works.click(this, idx, (int) (x - x0 - PAD));
            return true;
        }
        if (tab == Tab.JOBS) {
            jobs.click(idx, (int) (x - (x0 + PAD)), button);
            return true;
        }
        TownView v = TownLayer.view();
        if (tab == Tab.ROOMS) {
            List<RoomGroup> groups = roomSummary(v.rooms());
            if (idx >= 0 && idx < groups.size()) {
                TacticalView.lookAt(Vec3.atCenterOf(groups.get(idx).sample()));
            }
            return true;
        }
        if (tab == Tab.STATIONS) {
            List<TownView.Station> stations = v.stations();
            if (idx >= 0 && idx < stations.size()) {
                TownView.Station st = stations.get(idx);
                int btnX = x0 + grid().outer() - PAD - 22;
                if (!screen.planning && st.state() == TownView.State.IDLE && x >= btnX && x < btnX + 20) {
                    assignIdleWorker(st.at());
                } else {
                    TacticalView.lookAt(Vec3.atCenterOf(st.at()));
                }
            }
            return true;
        }
        return true;
    }

    /** One-click assign-a-worker control (#2555): sends WORK order for the best available unit in sight. */
    private void assignIdleWorker(BlockPos station) {
        PathfinderMob worker = pickWorker();
        if (worker == null) {
            screen.toast(Component.translatable("town_page.exile_command.no_worker"));
            return;
        }
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new CommandNetwork.Command(
                    List.of(worker.getId()), OrderKind.WORK, station, -1, false, Stance.DEFENSIVE, Direction.NORTH));
            screen.toast(Component.translatable("town_page.exile_command.assigned", Draw.name(worker)));
        }
    }

    /** Picks a selected unit if available, else an unassigned worker/idle unit in sight, else any idle civilian. */
    private @Nullable PathfinderMob pickWorker() {
        if (screen.inSight.isEmpty()) return null;
        for (PathfinderMob m : screen.inSight) {
            if (screen.selected.contains(m.getId()) && isUnassigned(m)) return m;
        }
        for (PathfinderMob m : screen.inSight) {
            Optional<UnitState> s = UnitBook.state(m.getId());
            if (isUnassigned(m) && s.map(u -> u.role() == RoleKind.WORKER || u.role() == RoleKind.CIVILIAN).orElse(false)) {
                return m;
            }
        }
        for (PathfinderMob m : screen.inSight) {
            if (isUnassigned(m)) return m;
        }
        return null;
    }

    private static boolean isUnassigned(PathfinderMob m) {
        return UnitBook.state(m.getId()).map(u -> u.station().isEmpty()).orElse(true);
    }

    // --- rendering ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!open) return;
        if (zoning() && zones.survey.compact()) {
            zones.survey.returnButton(g, font, mouseX, mouseY);
            return;
        }
        TownView v = TownLayer.view();
        TownView.Figures f = v.figures();
        if (tab == Tab.JOBS && jobs.refreshed()) findingJob = true;
        if (tab == Tab.JOBS && findingJob && jobs.focusIndex() >= 0) {
            scroll = window().reveal(scroll, jobs.focusIndex());
            findingJob = false;
        }
        if (tab == Tab.WORKS) scroll = works.reveal(scroll, window());
        if (tab == Tab.WORKERS && workers.refreshed()) scroll = window().reveal(scroll, workers.index());
        if (tab == Tab.GOODS && lastGoods != goods()) {
            lastGoods = goods();
            scroll = window().reveal(scroll, selectedIndex(lastGoods));
        }
        scroll = window().clamp(scroll);
        int x = x0(), y = Y, h = height();
        g.fill(x - 2, y + 2, x + grid().outer() + 1, y + h + 2, 0x80000000);
        g.fill(x, y, x + grid().outer(), y + h, BG);
        g.renderOutline(x, y, grid().outer(), h, TownInk.EDGE);
        g.renderOutline(x + 1, y + 1, grid().outer() - 2, h - 2, TownInk.SEAM);

        int cx = x + PAD, cy = y + PAD;
        TownBar.header(g, font, grid(), f, cx, cy, mouseX, mouseY);
        int tabY = cy + HEAD_H;
        TownBar.tabs(g, font, grid(), tab, cx, tabY, mouseX, mouseY);
        int bodyY = tabY + TAB_H + 2;
        switch (tab) {
            case GOODS -> SupplyTable.render(g, font, find, goods(), cx, bodyY, grid().width(), ROW, scroll,
                    bodyRows(), selected, keyboard, mouseX, mouseY);
            case ROOMS -> renderRoomsAndStores(g, font, v.rooms(), cx, bodyY, mouseX, mouseY);
            case STATIONS -> renderStations(g, font, v.stations(), cx, bodyY, mouseX, mouseY);
            case WORKERS -> workers.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case ZONES -> zones.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case JOBS -> jobs.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case CAMP -> camp.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case WORKS -> works.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
        }
    }

    private void renderRoomsAndStores(GuiGraphics g, Font font, List<TownView.Room> rooms, int cx, int y, int mouseX, int mouseY) {
        int w = grid().width();
        g.fill(cx, y, cx + w, y + ROW - 1, HEAD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.room_store"), cx + 3, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.count"), cx + 170, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.note"), cx + 214, y + 4, GOLD);

        List<RoomGroup> groups = roomSummary(rooms);
        List<StoreRow> stores = storeSummary();
        int total = groups.size() + stores.size();
        if (total == 0) {
            g.drawString(font, Component.translatable("town_page.exile_command.no_rooms"), cx + 4, y + ROW + 4, DIM);
            return;
        }
        int end = Math.min(total, scroll + bodyRows());
        for (int i = scroll; i < end; i++) {
            int ry = y + ROW * (i - scroll + 1);
            boolean hov = mouseX >= cx && mouseX < cx + w && mouseY >= ry && mouseY < ry + ROW;
            if (hov) g.fill(cx, ry, cx + w, ry + ROW - 1, HOVER);
            g.fill(cx, ry + ROW - 1, cx + w, ry + ROW, LINE);
            if (i < groups.size()) {
                RoomGroup rg = groups.get(i);
                g.drawString(font, trim(font, titleCase(rg.type()), 160), cx + 3, ry + 4, TEXT);
                g.drawString(font, Integer.toString(rg.count()), cx + 170, ry + 4, TEXT);
                if (rg.freeBeds() > 0) {
                    g.drawString(font, rg.freeBeds() + " free", cx + 214, ry + 4, GOOD);
                }
            } else {
                StoreRow sr = stores.get(i - groups.size());
                g.drawString(font, trim(font, sr.label(), 160), cx + 3, ry + 4, sr.lacking() ? WARN : TEXT);
                g.drawString(font, Integer.toString(sr.count()), cx + 170, ry + 4, sr.lacking() ? WARN : TEXT);
                g.drawString(font, sr.note(), cx + 214, ry + 4, sr.lacking() ? BAD : DIM);
            }
        }
    }

    private void renderStations(GuiGraphics g, Font font, List<TownView.Station> stations, int cx, int y, int mouseX, int mouseY) {
        int w = grid().width();
        g.fill(cx, y, cx + w, y + ROW - 1, HEAD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.station"), cx + 3, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.worker"), cx + 126, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.state"), cx + 224, y + 4, GOLD);

        if (stations.isEmpty()) {
            g.drawString(font, Component.translatable("town_page.exile_command.no_stations"), cx + 4, y + ROW + 4, DIM);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        PathfinderMob candidate = pickWorker();
        int btnX = cx + w - 22;
        int end = Math.min(stations.size(), scroll + bodyRows());
        for (int i = scroll; i < end; i++) {
            TownView.Station st = stations.get(i);
            int ry = y + ROW * (i - scroll + 1);
            boolean hov = mouseX >= cx && mouseX < cx + w && mouseY >= ry && mouseY < ry + ROW;
            if (hov) g.fill(cx, ry, cx + w, ry + ROW - 1, HOVER);
            g.fill(cx, ry + ROW - 1, cx + w, ry + ROW, LINE);

            String blockName = mc.level != null ? mc.level.getBlockState(st.at()).getBlock().getName().getString() : "Station";
            g.drawString(font, trim(font, blockName, 118), cx + 3, ry + 4, TEXT);

            String workerName = "-";
            if (st.hand() >= 0 && mc.level != null) {
                Entity e = mc.level.getEntity(st.hand());
                if (e instanceof PathfinderMob m) workerName = Draw.name(m).getString();
                else if (e != null) workerName = e.getDisplayName().getString();
            }
            g.drawString(font, trim(font, workerName, 92), cx + 126, ry + 4, st.hand() >= 0 ? TEXT : DIM);

            int stateCol = switch (st.state()) {
                case WORKED -> GOOD;
                case SHORT -> WARN;
                case IDLE -> BAD;
            };
            g.drawString(font, Component.translatable("town_page.exile_command.state." + st.state().name().toLowerCase(Locale.ROOT)),
                    cx + 224, ry + 4, stateCol);

            if (!screen.planning && st.state() == TownView.State.IDLE) {
                boolean btnHov = mouseX >= btnX && mouseX < btnX + 20 && mouseY >= ry + 1 && mouseY < ry + ROW - 2;
                int bg = candidate == null ? BTN_OFF : btnHov ? BTN_HI : BTN;
                g.fill(btnX, ry + 1, btnX + 20, ry + ROW - 2, bg);
                g.drawCenteredString(font, "+", btnX + 10, ry + 4, candidate == null ? DIM : TEXT);
                if (btnHov) {
                    Component tip = candidate == null
                            ? Component.translatable("town_page.exile_command.no_worker")
                            : Component.translatable("town_page.exile_command.assign_tip", Draw.name(candidate));
                    g.renderTooltip(font, tip, mouseX, mouseY);
                }
            }
        }
    }

    private record RoomGroup(String type, int count, int freeBeds, BlockPos sample) {}

    private static List<RoomGroup> roomSummary(List<TownView.Room> rooms) {
        Map<String, List<TownView.Room>> byType = new LinkedHashMap<>();
        rooms.stream().sorted(Comparator.comparing(TownView.Room::type))
                .forEach(r -> byType.computeIfAbsent(r.type(), k -> new ArrayList<>()).add(r));
        List<RoomGroup> out = new ArrayList<>(byType.size());
        for (Map.Entry<String, List<TownView.Room>> e : byType.entrySet()) {
            List<TownView.Room> list = e.getValue();
            int free = (int) list.stream().filter(TownView.Room::freeBed).count();
            out.add(new RoomGroup(e.getKey(), list.size(), free, list.get(0).min()));
        }
        return out;
    }

    private record StoreRow(String label, int count, String note, boolean lacking) {}

    private static List<StoreRow> storeSummary() {
        List<StoreRow> out = new ArrayList<>();
        if (UnitBook.repairs() > 0 || UnitBook.planned() > 0) {
            out.add(new StoreRow("Build Queue", UnitBook.repairs() + UnitBook.planned(),
                    UnitBook.repairs() + "r / " + UnitBook.planned() + "p", false));
        }
        for (Map.Entry<ResourceLocation, Integer> e : UnitBook.lacking().entrySet()) {
            out.add(new StoreRow(itemLabel(e.getKey()), e.getValue(), "Short", true));
        }
        for (Map.Entry<ResourceLocation, Integer> e : UnitBook.palette().entrySet()) {
            out.add(new StoreRow(itemLabel(e.getKey()), e.getValue(), "Store", false));
        }
        return out;
    }

    private static String itemLabel(ResourceLocation id) {
        return BuiltInRegistries.ITEM.containsKey(id)
                ? BuiltInRegistries.ITEM.get(id).getDescription().getString()
                : titleCase(id.getPath());
    }

    static String formatBeads(long beads) {
        if (beads >= 10_000) return String.format(Locale.ROOT, "%.1fk", beads / 1000.0);
        return Long.toString(beads);
    }

    private static String titleCase(String raw) {
        String[] parts = raw.replace('_', ' ').split(" ");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    private static String trim(Font font, String s, int maxWidth) {
        return font.width(s) <= maxWidth ? s : font.plainSubstrByWidth(s, Math.max(8, maxWidth - 6)) + "...";
    }
}
