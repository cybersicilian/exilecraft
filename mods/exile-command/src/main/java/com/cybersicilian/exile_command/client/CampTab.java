package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.net.CampNetwork;
import com.cybersicilian.exile_command.net.CampNetwork.Act;
import com.cybersicilian.exile_command.net.CampNetwork.Book;
import com.cybersicilian.exile_command.net.CampNetwork.Order;
import com.cybersicilian.exile_command.net.CampNetwork.Result;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.List;
import com.cybersicilian.exile_command.net.WorkDirectory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A live checklist on the town page. Every actionable row goes straight to the corresponding tool. */
public final class CampTab {
    private record Target(java.util.UUID town, CampRows kind, int entity, String name, int operation) {}
    private List<Target> targets = List.of();
    private final TableIntent<Target, Target> intent = new TableIntent<>(r -> r);
    private List<CampRows> actions = List.of();
    private CampRows entry(int index) { return index < actions.size() ? actions.get(index) : CampRows.PERSON; }

    private final TacticalScreen screen;
    private Book book = Book.EMPTY;
    private WorkDirectory.Roll survey;

    static boolean accepts(Book page, WorkDirectory.Roll roll) {
        return roll != null && page.result() != Result.DENIED && page.town().equals(roll.town())
                && page.revision() == roll.revision();
    }

    public static void reading(com.cybersicilian.exile_command.net.PostingNetwork.Reading msg) {
        if (Minecraft.getInstance().screen instanceof TacticalScreen t && t.townPage.posting.accept(msg) && msg.accepted()) {
            if (t.townPage.hiring()) {
                t.townPage.close();
                t.closeTools();
            }
            t.townPage.camp.ask();
            JobsTab.ask();
        }
    }

    public static void roll(WorkDirectory.Roll roll) {
        if (Minecraft.getInstance().screen instanceof TacticalScreen t) {
            var tab = t.townPage.camp;
            if (accepts(tab.book, roll)) {
                tab.survey = roll;
                var follow = t.townPage.posting.next(roll.town());
                if (follow != null) PacketDistributor.sendToServer(follow);
            }
        }
    }

    WorkDirectory.Roll survey() { return survey; }
    boolean authorized() { return received && book.result() != Result.DENIED; }
    private Order review;
    private int age, focus = -1;
    private boolean pending, received, keyboard;

    CampTab(TacticalScreen screen) { this.screen = screen; }

    static Component text(String key, Object... args) {
        return Component.translatable("screen.exile_command.camp." + key, args);
    }

    public static void received(Book message) {
        if (Minecraft.getInstance().screen instanceof TacticalScreen t) t.townPage.camp.update(message);
    }

    private Target target(int at) {
        var sett = book.settlement();
        var kind = entry(at);
        if (kind == CampRows.PERSON) {
            var r = book.people().get(at - actions.size());
            return new Target(book.town(), kind, r.entity(), r.name(), 0);
        }
        int operation = switch (kind) {
            case ARRIVALS -> sett.empty() ? 0 : sett.recruiting() ? 1 : 2;
            case INVITATION -> book.offer().ready() ? 0 : book.offer().left() == 0 ? 1 : 2;
            case GATHERING -> sett.scouting() ? 1 : 0;
            case CREW -> book.state().active() ? 1 : 0;
            case GROWTH -> book.state().directed() ? 1 : 0;
            case WOODLOT, PIT -> {
                var s = kind == CampRows.WOODLOT ? book.timber() : book.stone();
                yield s.allowed() ? s.source().ordinal() : -1;
            }
            case YARD -> camp() && book.yard().usable() == 0 && book.yard().planned() ? 0 : paintYard() ? 1 : 2;
            case SHOP, LODGE -> camp() ? 0 : 1;
            default -> 0;
        };
        return new Target(book.town(), kind, -1, "", operation);
    }

    Book latest() { return book; }
    boolean founding() { return received && book.result() != Result.DENIED && camp(); }
    boolean confirmingStart() { return reviewing(Act.PIONEER); }
    boolean waiting() { return pending; }

    void settle() {
        if (founding() && book.settlement().empty() && book.offer().space() && !pending) act(Act.PIONEER);
    }

    private void update(Book latest) {
        received = true;
        List<CampRows> next = CampRows.choose(latest.settlement().empty(), latest.settlement().pioneer(),
                latest.offer().left() > 0, latest.offer().ready());
        if (focus >= 0) {
            if (latest.result() == Result.DENIED || !book.town().equals(latest.town())) focus = -1;
            else if (focus < actions.size()) focus = next.indexOf(entry(focus));
            else {
                int i = focus - actions.size();
                var was = i < book.people().size() ? book.people().get(i) : null;
                focus = -1;
                if (was != null) for (int j = 0; j < latest.people().size(); j++) {
                    var person = latest.people().get(j);
                    if (person.entity() == was.entity() && person.name().equals(was.name())) {
                        if (focus >= 0) { focus = -1; break; }
                        focus = next.size() + j;
                    }
                }
            }
            if (focus < 0) cancel();
        }
        actions = next;
        book = latest;
        if (!accepts(latest, survey)) survey = null;
        targets = latest.result() == Result.DENIED ? List.of()
                : java.util.stream.IntStream.range(0, rows()).mapToObj(this::target).toList();
        if (latest.result() != Result.VIEW) pending = false;
        if (review != null && !review.equals(Order.from(latest, review.act()))) {
            review = null;
            screen.toast(text("stale"));
        }
        switch (latest.result()) {
            case SIGNED -> screen.toast(text("signed"));
            case STALE -> screen.toast(text("stale"));
            default -> { }
        }
    }

    void ask() {
        age = 0;
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(Order.ask());
    }

    void tick() {
        if (++age >= 40) ask();
    }

    boolean cancel() {
        boolean had = review != null;
        review = null;
        return had;
    }

    int rows() { return book.result() == Result.DENIED ? 1 : actions.size() + book.people().size(); }
    int focus() { return focus; }
    void clearFocus() { focus = -1; keyboard = false; cancel(); }

    void pointer() { keyboard = false; }

    private void readFocus() {
        if (book.result() == Result.DENIED || focus < 0 || focus >= rows()) return;
        Row r = row(focus);
        Minecraft.getInstance().getNarrator().sayNow(Component.empty().append(r.title).append(". ").append(r.state)
                .append(". ").append(r.action).append(". ").append(r.detail));
    }

    boolean key(int key, int first, int visible) {
        if (key == GLFW.GLFW_KEY_R) { ask(); return true; }
        int delta = switch (key) {
            case GLFW.GLFW_KEY_UP -> -1;
            case GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_PAGE_UP -> -visible;
            case GLFW.GLFW_KEY_PAGE_DOWN -> visible;
            default -> 0;
        };
        if (delta != 0) {
            cancel();
            keyboard = true;
            focus = Math.clamp(focus < first || focus >= first + visible ? first : focus + delta, 0, rows() - 1);
            readFocus();
            return true;
        }
        if (key != GLFW.GLFW_KEY_ENTER && key != GLFW.GLFW_KEY_KP_ENTER) return false;
        if (focus < first || focus >= first + visible || focus >= rows()) focus = first;
        else activate(focus);
        keyboard = true;
        if (screen.townPage.watchingCamp()) readFocus();
        return true;
    }

    private void act(Act act) {
        Order order = Order.from(book, act);
        if ((act == Act.INVITE || act == Act.AUTO || act == Act.PIONEER || act == Act.OPEN) && !order.equals(review)) {
            review = order;
            screen.toast(switch (act) {
                case PIONEER -> text("found_confirm");
                case OPEN -> text("open_confirm");
                case AUTO -> text("auto_confirm");
                default -> text(book.offer().builder() ? "post_first" : "pay", cost());
            });
            return;
        }
        cancel();
        if (Minecraft.getInstance().getConnection() == null) return;
        pending = true;
        PacketDistributor.sendToServer(order);
    }

    void click(int row) {
        if (row < 0 || row >= targets.size()) return;
        if (intent.accept(row, targets.get(row))) activate(row);
        else {
            cancel();
            screen.toast(TownInk.word("pick_again"));
        }
    }

    private void activate(int row) {
        if (row < 0 || row >= rows() || book.result() == Result.DENIED || pending) return;
        keyboard = false;
        if (focus != row) cancel();
        focus = row;
        if (entry(row) == CampRows.ARRIVALS) {
            if (book.settlement().empty() && !book.offer().space()) screen.toast(text("landing"));
            else act(book.settlement().empty() ? Act.PIONEER : book.settlement().recruiting() ? Act.CLOSE : Act.OPEN);
            return;
        }
        if (entry(row) == CampRows.GATHERING) {
            act(book.settlement().scouting() ? Act.STAY : Act.SCOUT);
            return;
        }
        switch (entry(row)) {
            case INVITATION -> {
                if (book.offer().ready()) act(Act.INVITE);
                else if (book.offer().left() == 0) screen.stamps.forRoom("bunkroom");
                else screen.toast(invitation());
            }
            case WOODLOT, PIT -> {
                boolean trees = entry(row) == CampRows.WOODLOT;
                var supply = trees ? book.timber() : book.stone();
                if (!supply.allowed()) screen.townPage.staff(trees ? "woodcutter" : "miner");
                else if (supply.source() == CampNetwork.Source.PAUSED || supply.source() == CampNetwork.Source.SEARCH)
                    screen.townPage.zones();
                else screen.districts.forJob(trees ? DistrictKind.WOODLOT : DistrictKind.MINE);
            }
            case YARD -> {
                if (camp() && book.yard().usable() == 0 && book.yard().planned()) screen.townPage.zones();
                else if (paintYard()) screen.districts.forJob(DistrictKind.STOCKPILE);
                else if (book.yard().visible()) screen.townPage.lookAt(BlockPos.of(book.yard().at()).getCenter());
                else screen.toast(text(book.yard().usable() == 0 ? "yard_repair" : "hidden"));
            }
            case LODGE -> screen.stamps.forPlan(camp() ? "camp_lodge" : "crew_lodge");
            case FIELD -> screen.districts.forJob(DistrictKind.FIELD);
            case CROFT -> screen.stamps.forPlan("croft");
            case WORKS -> screen.townPage.toggleWorks();
            case BUILDERS -> screen.townPage.staff("builder");
            case WATCH -> screen.townPage.staff("guard");
            case SHOP -> screen.stamps.forPlan(camp() ? "wrights_shed" : "builders_shed");
            case CREW -> act(book.state().active() ? Act.REST : Act.START);
            case GROWTH -> act(book.state().directed() ? Act.AUTO : Act.DIRECT);
            case PERSON -> {
                int entity = book.people().get(row - actions.size()).entity();
                var found = screen.inSight.stream().filter(e -> e.getId() == entity).findFirst();
                if (found.isPresent()) screen.townPage.lookAt(found.get().position());
                else screen.toast(text("hidden"));
            }
        }
    }

    private static Component item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key != null && BuiltInRegistries.ITEM.containsKey(key))
            return new ItemStack(BuiltInRegistries.ITEM.get(key)).getHoverName();
        return Component.literal(id);
    }

    private Component cost() {
        return text("cost", item(book.offer().food()));
    }

    private Component terms() {
        var offer = book.offer();
        return text(offer.builder() ? "first_cost" : "cost_tip", cost(), BlockPos.of(offer.bed()).toShortString(), offer.beds());
    }

    private Component invitation() {
        var offer = book.offer();
        if (offer.left() == 0) return text("full");
        if (!offer.space()) return text("landing");
        if (offer.beds() == 0) return text("cot");
        if (offer.food().isEmpty()) return text("food");
        return cost();
    }

    record Row(Item icon, Component title, Component state, Component action, Component detail, boolean warn) {}

    private Component shortage(boolean timber, Component fallback) {
        var lack = book.lacking().stream().filter(l -> l.timber() == timber).findFirst();
        return lack.<Component>map(l -> text("short", l.count(), item(l.item()))).orElse(fallback);
    }

    private Component bill(boolean timber, Component end) {
        var out = Component.empty();
        for (var need : book.lacking()) if (need.timber() == timber)
            out.append(text("short", need.count(), item(need.item()))).append("\n");
        return out.append(end);
    }

    private boolean camp() { return book.settlement().empty() || book.settlement().pioneer(); }

    private static String guide(CampNetwork.Next next) {
        return "next." + next.name().toLowerCase(java.util.Locale.ROOT);
    }

    private Row district(boolean trees) {
        var stock = trees ? book.timber() : book.stone();
        Component title = text(trees ? "woodlot" : "pit");
        if (camp() && book.yard().usable() == 0 && book.yard().canAdd() && stock.allowed()
                && stock.areas() > 0 && stock.source() == CampNetwork.Source.NO_SPACE) {
            return new Row(trees ? Items.OAK_LOG : Items.COBBLESTONE, title, text("marked_count", stock.areas()),
                    text("draw"), text("yard_pending_tip"), false);
        }
        String status = !stock.allowed() ? "stopped" : stock.areas() == 0 ? "paint"
                : stock.source() == CampNetwork.Source.PAUSED ? "paused"
                : stock.source() == CampNetwork.Source.SEARCH ? "seeking"
                : stock.source() == CampNetwork.Source.NO_SPACE ? "store"
                : !stock.tool() && !camp() ? trees ? "axe" : "pick"
                : stock.source() == CampNetwork.Source.NO_TARGET ? trees ? "trees" : "exhausted" : "held";
        Component state = text(status, stock.have(), stock.missing());
        if (trees && status.equals("held")) state = shortage(true, state);
        if (status.equals("exhausted") && stock.missing() > 0) state = text("widen", stock.missing());
        Component detail = text(trees ? "wood_tip" : "pit_tip", stock.areas(), stock.have(), stock.missing());
        var next = book.settlement().next();
        boolean awaiting = !trees ? next == CampNetwork.Next.EDGE || next == CampNetwork.Next.HAMMER
                : next == CampNetwork.Next.TWIGS || next == CampNetwork.Next.FIBRE || next == CampNetwork.Next.GRAIN;
        boolean zones = status.equals("paused") || status.equals("seeking");
        if (zones) {
            detail = Component.empty().append(text(status + "_tip")).append("\n").append(detail);
        } else if (awaiting && stock.allowed() && stock.areas() > 0 && !status.equals("store")) {
            state = text(guide(next));
            detail = Component.empty().append(text(guide(next) + "_tip")).append("\n").append(detail);
        } else if (status.equals("trees") || status.equals("exhausted"))
            detail = Component.empty().append(text(trees ? "wood_check" : "pit_check")).append("\n").append(detail);
        var symbol = status.equals("seeking") ? Items.COMPASS : trees ? Items.OAK_LOG : Items.COBBLESTONE;
        return new Row(symbol, title, state, text(zones ? "zones" : stock.allowed() ? "draw" : "jobs"),
                trees ? bill(true, detail) : detail, !status.equals("seeking") && (!status.equals("held") || stock.missing() > 0));
    }

    private boolean paintYard() {
        return !book.yard().marked() && book.yard().canAdd()
                && (book.settlement().empty() || book.state().directed() && book.state().active());
    }

    private Row yard() {
        var yard = book.yard();
        if (camp() && yard.usable() == 0 && yard.canAdd()) {
            if (yard.planned()) {
                var lots = DistrictTray.book().stream()
                        .filter(d -> d.kind() == DistrictKind.STOCKPILE && book.town().equals(DistrictTray.town())).toList();
                if (!lots.isEmpty()) {
                    if (lots.stream().allMatch(d -> d.view().priority() == 0))
                        return new Row(Items.REDSTONE_TORCH, text("yard"), text("yard_paused"), text("zones"), text("yard_resume"), true);
                    if (lots.stream().noneMatch(d -> d.view().priority() != 0 && d.fitsYard()))
                        return new Row(Items.LEAD, text("yard"), text("yard_small"), text("zones"), text("yard_pending_tip"), true);
                }
                String key = book.settlement().empty() ? "yard_ready" : !book.state().active() ? "resting" : "yard_pending";
                return new Row(Items.LEAD, text("yard"), text(key), text("zones"), text("yard_pending_tip"), false);
            }
            if (paintYard()) return new Row(Items.LEAD, text("yard"), text("yard_space"), text("draw"),
                    text("yard_draw"), true);
        }
        String action = paintYard() ? "draw" : yard.visible() ? "find" : yard.usable() == 0 ? "needs" : "hidden";
        String detail = paintYard() ? "yard_draw" : yard.usable() > 0 ? "yard_tip"
                : yard.canAdd() ? "yard_wait" : "yard_repair";
        var state = text(yard.usable() == 0 ? "yard_absent" : yard.marked() ? "yard_preferred" : "yard_count", yard.usable());
        return new Row(Items.LEAD, text("yard"), state, text(action), text(detail), yard.usable() == 0);
    }

    private Row row(int index) {
        var s = book.state();
        var offer = book.offer();
        if (entry(index) == CampRows.ARRIVALS) {
            var order = book.settlement();
            if (order.empty()) return new Row(Items.CAMPFIRE, text("pioneer"), text(offer.space() ? "no_kit" : "landing"),
                    text(reviewing(Act.PIONEER) ? "confirm" : "found"), text("pioneer_tip"), !offer.space());
            var next = order.next();
            var icon = switch (next) {
                case EDGE, KNIFE -> Items.FLINT;
                case HAMMER -> Items.COBBLESTONE;
                case TWIGS -> Items.STICK;
                case FIBRE -> Items.SHORT_GRASS;
                case GRAIN -> Items.WHEAT_SEEDS;
                case PICK -> Items.STONE_PICKAXE;
                case AXE -> Items.STONE_AXE;
                case KAMA -> Items.STONE_HOE;
                case BAKE -> Items.BREAD;
                default -> Items.PLAYER_HEAD;
            };
            var detail = Component.empty();
            if (next != CampNetwork.Next.READY) detail.append(text(guide(next) + "_tip")).append("\n");
            detail.append(text("food_count", order.food())).append("\n").append(text("settlers_tip"));
            return new Row(icon, text("arrivals", order.residents()),
                    !s.active() ? text("resting") : !order.recruiting() ? text("on_hold")
                            : next == CampNetwork.Next.READY ? text("food_count", order.food()) : text(guide(next)),
                    text(order.recruiting() ? "pause" : reviewing(Act.OPEN) ? "confirm" : "resume"), detail, false);
        }
        if (entry(index) == CampRows.GATHERING) {
            boolean search = book.settlement().scouting();
            return new Row(Items.COMPASS, text("scout"), text(search ? "searching" : "marked"),
                    text(search ? "restrict" : "expand"), text("scout_tip"), false);
        }
        return switch (entry(index)) {
            case INVITATION -> new Row(Items.BREAD, text("invite", offer.left()), invitation(),
                    text(offer.left() == 0 ? "house" : !offer.ready() ? "needs" : reviewing(Act.INVITE) ? "confirm" : "invite_action"),
                    offer.ready() ? terms()
                            : text(offer.left() == 0 ? "full_tip" : "invite_tip"), !offer.ready() && offer.left() > 0);
            case WOODLOT -> district(true);
            case PIT -> district(false);
            case YARD -> yard();
            case LODGE -> lodge();
            case FIELD -> {
                long plots = book.town().equals(DistrictTray.town()) ? DistrictTray.book().stream()
                        .filter(d -> d.kind() == DistrictKind.FIELD).mapToLong(d -> d.cells().size()).sum() : 0;
                yield new Row(Items.WHEAT_SEEDS, Component.translatable(DistrictTray.kindKey(DistrictKind.FIELD)),
                        text(plots > 0 ? "field_count" : "paint", plots), text("draw"), text("field_tip"), false);
            }
            case CROFT -> new Row(Items.COMPOSTER, Component.translatable("blueprint.exile_command.stamp.croft"),
                    text("farmhouse"), text("build"), Component.translatable("blueprint.exile_command.stamp.croft.purpose"), false);
            case WORKS -> new Row(Items.SCAFFOLDING, text("works"), shortage(false, text("bills")), text("inspect"),
                    bill(false, text("works_tip")), book.lacking().stream().anyMatch(lack -> !lack.timber()));
            case BUILDERS -> new Row(Items.BOOK, text("staff"), text("builders", s.builders(), s.posts()), text("jobs"),
                    text(s.survey() ? "staff_tip" : "survey_tip"), s.builders() < s.posts() || !s.survey());
            case SHOP -> shop();
            case CREW -> new Row(Items.CAMPFIRE, text("crew"), text(s.active() ? "working" : "resting"),
                    text(s.active() ? "recall" : "start"), text("crew_tip"), !s.active());
            case GROWTH -> new Row(Items.FILLED_MAP, text("growth"), text(s.directed() ? "direct" : "auto"),
                    text(!s.directed() ? "direct_action" : reviewing(Act.AUTO) ? "confirm" : "auto_action"), text("plan_tip"), false);
            case WATCH -> {
                var watch = book.watch();
                boolean shortWatch = watch.guards() < watch.target();
                yield new Row(Items.SHIELD, text("watch"), text("watch_count", watch.guards(), watch.target()),
                        text("jobs"), text(shortWatch && watch.reserved() > 0 ? "watch_short" : "watch_tip", watch.reserved()),
                        shortWatch);
            }
            case PERSON -> person(index - actions.size());
            case ARRIVALS, GATHERING -> throw new IllegalStateException();
        };
    }

    private Row lodge() {
        return new Row(Items.WHITE_BED, camp()
                ? Component.translatable("blueprint.exile_command.stamp.camp_lodge") : text("lodge"), text("beds"), text("build"),
                text(camp() ? "shelter_tip" : "lodge_tip"), false);
    }

    private Row shop() {
        return new Row(Items.CRAFTING_TABLE, text(camp() ? "joiner" : "shed"), text("workrooms", book.state().rooms()),
                text("build"), text(camp() ? "joiner_tip" : "shed_tip"), false);
    }

    private boolean reviewing(Act act) { return review != null && review.act() == act; }

    int visibleResident(int entity) {
        if (entity >= 0) for (int i = 0; i < book.people().size(); i++)
            if (book.people().get(i).entity() == entity) return i;
        return -1;
    }

    Row person(int index) {
        var r = book.people().get(index);
        var label = r.name().isEmpty() ? text("person", index + 1) : Component.literal(r.name());
        var job = r.trade().isEmpty() ? text("hand") : SupplyTable.label(r.trade());
        var task = Component.translatable(r.task().activityKey(r.duty()));
        var status = text("assignment", job, task);
        var icon = Task.DAY_HIRE.equals(r.duty()) ? Items.CLOCK : r.housed() ? Items.WHITE_BED : Items.CAMPFIRE;
        return new Row(icon, label, status, text(r.entity() < 0 ? "hidden" : "find"),
                text(r.housed() ? "housed" : "camping", label, status), false);
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int h, int first, int count, int mx, int my) {
        var grid = new CampTable(w);
        int over = mx >= x && mx < x + w && my >= y + h ? first + (my - y - h) / h : -1;
        intent.paint(targets, first, count, over, mx, my);
        grid.head(g, font, x, y, h, first, count, rows(), pending);
        if (book.result() == Result.DENIED) {
            TownInk.label(g, font, text(received ? "denied" : "loading").getString(), x + 3, y + h + 4, w - 6, TownInk.WARN);
            return;
        }
        List<Component> tip = new ArrayList<>();
        for (int i = 0; i < count && first + i < rows(); i++) {
            int at = first + i, top = y + (i + 1) * h;
            Row row = row(at);
            boolean hover = mx >= x && mx < x + w && my >= top && my < top + h;
            boolean primary = book.settlement().empty() && entry(at) == CampRows.ARRIVALS && book.offer().space();
            grid.line(g, font, x, top, h, at, entry(at), row, hover, focus == at,
                    primary, review != null && focus == at, pending);
            if (keyboard ? focus == at : hover) {
                tip.add(row.title);
                tip.add(row.state);
                tip.add(row.detail);
                tip.add(row.action);
            }
        }
        if (!tip.isEmpty()) {
            var lines = new ArrayList<net.minecraft.util.FormattedCharSequence>();
            for (var line : tip) lines.addAll(font.split(line, Math.min(228, screen.width - 26)));
            g.renderTooltip(font, lines, keyboard ? x + w - 8 : mx, keyboard ? y + (focus - first + 1) * h : my);
        }
    }
}
