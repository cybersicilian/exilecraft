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
 * The Command Post's town page (docs/plans/command-post-rts.md phase 6, #753; B, or the strategy bar's book):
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
    private static final int WIDTH = 308, PAD = 5, HEAD_H = 22, TAB_H = 16, ROW = 16, MAX_ROWS = 11, Y = 34;
    private static final int BG = 0xD8101418, HEAD = 0xFF2A2218, TAB_ON = 0xFF3A2F20, TAB_OFF = 0xFF1D1A16,
            LINE = 0x30FFFFFF, HOVER = 0x28FFFFFF, BTN = 0xFF2E4A2E, BTN_HI = 0xFF3E6A3E, BTN_OFF = 0xFF2B2B2B;
    private static final int TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A, GOLD = 0xFFFFD27F, GOOD = 0xFF55DD55,
            WARN = 0xFFFFB030, BAD = 0xFFFF6050;

    private enum Tab {
        GOODS("goods"),
        ROOMS("rooms"),
        STATIONS("stations"),
        JOBS("jobs"),
        WORKS("works");

        final String id;

        Tab(String id) { this.id = id; }
    }

    private final TacticalScreen screen;
    boolean open;
    private Tab tab = Tab.GOODS;
    private int scroll;
    private final JobsTab jobs;
    private final WorksTab works = new WorksTab();

    TownPage(TacticalScreen screen) {
        this.screen = screen;
        this.jobs = new JobsTab(screen);
    }

    void toggle() {
        open = !open;
        if (open) scroll = 0;
        if (open && tab == Tab.JOBS) JobsTab.ask();
        if (open && tab == Tab.WORKS) WorksTab.ask();
    }

    /** Opens the page on the works and their bills (an outline's building just went on the ground). */
    void showWorks() {
        open = true;
        tab = Tab.WORKS;
        scroll = 0;
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_O) {
            toggle();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && open) {
            open = false;
            return true;
        }
        return false;
    }

    private int x0() {
        return (screen.width - WIDTH) / 2;
    }

    private int bodyRows() {
        return Math.min(MAX_ROWS, Math.max(1, totalRows()));
    }

    private int totalRows() {
        TownView v = TownLayer.view();
        return switch (tab) {
            case GOODS -> v.goods().size();
            case ROOMS -> roomSummary(v.rooms()).size() + storeSummary().size();
            case STATIONS -> v.stations().size();
            case JOBS -> jobs.rows();
            case WORKS -> works.rows();
        };
    }

    private int height() {
        return PAD * 2 + HEAD_H + TAB_H + ROW * (bodyRows() + 1) + 4;
    }

    boolean contains(double x, double y) {
        return open && x >= x0() && x < x0() + WIDTH && y >= Y && y < Y + height();
    }

    boolean scroll(double x, double y, double delta) {
        if (!contains(x, y)) return false;
        int max = Math.max(0, totalRows() - MAX_ROWS);
        scroll = Mth.clamp(scroll + (delta < 0 ? 1 : -1), 0, max);
        return true;
    }

    boolean click(double x, double y, int button) {
        if (!contains(x, y)) return false;
        if (button != 0 && tab != Tab.JOBS) return true;
        int x0 = x0(), tabY = Y + PAD + HEAD_H;
        if (y >= tabY && y < tabY + TAB_H) {
            int tabW = (WIDTH - PAD * 2) / Tab.values().length;
            int idx = (int) ((x - (x0 + PAD)) / tabW);
            if (button == 0 && idx >= 0 && idx < Tab.values().length) {
                tab = Tab.values()[idx];
                scroll = 0;
                if (tab == Tab.JOBS) JobsTab.ask();
                if (tab == Tab.WORKS) WorksTab.ask();
            }
            return true;
        }
        int rowsTop = tabY + TAB_H + ROW + 2;
        if (y < rowsTop) return true;
        int idx = scroll + (int) ((y - rowsTop) / ROW);
        if (tab == Tab.WORKS) return true;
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
                int btnX = x0 + WIDTH - PAD - 22;
                if (st.state() == TownView.State.IDLE && x >= btnX && x < btnX + 20) {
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
        TownView v = TownLayer.view();
        TownView.Figures f = v.figures();
        int x = x0(), y = Y, h = height();
        g.fill(x, y, x + WIDTH, y + h, BG);
        g.renderOutline(x, y, WIDTH, h, 0x60FFD27F);

        int cx = x + PAD, cy = y + PAD;
        renderHeader(g, font, f, cx, cy, mouseX, mouseY);
        int tabY = cy + HEAD_H;
        renderTabs(g, font, cx, tabY, mouseX, mouseY);
        int bodyY = tabY + TAB_H + 2;
        switch (tab) {
            case GOODS -> renderGoods(g, font, v.goods(), cx, bodyY, mouseX, mouseY);
            case ROOMS -> renderRoomsAndStores(g, font, v.rooms(), cx, bodyY, mouseX, mouseY);
            case STATIONS -> renderStations(g, font, v.stations(), cx, bodyY, mouseX, mouseY);
            case JOBS -> jobs.render(g, font, cx, bodyY, WIDTH - PAD * 2, ROW, scroll, MAX_ROWS, mouseX, mouseY);
            case WORKS -> works.render(g, font, cx, bodyY, WIDTH - PAD * 2, ROW, scroll, MAX_ROWS, mouseX, mouseY);
        }
    }

    private void renderHeader(GuiGraphics g, Font font, TownView.Figures f, int cx, int cy, int mouseX, int mouseY) {
        g.fill(cx - 1, cy, cx + WIDTH - PAD * 2 + 1, cy + HEAD_H - 2, HEAD);
        int tx = cx + 3, ty = cy + 6;
        // Treasury
        DefenceIcons.small(g, new ItemStack(Items.GOLD_INGOT), tx, ty);
        String coins = formatCoins(f.treasury());
        g.drawString(font, coins, tx + 10, ty, GOLD);
        tx += 52;
        // People / free beds
        DefenceIcons.small(g, new ItemStack(Items.WHITE_BED), tx, ty);
        g.drawString(font, f.people() + "/" + f.freeBeds(), tx + 10, ty, f.freeBeds() == 0 ? WARN : TEXT);
        tx += 46;
        // Mood
        DefenceIcons.small(g, new ItemStack(Items.CAKE), tx, ty);
        int mc = f.mood() < 0 ? DIM : f.mood() >= 60 ? GOOD : f.mood() >= 35 ? WARN : BAD;
        g.drawString(font, f.mood() < 0 ? "?" : Integer.toString(f.mood()), tx + 10, ty, mc);
        tx += 38;
        // Safety
        DefenceIcons.small(g, new ItemStack(Items.SHIELD), tx, ty);
        int sc = f.safety() < 0 ? DIM : f.safety() >= 60 ? GOOD : f.safety() >= 35 ? WARN : BAD;
        g.drawString(font, f.safety() < 0 ? "?" : Integer.toString(f.safety()), tx + 10, ty, sc);
        tx += 38;
        // Tier -> Next Tier
        DefenceIcons.small(g, new ItemStack(Items.BELL), tx, ty);
        Component tierText = f.tier().isEmpty()
                ? Component.translatable("town_page.exile_command.no_town")
                : Component.translatable("layers.exile_command.tier_name." + f.tier());
        if (!f.next().isEmpty()) {
            tierText = tierText.copy().append(" -> ")
                    .append(Component.translatable("layers.exile_command.tier_name." + f.next()));
        }
        g.drawString(font, tierText, tx + 10, ty, TEXT);

        if (mouseX >= tx && mouseX < cx + WIDTH - PAD * 2 && mouseY >= cy && mouseY < cy + HEAD_H && !f.tier().isEmpty()) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable("layers.exile_command.tier",
                    Component.translatable("layers.exile_command.tier_name." + f.tier())));
            if (!f.next().isEmpty()) {
                tip.add(Component.translatable("layers.exile_command.next_tier",
                        Component.translatable("layers.exile_command.tier_name." + f.next())));
                if (f.lacksPeople() > 0) tip.add(Component.translatable("layers.exile_command.lacks_people", f.lacksPeople()));
                for (String lack : f.lacks()) {
                    tip.add(Component.translatable("layers.exile_command.lacks_feature",
                            Component.translatable("layers.exile_command.feature." + lack)));
                }
            }
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    private void renderTabs(GuiGraphics g, Font font, int cx, int y, int mouseX, int mouseY) {
        int tabW = (WIDTH - PAD * 2) / Tab.values().length;
        for (int i = 0; i < Tab.values().length; i++) {
            Tab t = Tab.values()[i];
            int tx = cx + i * tabW;
            boolean active = t == tab;
            boolean hov = mouseX >= tx && mouseX < tx + tabW - 2 && mouseY >= y && mouseY < y + TAB_H;
            g.fill(tx, y, tx + tabW - 2, y + TAB_H, active ? TAB_ON : hov ? HOVER : TAB_OFF);
            Component label = Component.translatable("town_page.exile_command.tab." + t.id);
            g.drawCenteredString(font, label, tx + (tabW - 2) / 2, y + 4, active ? GOLD : TEXT);
        }
    }

    private void renderGoods(GuiGraphics g, Font font, List<TownView.Good> goods, int cx, int y, int mouseX, int mouseY) {
        int w = WIDTH - PAD * 2;
        g.fill(cx, y, cx + w, y + ROW - 1, HEAD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.good"), cx + 3, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.made"), cx + 92, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.used"), cx + 130, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.stock"), cx + 168, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.makers"), cx + 206, y + 4, GOLD);
        g.drawString(font, Component.translatable("town_page.exile_command.col.open"), cx + 236, y + 4, GOLD);

        if (goods.isEmpty()) {
            g.drawString(font, Component.translatable("trade.exile_command.no_goods"), cx + 4, y + ROW + 4, DIM);
            return;
        }
        int end = Math.min(goods.size(), scroll + MAX_ROWS);
        for (int i = scroll; i < end; i++) {
            TownView.Good row = goods.get(i);
            int ry = y + ROW * (i - scroll + 1);
            g.fill(cx, ry + ROW - 1, cx + w, ry + ROW, LINE);
            int netColor = row.netTenths() < 0 ? BAD : row.netTenths() > 0 ? GOOD : TEXT;
            g.drawString(font, trim(font, titleCase(row.id()), 86), cx + 3, ry + 4, TEXT);
            g.drawString(font, tenths(row.madeTenths()), cx + 92, ry + 4, row.madeTenths() > 0 ? GOOD : DIM);
            g.drawString(font, tenths(row.usedTenths()), cx + 130, ry + 4, row.usedTenths() > 0 ? netColor : DIM);
            g.drawString(font, Integer.toString(row.stock()), cx + 168, ry + 4, TEXT);
            g.drawString(font, Integer.toString(row.makers()), cx + 206, ry + 4, row.makers() > 0 ? TEXT : DIM);
            if (!row.openTrade().isEmpty()) {
                g.drawString(font, trim(font, titleCase(row.openTrade()), 60), cx + 236, ry + 4, WARN);
            }
        }
    }

    private void renderRoomsAndStores(GuiGraphics g, Font font, List<TownView.Room> rooms, int cx, int y, int mouseX, int mouseY) {
        int w = WIDTH - PAD * 2;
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
        int end = Math.min(total, scroll + MAX_ROWS);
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
        int w = WIDTH - PAD * 2;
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
        int end = Math.min(stations.size(), scroll + MAX_ROWS);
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

            if (st.state() == TownView.State.IDLE) {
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

    private static String tenths(int v) {
        return v % 10 == 0 ? Integer.toString(v / 10) : String.format(Locale.ROOT, "%.1f", v / 10.0);
    }

    private static String formatCoins(long copper) {
        if (copper >= 10_000) return String.format(Locale.ROOT, "%.1fk", copper / 1000.0);
        return Long.toString(copper);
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
