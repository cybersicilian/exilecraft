package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** The charter and command post use the same live tables. Only the post can open local trade. */
final class TownPage {
    private static final int PAD = TownGrid.PAD, HEAD_H = TownGrid.HEAD,
            ROW = TownGrid.ROW, MAX_ROWS = 16;
    private static final int BG = TownInk.BG, GOLD = TownInk.GOLD;

    enum Tab {
        CAMP("camp", CivicGlyph.CAMP), WORKS("works", CivicGlyph.WORKS),
        ZONES("zones", CivicGlyph.ZONES), WORKERS("workers", CivicGlyph.WORKERS),
        JOBS("jobs", CivicGlyph.JOBS), GOODS("goods", CivicGlyph.GOODS),
        ROOMS("rooms", CivicGlyph.ROOMS), STATIONS("stations", CivicGlyph.STATIONS);

        final String id;

        final CivicGlyph glyph;

        Tab(String id, CivicGlyph glyph) {
            this.id = id;
            this.glyph = glyph;
        }
    }

    private final TacticalScreen screen;
    boolean open;
    private Tab tab = Tab.GOODS;
    private int scroll;
    private final TableTrail<Tab> trail = new TableTrail<>(Tab.class);
    private String selected = "";
    private boolean keyboard;
    final ShiftWatch posting = new ShiftWatch();
    private boolean findingJob;
    private int rosterAge;
    private java.util.UUID returningWorker;
    private final TableSearch<TownView.Good> find = new TableSearch<>(r -> SupplyTable.query(r.id()), this::filter);
    private List<TownView.Good> lastGoods;
    private final TableIntent<TownView.Good, String> supplies = new TableIntent<>(TownView.Good::id);
    private final JobsTab jobs;
    private final WorkHall hall;
    private final GoodsDesk stock;
    private boolean supply() { return open && tab==Tab.GOODS && stock.enabled(); }
    boolean fullDesk() { return staffing() || supply(); }
    boolean staffing() { return open && (tab==Tab.JOBS || tab==Tab.WORKERS) && hall.enabled(); }
    boolean hiring() { return staffing() && tab==Tab.JOBS && jobs.comparing(); }
    private final SkillsTab workers;
    private final ZonesTab zones;
    private final WorksTab works = new WorksTab();
    private final RoomsTab rooms = new RoomsTab(this);
    private final StationTab stations;
    final CampTab camp;

    TownPage(TacticalScreen screen) {
        this.screen = screen;
        this.jobs = new JobsTab(screen);
        this.workers = new SkillsTab(screen);
        this.hall = new WorkHall(screen,jobs,workers);
        this.stock = new GoodsDesk(screen,jobs);
        this.zones = new ZonesTab(screen);
        this.camp = new CampTab(screen);
        this.stations = new StationTab(screen);
    }

    TableSearch<?> search() {
        if (!open || staffing() && (hall.reviewing() || hall.picking())) return null;
        return switch (tab) {
            case GOODS -> supply()?stock.search():find;
            case JOBS -> jobs.search();
            case WORKERS -> workers.filter();
            default -> null;
        };
    }

    private List<TownView.Good> goods() { return find.rows(TownLayer.view().goods()); }

    private void filter() {
        scroll = 0;
        selected = goods().isEmpty() ? "" : goods().getFirst().id();
        keyboard = true;
    }

    boolean zoning() { return open && tab == Tab.ZONES; }
    boolean mapping() { return zoning() && zones.plan.active(); }
    boolean dragMap(double dx, double dy) { return mapping() && zones.plan.drag(dx, dy); }
    void releaseMap() { zones.plan.release(); }

    int zoneFocus(int mx, int my) {
        if (!zoning()) return -1;
        if (mapping() ? zones.frame().folded() : zones.survey.compact())
            return zones.highlight(-1, mx, my, !contains(mx, my));
        int left = x0() + PAD, top = ledgerTop() + PAD + HEAD_H + tabHeight() + ROW + 2;
        int at = mx >= left && mx < left + grid().width() ? window().hit(scroll, my, top, ROW) : -1;
        return zones.highlight(at, mx, my, !contains(mx, my) && !screen.districts.open);
    }
    boolean typed(char c) { return staffing() && hall.picking() ? hall.typed(c) : zoning() && zones.typed(c); }

    private void workforce() {
        if (JobsTab.town().isPresent()) workers.roster(JobsTab.town().get());
        else JobsTab.ask();
    }

    void notice(Component message) { screen.toast(message); }

    void camp() { openAt(Tab.CAMP); }

    void openAt(Tab next) {
        screen.closeTools();
        screen.trade.close();
        open = true;
        select(next);
    }

    boolean watching(Tab view) { return open && tab == view; }
    boolean watchingCamp() { return watching(Tab.CAMP); }
    boolean watchingWorks() { return watching(Tab.WORKS); }

    void close() {
        stock.close();
        camp.cancel();
        WorksTab.cancelErase();
        zones.leave();
        stations.cancel();
        jobs.leave();
        returningWorker = null;
        workers.close();
        find.blur();
        open = false;
    }

    void toggle() {
        if (open) close();
        else openAt(tab);
    }

    /** Placing a plan may already have supplied a fresh book and selected site. */
    void showWorks() {
        screen.closeTools();
        screen.trade.close();
        open = true;
        trail.clear();
        enter(Tab.WORKS, false);
    }

    void tick() {
        stations.tick();
        if (watchingCamp() || screen.planning && (!open || fullDesk())) camp.tick();
        else camp.cancel();
        if (watchingWorks()) works.tick();
        else WorksTab.cancelErase();
        if (open && tab == Tab.JOBS) {
            jobs.tick();
            if (++rosterAge % 160 == 0) {
                jobs.refresh();
                if (jobs.comparing() && staffing()) JobsTab.ask();
            }
        }
        if (open && tab == Tab.WORKERS) {
            workers.tick();
            if (!workers.open()) JobsTab.town().ifPresent(workers::roster);
            if (++rosterAge % 60 == 0) {
                if (workers.open()) workers.refresh();
                else JobsTab.ask();
            }
        }
    }

    void toggleWorks() {
        if (watchingWorks()) close();
        else if (open) link(Tab.WORKS);
        else openAt(Tab.WORKS);
    }

    void build() { screen.tool(GLFW.GLFW_KEY_N); }

    void topOfJobs() { scroll = 0; findingJob = false; }
    void resumeJob() { findingJob = true; }

    void zones() { link(Tab.ZONES); }

    void inspectZone(int district) {
        openAt(Tab.ZONES);
        zones.inspect(district);
        if (zones.index() >= 0) scroll = window().reveal(scroll, zones.index());
    }

    void inspectSource(java.util.UUID town, com.cybersicilian.exile.rules.district.DistrictKind kind) {
        if (!town.equals(DistrictTray.town())) {
            notice(TownInk.word("source_wait"));
            return;
        }
        int at = MaterialSource.choice(kind, -1, DistrictTray.book());
        if (at >= 0) inspectZone(DistrictTray.book().get(at).view().id());
        else {
            screen.closeTools();
            screen.districts.forJob(kind);
        }
    }

    void directory(java.util.UUID town, boolean skills, boolean free) {
        openAt(Tab.WORKERS);
        workers.directory(town, skills, free);
    }

    void vacancy(String id) {
        openAt(Tab.JOBS);
        hall.allow(id);
        jobs.focus(id);
        findingJob = true;
    }

    void inspectWorker(java.util.UUID town, java.util.UUID worker) {
        openAt(Tab.WORKERS);
        workers.inspect(town, worker);
    }

    void source(java.util.UUID town, MaterialSource lead) {
        if (!town.equals(DistrictTray.town())) {
            notice(TownInk.word("source_wait"));
            return;
        }
        link(Tab.ZONES);
        zones.source(lead);
        if (zones.index() >= 0) scroll = window().reveal(scroll, zones.index());
    }

    void staff(String trade) {
        link(Tab.JOBS);
        hall.allow(trade);
        jobs.focus(trade);
        findingJob = true;
    }

    void fromJob(com.cybersicilian.exile_command.net.SkillNetwork.Row person) {
        var town = JobsTab.town();
        if (town.isEmpty()) return;
        link(Tab.WORKERS);
        if (trail.previous() == Tab.JOBS) returningWorker = person.worker();
        workers.inspect(town.get(), person.worker());
    }

    void forWorker(com.cybersicilian.exile_command.net.SkillNetwork.Row person) {
        link(Tab.JOBS);
        jobs.forWorker(person);
        if (staffing()) hall.details();
        findingJob = true;
    }

    boolean founding() {
        return TownLayer.view() != TownView.NONE && TownLayer.view().figures().people() == 0;
    }

    void builders() {
        if (founding()) link(Tab.CAMP);
        else staff("builder");
    }

    void lookAt(Vec3 point) {
        close();
        TacticalView.lookAt(point);
        screen.mark(point, GOLD);
    }

    private void select(Tab next) {
        returningWorker = null;
        trail.clear();
        enter(next, true);
    }

    void link(Tab next) {
        if (next == Tab.JOBS) returningWorker = null;
        trail.link(tab, next);
        enter(next, true);
    }

    void back() {
        var last = trail.back();
        if (last == null) close();
        else enter(last, true);
    }

    private void enter(Tab next, boolean requestWorks) {
        camp.cancel();
        WorksTab.cancelErase();
        find.blur();
        if (tab != Tab.JOBS || !jobs.comparing()) trail.remember(tab, scroll);
        if (next != Tab.WORKERS) workers.close();
        if (next != Tab.ZONES) zones.leave();
        stations.cancel();
        if (next != Tab.JOBS) jobs.leave();
        tab = next;
        hall.enter(next == Tab.JOBS);
        stock.search().blur();
        scroll = trail.position(tab);
        keyboard = false;
        findingJob = tab == Tab.JOBS;
        switch (tab) {
            case CAMP -> camp.ask();
            case JOBS -> {
                if (!jobs.resume(returningWorker)) jobs.refresh();
                returningWorker = null;
            }
            case WORKERS -> workforce();
            case WORKS -> { if (requestWorks) WorksTab.ask(); }
            case GOODS -> {
                stock.enter();
                scroll = window().reveal(scroll, selectedIndex(goods()));
            }
            default -> { }
        }
        TownInk.announce(TownBar.describe(tab));
    }

    boolean shortcut(int key) {
        if (key < GLFW.GLFW_KEY_1 || key > GLFW.GLFW_KEY_8
                || !net.minecraft.client.gui.screens.Screen.hasAltDown()) return false;
        openAt(Tab.values()[key - GLFW.GLFW_KEY_1]);
        return true;
    }

    void afterPlan(boolean available) {
        if (tab == Tab.CAMP) {
            screen.closeTools();
            open = true;
            camp.ask();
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
        if (staffing() && hall.picking()) return hall.key(key);
        if (zoning() && zones.editing()) return zones.key(key, scroll, bodyRows());
        if (key == GLFW.GLFW_KEY_O) {
            toggle();
            return true;
        }
        if (!open) return false;
        if (staffing()) {
            if (hall.reviewing()) return hall.key(key);
            if (shortcut(key)) return true;
            if (key==GLFW.GLFW_KEY_Z) { select(Tab.ZONES);return true; }
            hall.key(key);
            return true;
        }
        if (shortcut(key)) return true;
        if (supply()) { stock.key(key);return true; }
        if (key==GLFW.GLFW_KEY_ESCAPE && screen.planning && tab==Tab.GOODS && stock.returnFromDetails()) return true;
        if (key==GLFW.GLFW_KEY_ESCAPE && screen.planning && hall.returnToDesk(tab)) return true;
        if (key == GLFW.GLFW_KEY_Z && !zoning()) {
            if (tab != Tab.WORKS || !works.source(this, scroll, bodyRows())) select(Tab.ZONES);
            return true;
        }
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
            if (zoning()) scroll = window().reveal(scroll, zones.index());
            return true;
        }
        if (tab == Tab.WORKERS && workers.open()) {
            if (workers.empty() && workers.matrix() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
                link(Tab.CAMP);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE && !workers.matrix()) { workers.flip(); return true; }
            if (workers.key(key, scroll, bodyRows())) {
                if (watching(Tab.WORKERS)) scroll = window().reveal(scroll, workers.index());
                return true;
            }
        }
        if (tab == Tab.STATIONS && stations.reviewKey(key, scroll, bodyRows())) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (tab == Tab.JOBS && jobs.back()) return true;
            if (tab == Tab.CAMP && camp.cancel()) return true;
            if (tab == Tab.WORKS && WorksTab.cancelErase()) return true;
            back();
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
            if (watching(Tab.JOBS) && jobs.focusIndex() >= 0) scroll = window().reveal(scroll, jobs.focusIndex());
            return true;
        }
        if (tab == Tab.ROOMS || tab == Tab.STATIONS) {
            if (totalRows() == 0 && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
                build();
                return true;
            }
            if (tab == Tab.ROOMS && rooms.key(key, scroll, bodyRows())) {
                if (watching(Tab.ROOMS)) scroll = window().reveal(scroll, rooms.index());
                return true;
            }
            if (tab == Tab.STATIONS && stations.key(key, scroll, bodyRows())) {
                if (watching(Tab.STATIONS)) scroll = window().reveal(scroll, stations.index());
                return true;
            }
        }
        if (tab == Tab.WORKS) return works.key(this, key, scroll, bodyRows());
        if (tab == Tab.GOODS && key == GLFW.GLFW_KEY_M && !screen.planning) {
            screen.trade.show(selected);
            return true;
        }
        if (tab != Tab.GOODS) return false;
        var goods = goods();
        if (goods.isEmpty()) return false;
        int at = selectedIndex(goods);
        int dir = TableWindow.step(key, bodyRows());
        if (dir != 0) {
            at = at < 0 ? window().clamp(scroll) : Mth.clamp(at + dir, 0, goods.size() - 1);
            keyboard = true;
            selected = goods.get(at).id();
            TownInk.announce(SupplyTable.describe(goods.get(at)));
            scroll = window().reveal(scroll, at);
            return true;
        }
        if (TableIntent.selected(at, scroll, bodyRows(), goods.size()) && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            act(goods.get(at), true);
            return true;
        }
        return false;
    }

    private TownGrid grid() { return TownGrid.fit(screen.width); }
    private int ledgerTop() { return TownGrid.ledgerTop(screen.height); }
    private int tabHeight() { return grid().tabHeight(screen.height); }
    private int x0() { return grid().left(screen.width); }

    private int extra() {
        if (tab == Tab.ZONES) return ZonesTab.PALETTE;
        if (tab == Tab.WORKERS && workers.matrix() && !workers.empty()) return grid().workerDetails(screen.height, workers.rows());
        return 0;
    }

    private TableWindow window() {
        int fixed = grid().fixed(screen.height) + extra();
        return TableWindow.aboveTools(totalRows(), screen.height, fixed, ROW, MAX_ROWS);
    }

    private int bodyRows() { return window().rows(); }

    private int selectedIndex(List<TownView.Good> goods) {
        for (int i = 0; i < goods.size(); i++) if (goods.get(i).id().equals(selected)) return i;
        return -1;
    }

    void showRooms() { openAt(Tab.ROOMS); }
    void restoreGoods() { openAt(Tab.GOODS); }

    void inspectGood(String id) {
        restoreGoods();
        if (supply()) stock.inspect(id);
        else highlightGood(id);
    }
    void highlightGood(String id) {
        if (!id.isEmpty() && goods().stream().noneMatch(g -> g.id().equals(id))) find.clear();
        selected=id;
        scroll=window().reveal(scroll,selectedIndex(goods()));
    }

    void advice(TownView.Good good) { act(good,true); }

    private void act(TownView.Good row, boolean advice) {
        selected = row.id();
        trail.remember(tab, scroll);
        if (advice) {
            switch (row.cause()) {
                case STAFF, CLOSED, BUSY -> {
                    staff(row.subject());
                    return;
                }
                case ROOM -> {
                    screen.stamps.forRoom(row.subject());
                    return;
                }
                case PHYSICAL -> {
                    link(Tab.STATIONS);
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
        screen.trade.show(advice && row.cause() == com.cybersicilian.exile.rules.work.SupplyCause.INPUT
                ? row.subject() : row.id());
    }

    private int totalRows() {
        TownView v = TownLayer.view();
        return switch (tab) {
            case GOODS -> goods().size();
            case ROOMS -> rooms.rows();
            case STATIONS -> v.stations().size();
            case JOBS -> jobs.rows();
            case WORKERS -> workers.rows();
            case ZONES -> zones.rows();
            case WORKS -> works.rows();
            case CAMP -> camp.rows();
        };
    }

    private int height() {
        return PAD * 2 + HEAD_H + tabHeight() + ROW * (bodyRows() + 1) + 4 + extra();
    }

    void reserve(MapCaptions captions) {
        if (zoning() && zones.survey.compact()) zones.survey.reserve(captions);
        else if (open) captions.reserve(x0(), ledgerTop(), grid().outer(), height());
        else if (screen.trade.open) captions.reserve(x0(), ledgerTop(), grid().outer(), screen.trade.height());
    }

    boolean contains(double x, double y) {
        if (fullDesk()) return true;
        if (mapping()) {
            if (zones.frame().contains(x, y)) return true;
            if (zones.frame().folded()) return false;
        } else if (zoning() && zones.survey.compact()) return zones.survey.contains(x, y);
        return open && x >= x0() && x < x0() + grid().outer() && y >= ledgerTop() && y < ledgerTop() + height();
    }

    boolean scroll(double x, double y, double delta) {
        if (supply()) { stock.scroll(delta); return true; }
        if (staffing()) { hall.scroll(delta); return true; }
        if (!contains(x, y)) return false;
        if (mapping() && zones.frame().contains(x, y)) {
            zones.plan.zoom(zones.frame(), x, y, delta);
            return true;
        }
        if (zoning() && !mapping() && zones.survey.compact()) return true;
        if (delta != 0) scroll = window().clamp(scroll + (delta < 0 ? 1 : -1));
        if (tab == Tab.GOODS) { selected = ""; keyboard = false; }
        if (tab == Tab.JOBS) { jobs.clearFocus(); findingJob = false; }
        if (tab == Tab.CAMP) camp.clearFocus();
        if (tab == Tab.ZONES) zones.scroll();
        if (tab == Tab.WORKERS) workers.unfocus();
        if (tab == Tab.ROOMS) rooms.clear();
        if (tab == Tab.STATIONS) stations.clear();
        return true;
    }

    private SkillsTab people() {
        return tab == Tab.WORKERS ? workers : tab == Tab.JOBS && jobs.comparing() ? jobs.crew() : null;
    }

    boolean hitFrame(double x, double y, int button, boolean trading, Tab previous) {
        int tabY = ledgerTop() + PAD + HEAD_H, dx = (int) x - x0() - PAD;
        if (y >= tabY + tabHeight()) return false;
        if (y < ledgerTop() + PAD || dx < 0 || dx >= grid().width()) return true;
        var crew = trading ? null : people();
        if (y < tabY && crew != null && crew.bar() != null) {
            var layout = new RosterBar.Layout(grid().width(), previous != null || screen.roster.open);
            if (button == 0 && dx < layout.start()) back();
            else if (button == 0) crew.bar().click(dx, layout);
            else if (button == 1 && dx >= layout.start() && dx < layout.count()) crew.bar().find.clear();
            return true;
        }
        if (button != 0) return true;
        if (y >= tabY) {
            int index = grid().tabAt(dx, Tab.values().length);
            var next = Tab.values()[index];
            if (trading) openAt(next);
            else select(next);
            return true;
        }
        int back = previous != null || !trading && screen.roster.open ? HEAD_H : 0;
        if (dx < back) {
            if (trading) restoreGoods();
            else back();
            return true;
        }
        var field = TownBar.figure(new TownGrid(grid().width() - back), dx - back);
        if (field != null) {
            if (trading) {
                openAt(field.destination);
                if (field == TownBar.Figure.WATCH) jobs.focus("guard");
            } else if (field == TownBar.Figure.WATCH) staff("guard");
            else link(field.destination);
        }
        return true;
    }

    boolean click(double x, double y, int button) {
        if (supply()) { stock.click(x,y,button);return true; }
        if (staffing()) { hall.click(x,y,button);return true; }
        if (!contains(x, y)) {
            if (button == 0 && zoning() && !mapping() && !zones.editing() && screen.overGround(x, y)) {
                int at = screen.districts.under(x, y);
                if (at >= 0) {
                    zones.inspect(DistrictTray.book().get(at).view().id());
                    scroll = window().reveal(scroll, at);
                    return true;
                }
            }
            return false;
        }
        if (mapping() && zones.frame().contains(x, y)) {
            zones.mapClick(x, y, button);
            if (zones.index() >= 0) scroll = window().reveal(scroll, zones.index());
            return true;
        }
        if (zoning() && !mapping() && zones.survey.compact()) {
            if (button == 0) zones.overview();
            return true;
        }
        if (button != 0 && tab != Tab.JOBS && tab != Tab.GOODS && tab != Tab.WORKERS && tab != Tab.ZONES) {
            if (tab == Tab.CAMP) camp.cancel();
            if (tab == Tab.STATIONS) stations.cancel();
            if (tab == Tab.WORKS) WorksTab.cancelErase();
            return true;
        }
        int x0 = x0(), tabY = ledgerTop() + PAD + HEAD_H;
        if (hitFrame(x, y, button, false, trail.previous())) return true;
        int rowsTop = tabY + tabHeight() + ROW + 2;
        int dx = (int) x - x0 - PAD;
        jobs.size(grid().width());
        works.size(grid().width());
        if (dx < 0 || dx >= grid().width()) return true;
        if (tab == Tab.ZONES && y >= rowsTop + bodyRows() * ROW + 2) {
            if (button == 0) zones.palette(dx, grid());
            return true;
        }
        if (y < rowsTop) {
            if (zoning() && button == 0 && y >= rowsTop - ROW && dx < grid().zone()) {
                zones.toggleMap();
                return true;
            }
            if (zoning() && button == 0 && y >= rowsTop - ROW && dx >= grid().locate()
                    && (zones.rows() > 0 || zones.survey.active())) {
                zones.overview();
                return true;
            }
            if (tab == Tab.GOODS && y >= rowsTop - ROW && dx < new MarketGrid(grid().width()).nameEnd()) {
                if (button == 0) find.start();
                else if (button == 1) find.clear();
            }
            if (tab == Tab.WORKERS && button == 0 && y >= rowsTop - ROW && workers.open()) {
                workers.size(grid());
                if (!workers.matrix() && dx < new SkillGrid(grid().width()).left()) workers.flip();
                else workers.header(dx);
            }
            if (tab == Tab.JOBS && y >= rowsTop - ROW) jobs.header(dx, button);
            if (tab == Tab.WORKS && y >= rowsTop - ROW) works.header(this, (int) x - x0 - PAD);
            return true;
        }
        if (tab == Tab.WORKERS && workers.open() && workers.matrix() && workers.empty() && y < rowsTop + ROW) {
            if (button == 0) link(Tab.CAMP);
            return true;
        }
        if ((tab == Tab.ROOMS || tab == Tab.STATIONS) && totalRows() == 0 && y < rowsTop + ROW) {
            if (button == 0) build();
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
            if (button == 0) {
                var good = goods().get(idx);
                if (supplies.accept(idx, good)) act(good, dx >= new MarketGrid(grid().width()).next());
                else notice(TownInk.word("pick_again"));
            }
            return true;
        }
        if (tab == Tab.CAMP) {
            if (button == 0) camp.click(idx);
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
        if (tab == Tab.ROOMS) rooms.click(idx);
        if (tab == Tab.STATIONS) stations.click(idx, dx, grid().width());
        return true;
    }

    int frame(GuiGraphics g, Font font, int mouseX, int mouseY, int h, Tab active, Tab previous) {
        var grid = grid();
        int x = x0(), cx = x + PAD, cy = ledgerTop() + PAD, tabY = cy + HEAD_H;
        g.fill(x - 2, ledgerTop() + 2, x + grid.outer() + 1, ledgerTop() + h + 2, 0x80000000);
        g.fill(x, ledgerTop(), x + grid.outer(), ledgerTop() + h, BG);
        g.renderOutline(x, ledgerTop(), grid.outer(), h, TownInk.EDGE);
        g.renderOutline(x + 1, ledgerTop() + 1, grid.outer() - 2, h - 2, TownInk.SEAM);
        var crew = open && active == tab ? people() : null;
        if (crew != null && crew.bar() != null) {
            var layout = new RosterBar.Layout(grid.width(), previous != null || screen.roster.open);
            var back = previous == null ? Component.translatable("roster.exile_command.tab_units") : TownBar.title(previous);
            crew.bar().draw(g, font, layout, cx, cy, mouseX, mouseY, crew.sheet(), crew.busy(), back);
        } else TownBar.header(g, font, grid, TownLayer.view().figures(), cx, cy, mouseX, mouseY, previous, open && screen.roster.open);
        TownBar.tabs(g, font, grid, active, cx, tabY, tabHeight(), mouseX, mouseY);
        return tabY + tabHeight() + 2;
    }

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!open) return;
        if (supply()) { stock.draw(g,font,mouseX,mouseY);return; }
        if (staffing()) { hall.draw(g,font,mouseX,mouseY);return; }
        if (mapping()) {
            zones.drawMap(g, font, zoneFocus(mouseX, mouseY), mouseX, mouseY);
            if (zones.frame().folded()) return;
        } else if (zoning() && zones.survey.compact()) {
            zones.survey.returnButton(g, font, mouseX, mouseY);
            return;
        }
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
        int cx = x0() + PAD;
        int bodyY = frame(g, font, mouseX, mouseY, height(), tab, trail.previous());
        switch (tab) {
            case GOODS -> {
                int over = mouseX < cx || mouseX >= cx + grid().width() ? -1
                        : TableIntent.at(scroll, bodyRows(), ROW, mouseY - bodyY - ROW);
                supplies.paint(goods(), scroll, bodyRows(), over, mouseX, mouseY);
                SupplyTable.render(g, font, find, goods(), cx, bodyY, grid().width(), ROW, scroll,
                        bodyRows(), selected, keyboard, mouseX, mouseY);
            }
            case ROOMS -> rooms.draw(g, font, cx, bodyY, grid().width(), scroll, bodyRows(), mouseX, mouseY);
            case STATIONS -> stations.draw(g, font, cx, bodyY, grid().width(), scroll, bodyRows(), mouseX, mouseY);
            case WORKERS -> workers.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case ZONES -> zones.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case JOBS -> jobs.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case CAMP -> camp.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY);
            case WORKS -> works.render(g, font, cx, bodyY, grid().width(), ROW, scroll, bodyRows(), mouseX, mouseY,
                    founding());
        }
    }

    static String formatBeads(long beads) {
        if (beads >= 10_000) return String.format(Locale.ROOT, "%.1fk", beads / 1000.0);
        return Long.toString(beads);
    }
}
