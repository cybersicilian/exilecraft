package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.client.TownPage.Tab;
import com.cybersicilian.exile_command.client.TownPlan.Choice;
import com.cybersicilian.exile_command.net.CampNetwork;
import com.cybersicilian.exile_command.net.TownView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import static com.cybersicilian.exile_command.client.TownPlan.*;
import static com.cybersicilian.exile_command.client.TownPlanPanel.text;

/** Quick access for a charter-holder. All changes still go through the normal tool or Camp action. */
final class TownGround {
    private final TacticalScreen screen;
    private Choice brush;
    private Signature shown;
    private TownPlanLayout drawn;
    private UUID seen;
    private Choice advice;

    private final CharterRail rail;
    TownGround(TacticalScreen screen) { this.screen = screen; rail = new CharterRail(screen); }
    boolean desk() { return screen.planning && camp().authorized() && camp().survey() != null; }
    void plans() { rail.showPlans(); }
    int mapWidth() { return desk() && showing() ? rail.frame().map() : screen.width; }
    boolean showDistricts() { return !desk() || rail.zones(); }
    int focus() { return desk() && idle() && rail.zones() ? rail.district() : -1; }
    void reserve(MapCaptions labels) { rail.reserve(labels); }
    private CampTab camp() { return screen.townPage.camp; }

    boolean showing() {
        return screen.planning && !screen.townPage.open && (desk() || camp().founding())
                && (brush != null || !screen.stamps.open && !screen.districts.open);
    }
    boolean idle() { return showing() && brush == null; }
    boolean painting() { return brush != null && brush.area != null; }
    boolean building() { return brush != null && !brush.plan.isEmpty(); }
    boolean active() { return brush != null; }
    void clear() { rail.forget(); brush = null; shown = null; drawn = null; advice = null; }

    private TownPlanLayout layout() { return new TownPlanLayout(screen.width, screen.height); }
    boolean contains(double x, double y) {
        return showing() && (desk() ? rail.frame().owns(x, y) || rail.fitButton(x,y) || rail.layerButton(x,y) || rail.returnButton(x,y)
                || rail.turnAt(x,y) || rail.previewContains(x,y) : layout().within(x, y));
    }
    boolean reading() { return desk() && showing(); }
    int toolY() { return desk() ? rail.frame().bottom() : layout().bottom(); }

    void tick() {
        if (!screen.planning) return;
        var current = camp().latest().town();
        if (brush != null && (!camp().founding() && !desk() || seen != null && !current.equals(seen))) screen.closeTools();
        if (!showing()) return;
        if (!current.equals(seen)) {
            if (seen != null) clear();
            seen = current;
            screen.stamps.survey();
        }
        if (desk()) {
            rail.update(camp().survey(),camp().latest().settlement().empty());
            rail.tick();
        }
    }

    private Signature signature() {
        var b = camp().latest();
        return new Signature(b.town(), b.revision(), b.settlement().empty(), b.offer().space(),
                camp().confirmingStart(), camp().waiting());
    }

    void choose(Choice choice) {
        if (choice == null) return;
        var b = camp().latest();
        if (choice == Choice.SIGN && b.settlement().empty()) {
            if (camp().waiting()) return;
            if (shown == null || !shown.accepts(signature())) {
                camp().cancel();
                screen.toast(!b.offer().space() ? CampTab.text("landing") : text("again"));
                return;
            }
            screen.closeTools();
            camp().settle();
            // A second click can only sign after the changed review label has actually been painted.
            shown = null;
            return;
        }
        camp().cancel();
        boolean same = brush == choice;
        screen.closeTools();
        if (same) return;
        if (BRUSHES.contains(choice)) {
            brush = choice;
            if (choice.area != null) screen.districts.begin(choice.area);
            else screen.stamps.begin(choice.plan, b.town());
            TownInk.announce(List.of(text(choice.key), text(choice.key + "_tip")));
            return;
        }
        switch (choice) {
            case BUILD -> screen.tool(GLFW.GLFW_KEY_N);
            case PAINT -> screen.tool(GLFW.GLFW_KEY_K);
            case CREW -> screen.townPage.openAt(Tab.WORKERS);
            case FREE, SKILLS -> screen.townPage.directory(b.town(),choice == Choice.SKILLS,choice == Choice.FREE);
            case GOODS -> screen.townPage.openAt(Tab.GOODS);
            case BEDS -> screen.townPage.openAt(Tab.ROOMS);
            case ZONES -> screen.townPage.openAt(Tab.ZONES);
            case LOGS -> screen.townPage.inspectSource(b.town(), DistrictKind.WOODLOT);
            case STONE -> screen.townPage.inspectSource(b.town(), DistrictKind.MINE);
            case WORKS -> screen.townPage.openAt(Tab.WORKS);
            case JOBS -> screen.townPage.openAt(Tab.JOBS);
            case SIGN -> screen.townPage.openAt(Tab.GOODS);
            default -> screen.townPage.openAt(Tab.CAMP);
        }
    }

    boolean key(int key) {
        if (!showing() || Screen.hasAltDown() || Screen.hasControlDown()) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (camp().cancel()) { shown = null; return true; }
            if (!active()) return desk() && rail.back();
            screen.closeTools();
            return true;
        }
        if (desk() && (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8 || key == GLFW.GLFW_KEY_TAB)) {
            rail.number(key == GLFW.GLFW_KEY_TAB ? 7 : key - GLFW.GLFW_KEY_1);
            return true;
        }
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_7) {
            choose(BRUSHES.get(key - GLFW.GLFW_KEY_1));
            return true;
        }
        if (desk() && key == GLFW.GLFW_KEY_I && idle() && rail.openBill()) return true;
        if (desk() && idle() && (key == GLFW.GLFW_KEY_LEFT_BRACKET || key == GLFW.GLFW_KEY_RIGHT_BRACKET))
            return rail.people.cycle(key == GLFW.GLFW_KEY_LEFT_BRACKET ? -1 : 1);
        if (desk() && key == GLFW.GLFW_KEY_V) return rail.turn(Screen.hasShiftDown());
        if (desk() && key == GLFW.GLFW_KEY_F && idle()) return rail.fit();
        if (desk() && key == GLFW.GLFW_KEY_L && idle()) return rail.toggleLayer();
        if (desk() && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN))
            return rail.step(key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
        if (key == GLFW.GLFW_KEY_K || key == GLFW.GLFW_KEY_N) {
            choose(key == GLFW.GLFW_KEY_K ? Choice.PAINT : Choice.BUILD);
            return true;
        }
        if (key == GLFW.GLFW_KEY_Z) { choose(Choice.ZONES); return true; }
        if (key == GLFW.GLFW_KEY_O) { choose(Choice.CAMP); return true; }
        if (key == GLFW.GLFW_KEY_J) { choose(Choice.JOBS); return true; }
        if (key == GLFW.GLFW_KEY_HOME && !building()) {
            choose(Choice.ZONES);
            screen.townPage.key(key);
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && !active() && shown != null) {
            if (desk()) rail.enter();
            else choose(shown.empty() ? Choice.SIGN : Choice.CREW);
            return true;
        }
        return false;
    }

    boolean scroll(double x, double y, double dy) {
        if (!contains(x,y)) return false;
        if (desk() && x >= mapWidth() && dy != 0) rail.step(dy > 0 ? -1 : 1);
        return true;
    }

    boolean click(double x, double y, int button) {
        if (!showing()) return false;
        var box = layout();
        if (desk() && rail.previewContains(x,y)) return true;
        if (desk() && rail.returnButton(x,y)) {
            if (button == 0) rail.back();
            return true;
        }
        if (desk() && rail.turnAt(x,y)) {
            if (button==0 || button==1) rail.turn(button==1 || Screen.hasShiftDown());
            return true;
        }
        if (desk() && rail.layerButton(x,y)) {
            if (button==0) rail.toggleLayer();
            return true;
        }
        if (desk() && rail.fitButton(x,y)) {
            if (button==0) rail.fit();
            return true;
        }
        if (desk() && rail.frame().owns(x,y)) {
            if (button == 0 && shown != null && shown.town().equals(camp().latest().town())
                    && shown.empty() == camp().latest().settlement().empty()) rail.click(x,y);
            return true;
        }
        if (!desk() && box.within(x, y)) {
            if (button != 0 || !box.equals(drawn) || shown == null) return true;
            if (!shown.town().equals(camp().latest().town())) return true;
            var target = box.at(x, y);
            if (target == Choice.SIGN && shown.empty() != camp().latest().settlement().empty()) return true;
            if (target != null) choose(target);
            else if (myHint(box, y) && !active() && !shown.review() && advice != null) choose(advice);
            return true;
        }
        if (button != 0) return false;
        if (camp().cancel()) { shown = null; return true; }
        if (!idle()) return false;
        if (desk() && rail.hold(x,y)) return true;
        if (!screen.overGround(x, y)) return false;
        if (desk() && rail.people.click(x,y)) return true;
        var entity = screen.input.entityAt(x, y, screen.inSight);
        var b = camp().latest();
        if (entity != null && camp().visibleResident(entity.getId()) >= 0) {
            screen.townPage.inspectWorker(b.town(), entity.getUUID());
            return true;
        }
        if (showDistricts() && b.town().equals(DistrictTray.town())) {
            int plot = screen.districts.under(x, y);
            if (plot >= 0) {
                screen.townPage.inspectZone(DistrictTray.book().get(plot).view().id());
                return true;
            }
        }
        return false;
    }

    private static boolean myHint(TownPlanLayout box, double y) {
        return y >= box.hint() && y < box.hint() + 14;
    }

    private TownPlanPanel.View read() {
        var b = camp().latest();
        var order = b.settlement();
        var yard = b.yard();
        var marked = new ArrayList<Choice>();
        var paused = new ArrayList<Choice>();
        var areas = b.town().equals(DistrictTray.town()) ? DistrictTray.book() : List.<DistrictTray.Shown>of();
        var pins = screen.stamps.pins(b.town());
        boolean canFit = false;
        for (var c : BRUSHES) {
            boolean seen = false, active = false;
            if (c.area != null) {
                for (var d : areas) if (d.kind() == c.area) {
                    seen = true;
                    if (d.view().priority() > 0) {
                        active = true;
                        if (c.area == DistrictKind.STOCKPILE && d.fitsYard()) canFit = true;
                    }
                }
            } else {
                for (var pin : pins) if (c.plan.equals(pin.blueprint())) {
                    seen = true;
                    if (!pin.mode().held()) active = true;
                }
            }
            if (seen) (active ? marked : paused).add(c);
        }
        var status = new Status(order.empty(), b.state().active(), yard.planned(), yard.usable(),
                marked.contains(Choice.YARD) && !canFit, paused.contains(Choice.YARD),
                b.timber().areas(), b.stone().areas(), paused.contains(Choice.WOOD),
                paused.contains(Choice.MINE), b.offer().space(), order.next());
        var sign = signature();
        var next = sign.review() || sign.pending() || brush != null ? null : status.suggestion();
        if (next != null && !order.empty() && b.state().active() && (!b.timber().allowed() || !b.stone().allowed()))
            next = Choice.JOBS;
        var f = TownLayer.view().figures();
        return new TownPlanPanel.View(sign, TownLayer.view() == TownView.NONE ? -1 : f.people(),
                TownLayer.view() == TownView.NONE ? -1 : f.freeBeds(), b.timber().have(), b.stone().have(),
                brush, next, cue(status, next, sign, marked), marked, paused, yard.usable() > 0 && yard.marked());
    }

    private Component cue(Status s, Choice next, Signature sign, List<Choice> marked) {
        if (sign.pending()) return text("sending");
        if (sign.review()) return text("review");
        if (brush != null) return text(brush.key + "_tip");
        if (!s.empty() && !s.active()) return text("rest");
        if (next == Choice.JOBS) return text("labor");
        if (next == Choice.YARD) return text(s.undersized() ? "larger" : "yard_tip");
        if (next == Choice.WOOD || next == Choice.MINE) return text(next.key + "_tip");
        if (s.stopped() || s.lumberPaused() || s.stonePaused()) return text("paused");
        if (s.empty()) {
            if (!s.canStart()) return CampTab.text("landing");
            if (marked.contains(Choice.LODGE)) return text("plan");
            return text("first");
        }
        if (s.yards() == 0) return text("waiting_yard");
        if (s.next() != CampNetwork.Next.READY)
            return CampTab.text("next." + s.next().name().toLowerCase(Locale.ROOT));
        var people = camp().latest().people();
        for (var p : people) if (p.task().showActivity())
            return text("activity", p.name(), Component.translatable(p.task().activityKey(p.duty())));
        return text("inspect");
    }

    void render(GuiGraphics g, Font f, int mx, int my) {
        if (!showing()) return;
        var box = layout();
        var v = read();
        if (desk()) {
            shown = v.sign();
            drawn = null;
            rail.draw(g,f,v,mx,my);
            return;
        }
        var hover = box.at(mx, my);
        int plot = -1, person = -1;
        if (idle() && !v.sign().review() && !v.sign().pending() && screen.overGround(mx, my)) {
            var body = screen.input.entityAt(mx, my, screen.inSight);
            if (body != null) person = camp().visibleResident(body.getId());
            if (person < 0 && v.sign().town().equals(DistrictTray.town())) plot = screen.districts.under(mx, my);
        }
        advice = plot < 0 && person < 0 ? v.next() : null;
        shown = v.sign();
        drawn = box;
        TownPlanPanel.draw(g, f, box, v, hover, plot < 0 && person < 0 && (!active() || building() && screen.stamps.waiting()));
        if (person >= 0) TownPlanPanel.resident(g, f, box, camp().person(person));
        else if (plot >= 0) TownPlanPanel.district(g, f, box, DistrictTray.book().get(plot));
        if (hover == null) return;
        var key = hover == Choice.SIGN ? v.end() : hover.key;
        int n = BRUSHES.indexOf(hover);
        var lines = new ArrayList<Component>();
        lines.add(n < 0 ? text(key) : text("binding", text(key), n + 1));
        if (!v.value(hover).isEmpty()) lines.add(text("amount", v.value(hover)));
        lines.add(text(key + "_tip"));
        if (hover == Choice.SIGN && v.sign().empty()) lines.add(text("review_posts"));
        if (v.paused().contains(hover)) lines.add(text("held"));
        else if (hover == Choice.YARD && v.yardWorking()) lines.add(text("usable"));
        else if (v.marked().contains(hover)) lines.add(text(hover.area == null ? "ordered" : "marked"));
        g.renderComponentTooltip(f, lines, mx, my);
    }
}
