package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.BuildNetwork.Row;
import com.cybersicilian.exile_command.net.BuildNetwork.Site;
import com.cybersicilian.exile_command.net.BuildNetwork.Delivery;
import com.cybersicilian.exile_command.role.growth.MaterialDelivery;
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
    private static final int HEAD = TownInk.HEAD, LINE = TownInk.RULE, WORK = TownInk.BG, FOCUS = TownInk.SELECT,
            TEXT = TownInk.INK, GOLD = TownInk.GOLD, DIM = TownInk.DIM, WARN = TownInk.WARN, GOOD = TownInk.GREEN, BAD = 0xFFFF8272;
    private int location = 232, priority = 254, hold = 276, pageStart = 248;

    void size(int w) {
        location = w - 66;
        priority = w - 44;
        hold = w - 22;
        pageStart = w - 50;
    }
    private record Line(Row work, BuildNetwork.Need need) {}
    private static BuildNetwork.Works book = BuildNetwork.Works.NONE, news;
    private static List<Line> lines = List.of();
    private static String expanded = "", selected = "";
    private static boolean reveal, lostSelection;
    private static String inspecting = "";
    private static BuildNetwork.Order pendingErase;
    private static long eraseUntil;
    private static final int GIVE = 226;
    private static Delivery pendingGift;
    private static long giftUntil;
    private static boolean enterHeld;

    static void released(int key) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) enterHeld = false;
    }

    private static Delivery offer(Line line) {
        if (line.need() == null) return null;
        return MaterialDelivery.quote(Minecraft.getInstance().player, book, line.work().site(), line.need()).orElse(null);
    }

    private static boolean reviewing(Delivery gift) {
        return gift != null && net.minecraft.Util.getMillis() < giftUntil && gift.equals(pendingGift);
    }

    private static void give(TownPage page, Line line, boolean confirm) {
        Delivery gift = offer(line);
        boolean reviewed = reviewing(gift);
        cancelErase();
        if (gift == null) return;
        var mc = Minecraft.getInstance();
        if (reviewed && confirm) {
            if (mc.getConnection() != null) PacketDistributor.sendToServer(gift);
            return;
        }
        pendingGift = gift;
        giftUntil = net.minecraft.Util.getMillis() + 6500L;
        Component notice = text("gift", gift.quantity(), stack(line.need().item()).getHoverName());
        page.notice(notice);
        mc.getNarrator().sayNow(notice);
    }

    static boolean cancelErase() {
        boolean active = pendingErase != null && net.minecraft.Util.getMillis() < eraseUntil;
        active |= pendingGift != null && net.minecraft.Util.getMillis() < giftUntil;
        pendingErase = null;
        pendingGift = null;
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
        String previous = focus >= 0 && focus < lines.size() && lines.get(focus).need() != null
                && lines.get(focus).work().site().key().equals(selected) ? lines.get(focus).need().item() : "";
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
        if (!previous.isEmpty()) {
            for (int i = 0; i < lines.size(); i++) {
                var row = lines.get(i);
                if (row.need() != null && row.work().site().key().equals(selected) && previous.equals(row.need().item())) {
                    focus = i;
                    break;
                }
            }
        }
        if (pendingGift != null && (lines.isEmpty() || !reviewing(offer(lines.get(focus))))) cancelErase();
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
        enterHeld = false;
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
        cancelErase();
        int at = book.first() + dir * BuildNetwork.MAX_ROWS;
        if (at >= 0 && at < book.total()) send(BuildNetwork.Order.read(book, at));
    }

    void header(TownPage page, int x) {
        cancelErase();
        if (x < 56) page.build();
        else if (x < 145) page.builders();
        else if (x >= pageStart) page(x < pageStart + 25 ? -1 : 1);
        else ask();
    }

    void click(TownPage page, int at, int x) {
        if (at < 0 || at >= lines.size()) return;
        focus = at;
        var line = lines.get(at);
        Site site = line.work().site();
        selected = site.key();
        lostSelection = false;
        if (line.need() != null) {
            give(page, line, x >= GIVE);
            return;
        }
        boolean confirm = confirming(site);
        cancelErase();
        if (x >= priority) {
            if (!book.mayPlan()) return;
            if (x < hold && site.mode() == BuildQueue.Mode.DRAFT) {
                var erase = BuildNetwork.Order.edit(book, site, BuildQueue.Change.ERASE_DRAFT);
                if (confirm) send(erase);
                else {
                    pendingErase = erase;
                    eraseUntil = net.minecraft.Util.getMillis() + 5000L;
                    reveal = true;
                }
                return;
            }
            BuildQueue.Change change = x >= hold ? BuildQueue.Change.TOGGLE : BuildQueue.Change.PRIORITY;
            if (change == BuildQueue.Change.TOGGLE || !site.mode().held())
                send(BuildNetwork.Order.edit(book, site, change));
        } else if (x >= location) {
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
            readMaterial(lines.get(focus));
            return true;
        }
        int x = switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> 0;
            case GLFW.GLFW_KEY_F -> location;
            case GLFW.GLFW_KEY_I, GLFW.GLFW_KEY_X -> priority;
            case GLFW.GLFW_KEY_P -> hold;
            default -> -1;
        };
        if (x < 0) return false;
        if (x == 0) {
            if (enterHeld) return true;
            enterHeld = true;
        }
        // If a completed site vanished or a different page arrived, focus the row before changing its orders.
        if (focus < scroll || focus >= scroll + visible || x >= priority && lostSelection) {
            lostSelection = false;
            focus = Math.clamp(scroll, 0, lines.size() - 1);
            selected = lines.get(focus).work().site().key();
            reveal = true;
            return true;
        }
        int at = focus;
        if (x == 0 && lines.get(at).need() != null) {
            click(page, at, GIVE);
            return true;
        }
        while (at > 0 && lines.get(at).need() != null) at--;
        Site target = lines.get(at).work().site();
        if (key == GLFW.GLFW_KEY_X) {
            if (target.mode() != BuildQueue.Mode.DRAFT) return true;
            cancelErase(); // Holding X never confirms. Require a separate Enter or a click on the check mark.
        } else if (key == GLFW.GLFW_KEY_I && target.mode() == BuildQueue.Mode.DRAFT) return true;
        if (x == 0 && confirming(target)) x = priority;
        click(page, at, x);
        return true;
    }

    private static String state(Site s) {
        if (s.mode() == BuildQueue.Mode.DRAFT) return confirming(s) ? "erase" : "draft";
        if (s.mode() == BuildQueue.Mode.PAUSED) return "paused";
        if (s.phase() == BuildNetwork.Phase.UNAVAILABLE || s.phase() == BuildNetwork.Phase.UNLOADED)
            return s.phase().name().toLowerCase(Locale.ROOT);
        if (s.hands() == 0 && book.builders() + book.crew() == 0) {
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
        size(w);
        g.fill(cx, y, cx + w, y + h - 1, HEAD);
        int mx = mouseX - cx, my = mouseY - y;
        boolean inside = mx >= 0 && mx < w;
        TownInk.icon(g, net.minecraft.world.item.Items.BRICKS, cx + 9, y + 9);
        fit(g, f, TownInk.word("build"), cx + 18, y + 5, 37, GOLD);
        fit(g, f, text("builders", book.builders() + book.crew(), book.helpers()), cx + 59, y + 4, 81,
                book.builders() + book.crew() == 0 ? WARN : GOLD);
        fit(g, f, TownInk.word("queue", book.total(), book.completed()), cx + 147, y + 5, pageStart - 150, DIM);
        if (book.first() > 0) g.drawCenteredString(f, "‹", cx + pageStart + 11, y + 4, GOLD);
        if (book.first() + book.rows().size() < book.total()) g.drawCenteredString(f, "›", cx + pageStart + 36, y + 4, GOLD);
        List<Component> tip = new ArrayList<>();
        if (inside && my >= 0 && my < h) {
            if (mx < 56) tip.add(text("build_help"));
            else if (mx < 145) {
                tip.add(text("party", book.builders(), book.crew(), book.helpers()));
                tip.add(text("volunteers"));
                tip.add(text("crew_help"));
            }
            else if (mx < pageStart) tip.add(text("refresh"));
            else tip.add(text("more", book.first() + Math.min(1, book.total()), book.first() + book.rows().size(), book.total()));
        }
        if (lines.isEmpty()) {
            boolean finished = book.town() && book.completed() > 0;
            Component note = finished ? TownInk.word("finished", book.completed())
                    : Component.translatable(book.town() ? "works.exile_command.none" : "town_page.exile_command.no_town");
            if (finished) TownInk.icon(g, net.minecraft.world.item.Items.BELL, cx + 10, y + h + 9);
            fit(g, f, note, cx + (finished ? 21 : 4), y + h + 5, w - 25, finished ? GOOD : DIM);
        }
        for (int i = scroll; i < Math.min(lines.size(), scroll + maxRows); i++) {
            var l = lines.get(i);
            int ry = y + h * (i - scroll + 1);
            boolean hover = inside && mouseY >= ry && mouseY < ry + h;
            TownInk.row(g, cx, ry, w, h - 1, i, hover, i == focus);
            if (l.need() == null) project(g, f, cx, ry, l.work(), mx, hover ? tip : null);
            else material(g, f, cx, ry, w, l, hover ? tip : null);
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(f, tip, mouseX, mouseY);
    }

    private void project(GuiGraphics g, Font f, int x, int y, Row r, int mx, List<Component> tip) {
        Site s = r.site();
        int ink = s.mode().held() ? DIM : s.mode() == BuildQueue.Mode.FIRST ? GOLD : TEXT;
        int progress = location - 45, phase = 110 + (location - 232) / 3;
        g.drawString(f, expanded.equals(s.key()) ? "−" : "+", x + 4, y + 5, ink);
        String id = s.key().startsWith("s") ? s.key().substring(1) : s.key();
        TownInk.label(g, f, id, x + 14, y + 5, 16, GOLD);
        fit(g, f, name(r), x + 31, y + 5, phase - 33, ink);
        String state = state(s);
        var shortfall = r.needs().stream().filter(n -> n.have() < n.need()).findFirst().orElse(null);
        if (!s.mode().held() && shortfall != null && !state.equals("crew") && !state.equals("call")) {
            var item = stack(shortfall.item());
            if (!item.isEmpty()) TownInk.icon(g, item.getItem(), x + phase + 7, y + 9);
            String count = "−" + (shortfall.need() - shortfall.have());
            if (progress - phase > 83) count += " " + item.getHoverName().getString();
            TownInk.label(g, f, count, x + phase + 16, y + 5, progress - phase - 18, WARN);
        } else {
            fit(g, f, text("phase." + state), x + phase, y + 5, progress - phase - 2,
                    state.equals("erase") || state.equals("crew") || state.equals("call") ? WARN : DIM);
        }
        g.drawCenteredString(f, r.done() + "%", x + progress + 22, y + 2, ink);
        TownInk.meter(g, x + progress + 4, y + 13, 36, r.done(), s.mode().held() ? DIM : GOOD);
        TownInk.target(g, x + location + 10, y + 8, GOLD);
        boolean pause = s.mode().held(), draft = s.mode() == BuildQueue.Mode.DRAFT;
        if (book.mayPlan()) {
            if (draft) g.drawCenteredString(f, confirming(s) ? "✔" : "×", x + priority + 10, y + 5, WARN);
            else if (!pause) {
                int c = s.mode() == BuildQueue.Mode.FIRST ? GOLD : DIM;
                int a = x + priority + 7;
                g.fill(a, y + 4, a + 1, y + 14, c);
                if (s.mode() == BuildQueue.Mode.FIRST) g.fill(a + 1, y + 4, a + 8, y + 10, c);
                else g.renderOutline(a, y + 4, 8, 6, c);
            }
            if (pause) {
                for (int i = 0; i < 5; i++) g.fill(x + hold + 8 + i, y + 4 + i, x + hold + 9 + i, y + 13 - i, GOLD);
            } else {
                g.fill(x + hold + 7, y + 5, x + hold + 9, y + 13, GOLD);
                g.fill(x + hold + 11, y + 5, x + hold + 13, y + 13, GOLD);
            }
        }
        if (tip == null) return;
        tip.add(name(r).copy().append(" · " + s.origin().toShortString()));
        tip.add(TownInk.word("site_state", text("phase." + state), s.hands(), r.done()));
        if (shortfall != null) tip.add(TownInk.word("missing", shortfall.need() - shortfall.have(),
                stack(shortfall.item()).getHoverName()));
        if (mx >= priority && !book.mayPlan()) tip.add(text("rank"));
        else if (mx >= hold) tip.add(text(draft ? "begin" : pause ? "resume" : "pause"));
        else if (draft && mx >= priority) tip.add(text(confirming(s) ? "erase_check" : "erase"));
        else if (mx >= priority) {
            tip.add(text(pause ? "resume_first" : s.mode() == BuildQueue.Mode.FIRST ? "unrush" : "rush"));
            if (!pause) tip.add(text("volunteers"));
        }
        else if (mx >= location) tip.add(text("fly"));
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

    private static void readMaterial(Line line) {
        var need = line.need();
        if (need == null) return;
        var announcement = Component.empty().append(stack(need.item()).getHoverName()).append(". ")
                .append(text("free", need.have(), need.need()));
        var detail = new ArrayList<Component>();
        batch(need, detail);
        for (var part : detail) announcement.append(". ").append(part);
        Minecraft.getInstance().getNarrator().sayNow(announcement);
    }

    private static void batch(BuildNetwork.Need need, List<Component> tip) {
        if (!need.makes() || need.have() >= need.need()) return;
        for (var batch : book.batches()) {
            if (!batch.product().equals(need.item())) continue;
            tip.add(text("batch", batch.gives()));
            for (var part : batch.parts()) {
                var input = stack(part.item());
                var title = input.isEmpty() ? Component.literal(part.item()) : input.getHoverName();
                tip.add(text(part.makes() ? "make_part" : "part", title, part.have(), part.need()));
            }
            return;
        }
    }

    private static void material(GuiGraphics g, Font f, int x, int y, int w, Line line, List<Component> tip) {
        BuildNetwork.Need n = line.need();
        Delivery gift = offer(line);
        g.fill(x, y + 15, x + w, y + 16, LINE);
        ItemStack stack = stack(n.item());
        if (!stack.isEmpty()) DefenceIcons.small(g, stack, x + 9, y + 4);
        var title = stack.isEmpty() ? Component.literal(n.item()) : stack.getHoverName();
        boolean enough = n.have() >= n.need();
        fit(g, f, title, x + 22, y + 4, 129, enough ? DIM : TEXT);
        int mark = enough ? GOOD : n.makes() && (book.crewCrafts() || book.craftsfolk() > 0) ? GOLD : BAD;
        if (gift != null) {
            fit(g, f, Component.literal(n.have() + " / " + n.need()), x + 155, y + 4, GIVE - 158, mark);
            boolean confirm = reviewing(gift);
            g.fill(x + GIVE, y + 1, x + w - 2, y + 15, HEAD);
            fit(g, f, text(confirm ? "give_check" : "give", gift.quantity()), x + GIVE + 3, y + 4,
                    w - GIVE - 7, confirm ? WARN : GOLD);
        } else {
            fit(g, f, text("free", n.have(), n.need()), x + 155, y + 4, 118, mark);
            g.drawCenteredString(f, enough ? "✔" : n.makes() ? "+" : "!", x + 285, y + 4, mark);
        }
        if (tip != null) {
            tip.add(title);
            tip.add(Component.translatable(enough ? "works.exile_command.covered" : !n.makes() ? "works.exile_command.bring"
                    : book.crewCrafts() ? "works.exile_command.crew_craft" : book.craftsfolk() > 0
                    ? "works.exile_command.made" : "works.exile_command.no_craftsfolk", n.need() - n.have()));
            if (gift != null) {
                tip.add(text("gift", gift.quantity(), title));
                tip.add(text("give_tip"));
            }
            batch(n, tip);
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
