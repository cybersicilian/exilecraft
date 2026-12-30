package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.BuildNetwork.Row;
import com.cybersicilian.exile_command.net.BuildNetwork.Site;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** One line per site. Open its bill in place, inspect the ground or change its next dispatch. */
public final class WorksTab {
    private static final int HEAD = 0xFF2A2218, LINE = 0x30FFFFFF, WORK = 0xFF191F23, FOCUS = 0xFF3A362B,
            TEXT = 0xFFE8E8E8, GOLD = 0xFFFFD27F, DIM = 0xFFB1B1AC, WARN = 0xFFFFB030, GOOD = 0xFF83D481, BAD = 0xFFFF8272;
    private static final int LOCATION = 232, PRIORITY = 254, HOLD = 276, PAGE = 248;
    private record Line(Row work, BuildNetwork.Need need) {}
    private static BuildNetwork.Works book = BuildNetwork.Works.NONE, news;
    private static List<Line> lines = List.of();
    private static String expanded = "", selected = "";
    private static boolean reveal, lostSelection;
    private static String inspecting = "";
    private static BuildNetwork.Order pendingErase;
    private static long eraseUntil;

    static boolean cancelErase() {
        boolean active = pendingErase != null && net.minecraft.Util.getMillis() < eraseUntil;
        pendingErase = null;
        return active;
    }

    private static boolean confirming(Site site) {
        return pendingErase != null && net.minecraft.Util.getMillis() < eraseUntil && book.mayPlan()
                && site.mode() == BuildQueue.Mode.DRAFT
                && pendingErase.equals(BuildNetwork.Order.edit(book, site, BuildQueue.Change.ERASE_DRAFT));
    }
    private static java.util.UUID inspectTown;

    static void inspect(java.util.UUID town, String site) {
        inspecting = site;
        inspectTown = town;
        send(BuildNetwork.Order.inspect(town, site));
    }
    private static int focus;
    private int age;

    private static Component text(String key, Object... args) {
        return Component.translatable("city.exile_command." + key, args);
    }

    public static void received(BuildNetwork.Works msg) {
        if (!TacticalView.active) return;
        if (!book.townId().equals(msg.townId()) || book.first() != msg.first() && msg.feedback() == BuildNetwork.Feedback.NONE) {
            expanded = selected = "";
            focus = 0;
            lostSelection = false;
            reveal = true;
        }
        book = msg;
        if (pendingErase != null && msg.rows().stream().noneMatch(r -> confirming(r.site()))) cancelErase();
        if (msg.townId().equals(inspectTown) && !inspecting.isEmpty()) {
            if (book.rows().stream().anyMatch(r -> inspecting.equals(r.site().key()))) {
                expanded = selected = inspecting;
                reveal = true;
                inspecting = "";
            } else if (msg.feedback() == BuildNetwork.Feedback.STALE) {
                inspecting = "";
            }
        }
        rebuild();
        if (!msg.note().isEmpty() || msg.feedback() != BuildNetwork.Feedback.NONE) {
            news = msg;
            reveal = true;
        }
    }

    private static void rebuild() {
        if (book.rows().stream().noneMatch(r -> r.site().key().equals(expanded))) expanded = "";
        if (!selected.isEmpty() && book.rows().stream().noneMatch(r -> r.site().key().equals(selected))) {
            selected = "";
            focus = 0;
            lostSelection = true;
        }
        List<Line> result = new ArrayList<>();
        for (Row r : book.rows()) {
            String key = r.site().key();
            if (key.equals(selected)) focus = result.size();
            result.add(new Line(r, null));
            if (key.equals(expanded)) for (var item : r.needs()) result.add(new Line(r, item));
        }
        lines = result;
        focus = Math.clamp(focus, 0, Math.max(0, lines.size() - 1));
    }

    static void end() {
        cancelErase();
        book = BuildNetwork.Works.NONE;
        lines = List.of();
        news = null;
        inspectTown = null;
        inspecting = "";
        expanded = selected = "";
        focus = 0;
        reveal = lostSelection = false;
    }

    private static void send(BuildNetwork.Order order) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(order);
    }
    static void ask() { send(BuildNetwork.Order.read(book, book.first())); }
    void tick() { if (++age % 160 == 0) ask(); }

    /** An outline's answer since the last call, as the line to toast; null when there is none. Opens nothing itself. */
    static Component takeNews() {
        BuildNetwork.Works n = news;
        news = null;
        if (n == null) return null;
        if (n.feedback() != BuildNetwork.Feedback.NONE) return text(n.feedback().name().toLowerCase(Locale.ROOT));
        Component kind = n.kind().isEmpty() ? Component.empty() : Component.translatable("commission.exile_command.kind." + n.kind());
        Component trade = n.trade().isEmpty() ? Component.translatable("commission.exile_command.for_town")
                : Component.translatable("commission.exile_command.for_trade", Component.translatable("exile_commons.trade." + n.trade()));
        return Component.translatable("commission.exile_command." + n.note(), kind, trade);
    }

    /** Whether the waiting answer put a building on the ground, so its bill is worth showing. */
    static boolean raised() {
        return news != null && news.note().equals("raised");
    }

    int rows() { return lines.size(); }
    int reveal(int scroll, TableWindow view) {
        if (!reveal) return scroll;
        reveal = false;
        return view.reveal(scroll, focus);
    }

    private void page(int dir) {
        int at = book.first() + dir * BuildNetwork.MAX_ROWS;
        if (at >= 0 && at < book.total()) send(BuildNetwork.Order.read(book, at));
    }

    void header(TownPage page, int x) {
        if (x < 56) page.build();
        else if (x < 145) page.builders();
        else if (x >= PAGE) page(x < PAGE + 25 ? -1 : 1);
        else ask();
    }

    void click(TownPage page, int at, int x) {
        if (at < 0 || at >= lines.size() || lines.get(at).need() != null) return;
        focus = at;
        var line = lines.get(at);
        Site site = line.work().site();
        selected = site.key();
        lostSelection = false;
        boolean confirm = confirming(site);
        cancelErase();
        if (x >= PRIORITY) {
            if (!book.mayPlan()) return;
            if (x < HOLD && site.mode() == BuildQueue.Mode.DRAFT) {
                var erase = BuildNetwork.Order.edit(book, site, BuildQueue.Change.ERASE_DRAFT);
                if (confirm) send(erase);
                else {
                    pendingErase = erase;
                    eraseUntil = net.minecraft.Util.getMillis() + 5000L;
                    reveal = true;
                }
                return;
            }
            BuildQueue.Change change = x >= HOLD ? BuildQueue.Change.TOGGLE : BuildQueue.Change.PRIORITY;
            if (change == BuildQueue.Change.TOGGLE || !site.mode().held())
                send(BuildNetwork.Order.edit(book, site, change));
        } else if (x >= LOCATION) {
            page.lookAt(Vec3.atCenterOf(site.origin()));
        } else {
            expanded = selected.equals(expanded) ? "" : selected;
            rebuild();
            reveal = true;
        }
    }

    boolean key(TownPage page, int key, int scroll, int visible) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT_BRACKET -> { page(-1); return true; }
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> { page(1); return true; }
            case GLFW.GLFW_KEY_B -> { page.builders(); return true; }
            case GLFW.GLFW_KEY_R -> { ask(); return true; }
        }
        if (lines.isEmpty()) return key == GLFW.GLFW_KEY_P || key == GLFW.GLFW_KEY_F || key == GLFW.GLFW_KEY_I;
        int step = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -visible;
            case GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            default -> 0;
        };
        if (step != 0) {
            cancelErase();
            focus = Math.clamp(focus + step, 0, lines.size() - 1);
            lostSelection = false;
            selected = lines.get(focus).work().site().key();
            reveal = true;
            return true;
        }
        int x = switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> 0;
            case GLFW.GLFW_KEY_F -> LOCATION;
            case GLFW.GLFW_KEY_I, GLFW.GLFW_KEY_X -> PRIORITY;
            case GLFW.GLFW_KEY_P -> HOLD;
            default -> -1;
        };
        if (x < 0) return false;
        // If a completed site vanished or a different page arrived, focus the row before changing its orders.
        if (focus < scroll || focus >= scroll + visible || x >= PRIORITY && lostSelection) {
            lostSelection = false;
            focus = Math.clamp(scroll, 0, lines.size() - 1);
            selected = lines.get(focus).work().site().key();
            reveal = true;
            return true;
        }
        int at = focus;
        while (at > 0 && lines.get(at).need() != null) at--;
        Site target = lines.get(at).work().site();
        if (key == GLFW.GLFW_KEY_X) {
            if (target.mode() != BuildQueue.Mode.DRAFT) return true;
            cancelErase(); // Holding X never confirms. Require a separate Enter or a click on the check mark.
        } else if (key == GLFW.GLFW_KEY_I && target.mode() == BuildQueue.Mode.DRAFT) return true;
        if (x == 0 && confirming(target)) x = PRIORITY;
        click(page, at, x);
        return true;
    }

    private static String state(Site s) {
        if (s.mode() == BuildQueue.Mode.DRAFT) return confirming(s) ? "erase" : "draft";
        if (s.mode() == BuildQueue.Mode.PAUSED) return "paused";
        if (s.phase() == BuildNetwork.Phase.UNAVAILABLE || s.phase() == BuildNetwork.Phase.UNLOADED)
            return s.phase().name().toLowerCase(Locale.ROOT);
        if (s.hands() == 0 && book.builders() == 0) {
            if (book.helpers() == 0) return "crew";
            if (s.mode() != BuildQueue.Mode.FIRST) return "call";
        }
        if (s.hands() == 0 && s.shortBy() > 0) return "supply";
        return s.phase().name().toLowerCase(Locale.ROOT);
    }

    private static void fit(GuiGraphics g, Font f, Component c, int x, int y, int w, int ink) {
        String s = c.getString();
        g.drawString(f, f.width(s) <= w ? s : f.plainSubstrByWidth(s, w - f.width("…")) + "…", x, y, ink);
    }

    void render(GuiGraphics g, Font f, int cx, int y, int w, int h, int scroll, int maxRows, int mouseX, int mouseY) {
        g.fill(cx, y, cx + w, y + h - 1, HEAD);
        int mx = mouseX - cx, my = mouseY - y;
        boolean inside = mx >= 0 && mx < w;
        fit(g, f, text("add"), cx + 3, y + 4, 51, GOLD);
        fit(g, f, text("builders", book.builders(), book.helpers()), cx + 59, y + 4, 81, book.builders() == 0 ? WARN : GOLD);
        fit(g, f, text("sites", book.total(), book.craftsfolk()), cx + 147, y + 4, 98, DIM);
        g.drawCenteredString(f, "‹", cx + PAGE + 11, y + 4, book.first() == 0 ? DIM : GOLD);
        g.drawCenteredString(f, "›", cx + PAGE + 36, y + 4, book.first() + book.rows().size() < book.total() ? GOLD : DIM);
        List<Component> tip = new ArrayList<>();
        if (inside && my >= 0 && my < h) {
            if (mx < 56) tip.add(text("build_help"));
            else if (mx < 145) {
                tip.add(text("party", book.builders(), book.helpers()));
                tip.add(text("volunteers"));
                tip.add(text("crew_help"));
            }
            else if (mx < PAGE) tip.add(text("refresh"));
            else tip.add(text("more", book.first() + Math.min(1, book.total()), book.first() + book.rows().size(), book.total()));
        }
        if (lines.isEmpty()) fit(g, f, Component.translatable(book.town() ? "works.exile_command.none"
                : "town_page.exile_command.no_town"), cx + 4, y + h + 4, w - 8, DIM);
        for (int i = scroll; i < Math.min(lines.size(), scroll + maxRows); i++) {
            var l = lines.get(i);
            int ry = y + h * (i - scroll + 1);
            boolean hover = inside && mouseY >= ry && mouseY < ry + h;
            if (hover || i == focus) g.fill(cx, ry, cx + w, ry + h - 1, FOCUS);
            else if (l.need() == null) g.fill(cx, ry, cx + w, ry + h - 1, WORK);
            if (l.need() == null) project(g, f, cx, ry, l.work(), mx, hover ? tip : null);
            else material(g, f, cx, ry, w, l.need(), hover ? tip : null);
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(f, tip, mouseX, mouseY);
    }

    private static void project(GuiGraphics g, Font f, int x, int y, Row r, int mx, List<Component> tip) {
        Site s = r.site();
        int ink = s.mode().held() ? DIM : s.mode() == BuildQueue.Mode.FIRST ? GOLD : TEXT;
        g.drawString(f, expanded.equals(s.key()) ? "−" : "+", x + 3, y + 4, ink);
        fit(g, f, name(r), x + 12, y + 4, 90, ink);
        String state = state(s);
        fit(g, f, text("phase." + state), x + 106, y + 4, 67, state.equals("erase") || state.equals("supply") || state.equals("crew") || state.equals("call") ? WARN : DIM);
        g.fill(x + 176, y + 12, x + 226, y + 14, HEAD);
        g.fill(x + 176, y + 12, x + 176 + r.done() / 2, y + 14, GOOD);
        g.drawCenteredString(f, s.hands() + " · " + r.done() + "%", x + 201, y + 2, ink);
        g.drawCenteredString(f, "◎", x + LOCATION + 10, y + 4, GOLD);
        boolean pause = s.mode().held(), draft = s.mode() == BuildQueue.Mode.DRAFT;
        if (book.mayPlan()) {
            String order = draft ? (confirming(s) ? "✔" : "×") : pause ? "·" : s.mode() == BuildQueue.Mode.FIRST ? "↑" : "–";
            g.drawCenteredString(f, order, x + PRIORITY + 10, y + 4, draft ? WARN : ink);
            g.drawCenteredString(f, pause ? "▶" : "⏸", x + HOLD + 10, y + 4, GOLD);
        }
        if (tip == null) return;
        tip.add(name(r).copy().append(" · " + s.origin().toShortString()));
        if (mx >= PRIORITY && !book.mayPlan()) tip.add(text("rank"));
        else if (mx >= HOLD) tip.add(text(draft ? "begin" : pause ? "resume" : "pause"));
        else if (draft && mx >= PRIORITY) tip.add(text(confirming(s) ? "erase_check" : "erase"));
        else if (mx >= PRIORITY) {
            tip.add(text(pause ? "resume_first" : s.mode() == BuildQueue.Mode.FIRST ? "unrush" : "rush"));
            if (!pause) tip.add(text("volunteers"));
        }
        else if (mx >= LOCATION) tip.add(text("fly"));
        else {
            tip.add(text("assigned", s.hands(), r.done(), s.shortBy()));
            if (state.equals("crew")) {
                tip.add(text("crew_help"));
                tip.add(text("hours"));
            }
            if (state.equals("call")) tip.add(text("volunteers"));
            if (s.skipped() > 0) tip.add(text("skipped", s.skipped()));
            if (s.omitted() > 0) tip.add(text("omitted", s.omitted()));
            tip.add(text("bill"));
            tip.add(text(!book.mayPlan() ? "rank" : draft ? "draft_keys" : "keys"));
        }
    }

    private static void material(GuiGraphics g, Font f, int x, int y, int w, BuildNetwork.Need n, List<Component> tip) {
        g.fill(x, y + 15, x + w, y + 16, LINE);
        ItemStack stack = stack(n.item());
        if (!stack.isEmpty()) DefenceIcons.small(g, stack, x + 9, y + 4);
        var title = stack.isEmpty() ? Component.literal(n.item()) : stack.getHoverName();
        boolean enough = n.have() >= n.need();
        fit(g, f, title, x + 22, y + 4, 129, enough ? DIM : TEXT);
        int mark = enough ? GOOD : n.makes() && book.craftsfolk() > 0 ? GOLD : BAD;
        fit(g, f, text("free", n.have(), n.need()), x + 155, y + 4, 118, mark);
        g.drawCenteredString(f, enough ? "✔" : n.makes() ? "+" : "!", x + 285, y + 4, mark);
        if (tip != null) {
            tip.add(title);
            tip.add(Component.translatable(enough ? "works.exile_command.covered" : !n.makes() ? "works.exile_command.bring"
                    : book.craftsfolk() > 0 ? "works.exile_command.made" : "works.exile_command.no_craftsfolk", n.need() - n.have()));
            tip.add(text("allocated"));
        }
    }

    /** A work's name: its commissioned kind, else its blueprint's. */
    private static Component name(BuildNetwork.Row r) {
        if (!r.kind().isEmpty()) return Component.translatable("commission.exile_command.kind." + r.kind());
        ResourceLocation rl = ResourceLocation.tryParse(r.blueprint());
        return rl == null ? Component.literal(r.blueprint())
                : Component.translatableWithFallback("blueprint." + rl.getNamespace() + "." + rl.getPath().replace('/', '.'),
                        rl.getPath().substring(rl.getPath().lastIndexOf('/') + 1).replace('_', ' '));
    }

    private static ItemStack stack(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl) ? new ItemStack(BuiltInRegistries.ITEM.get(rl)) : ItemStack.EMPTY;
    }
}
