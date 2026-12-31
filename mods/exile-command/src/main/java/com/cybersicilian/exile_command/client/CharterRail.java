package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.WorkDirectory.Roll;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_command.client.TownPlan.*;
import static com.cybersicilian.exile_command.client.TownDesk.*;

/** Selection and navigation live on this particular charter. They never become transferable orders. */
final class CharterRail {
    private final TacticalScreen s;
    private TownFrame drawn;
    private int previewWidth;
    private boolean plan, empty, drawnPlan;
    private UUID seen;
    private String site = "";
    private int district = -1, nextBill;
    private CharterSheet sheet;
    private com.cybersicilian.exile_command.net.BuildNetwork.Row order;
    private int offset, focus = -1;
    private int lastWidth, lastHeight;
    private TownFrame geometry;
    private final CharterMap map=new CharterMap();
    private boolean dismissed;
    private int lastX, lastY;

    private final CharterRoute route = new CharterRoute();
    final ResidentPins people;
    CharterRail(TacticalScreen s) { this.s = s; people = new ResidentPins(s); }
    TownFrame frame() {
        if (geometry == null || lastWidth != s.width || lastHeight != s.height) {
            geometry = new TownFrame(s.width, s.height);
            lastWidth = s.width;
            lastHeight = s.height;
        }
        return geometry;
    }
    void forget() {
        // Escape suppresses the old hover only in the same view. A brush, new town
        // or populated charter must be able to expose a new order at this pixel.
        route.clear();
        people.clear();
        dismissed=false;
        map.invalidate();
        drawn = null;
        sheet = null;
        order = null;
        offset = 0;
        focus = -1;
        district = -1;
        site = "";
    }
    void update(Roll roll, boolean vacant) {
        if (!roll.town().equals(seen) || empty != vacant) {
            if (!roll.town().equals(seen)) map.reset();
            seen = roll.town();
            empty = vacant;
            plan = empty;
            forget();
            nextBill = 0;
        }
    }
    void tick() {
        if (--nextBill <= 0 && !s.stamps.pins(seen).isEmpty() && !s.ground.active()) {
            nextBill = 120;
            WorksTab.ask();
        }
    }
    void showPlans() {
        if (!plan) toggle();
        else forget();
    }

    private void toggle() {
        s.townPage.camp.cancel();
        s.closeTools();
        plan = !plan;
        TownInk.announce(List.of(t(plan ? "tools" : "manage")));
    }

    private void select(Choice c) {
        if (c == null) return;
        if (c == Choice.TOWN || c == Choice.TOOLS) toggle();
        else s.ground.choose(c);
    }
    /** The world is still available, but crossing other plots on the way to the bill cannot change a held site. */
    boolean hold(double x,double y) {
        var target=s.stamps.over(x,y);
        if (target==null) return false;
        if (drawn!=frame() || !s.stamps.pins(seen).contains(target)) return true;
        route.hold(target);
        site=target.site();
        district=-1;
        people.clear();
        dismissed=true;
        sheet=null;
        order=null;
        if (WorksTab.tracked(seen,site)==null) WorksTab.inspect(seen,site);
        TownInk.announce(List.of(StampTray.name(target.blueprint()),t("pinned_site")));
        return true;
    }
    boolean openBill() {
        if (sheet==null || drawn!=frame() || sheet.site().isEmpty()) return false;
        var target=sheet.site();
        if (s.stamps.pins(seen).stream().noneMatch(p -> p.site().equals(target))) return true;
        if (route.locked() && route.find(s.stamps.pins(seen))==null) return true;
        s.townPage.showWorks();
        WorksTab.inspect(seen,target);
        return true;
    }
    private void invoke() {
        if (sheet == null || drawn != frame() || plan != drawnPlan) return;
        if (!sheet.site().isEmpty()) {
            if (WorksTab.lead(order,focus)!=null) material(focus);
            else openBill();
        } else if (sheet.district() >= 0) {
            int id = sheet.district();
            if (seen.equals(DistrictTray.town()) && DistrictTray.book().stream().anyMatch(d -> d.view().id() == id))
                s.townPage.inspectZone(id);
        } else if (!sheet.trade().isBlank()) s.townPage.vacancy(sheet.trade());
        else if (people.focused() && !dismissed && !route.locked()) people.openInspected();
        else if (sheet.shift()!=null) {
            var watch=s.townPage.posting;
            if (!watch.current(seen,sheet.shift())) { s.toast(TownInk.word("pick_again")); return; }
            var issue=watch.issue().orElse(null);
            if (issue==null) s.townPage.inspectWorker(seen,sheet.worker());
            else if (issue.room()) s.townPage.showRooms();
            else s.townPage.inspectGood(issue.subject());
        } else if (sheet.worker() != null) s.townPage.inspectWorker(seen, sheet.worker());
        else select(sheet.action());
    }
    private void material(int at) {
        if (order == null || at < 0 || at >= order.needs().size() || sheet == null) return;
        if (!order.equals(WorksTab.tracked(seen,sheet.site()))) {
            s.toast(TownInk.word("pick_again"));
            return;
        }
        var pins=s.stamps.pins(seen);
        var pin=route.locked() ? route.find(pins)
                : pins.stream().filter(p -> p.site().equals(sheet.site())).findFirst().orElse(null);
        if (pin==null) { s.toast(TownInk.word("pick_again")); return; }
        var line = order.needs().get(at);
        var lead = WorksTab.lead(order, at);
        WorksTab.follow(order, line.item());
        if (lead!=null && seen.equals(DistrictTray.town())) {
            route.hold(pin);
            if (route.visit(line.item(),lead,DistrictTray.book())) {
                district=route.district();
                site=pin.site();
                dismissed=true;
                sheet=null;
                order=null;
                TownInk.announce(List.of(Component.literal(WorksTab.material(line.item())),
                        Component.literal(route.findSource(DistrictTray.book()).view().name()),t("back_bill")));
                return;
            }
        }
        // No source on the map. Keep the actual material in the detailed order, including missing-zone help.
        s.townPage.showWorks();
        if (lead!=null) s.townPage.source(seen,lead);
    }

    boolean step(int by) {
        if (sheet == null || drawn != frame() || sheet.view().lines().isEmpty()) return false;
        int size = sheet.view().lines().size();
        focus = Math.clamp(focus < 0 ? by > 0 ? 0 : size-1 : focus+by,0,size-1);
        offset = Math.clamp(offset,Math.max(0,focus-drawn.capacity()+1),focus);
        if (order!=null) route.remember(order,focus);
        var r = sheet.view().lines().get(focus);
        var text=Component.literal(r.label()+"   "+r.value());
        TownInk.announce(r.ranks()==null?List.of(text):List.of(text,t("rank_by_key")));
        return true;
    }
    private boolean adjust(int i, double x, boolean keyboard) {
        if (drawn!=frame() || sheet==null || i<0 || i>=sheet.view().lines().size()) return false;
        ZoneRank rank=sheet.view().lines().get(i).ranks();
        if (rank==null) return false;
        var target=ZoneRank.at(drawn,x);
        if (!keyboard && target==null) return true;
        if (!s.townPage.camp.authorized() || !seen.equals(rank.town()) || !seen.equals(s.townPage.camp.latest().town())
                || sheet.district()!=rank.area().view().id() || !rank.submit(keyboard?rank.next():target.number)) {
            s.toast(TownInk.word("pick_again"));
        }
        return true;
    }
    private boolean inspect(int i) {
        if (drawn!=frame() || sheet==null || i<0 || i>=sheet.view().lines().size()) return false;
        var picked=sheet.view().lines().get(i).face();
        if (picked==null) return false;
        var roll=s.townPage.camp.survey();
        var latest=CharterSheet.face(roll,picked.person());
        if (latest==null || !seen.equals(roll.town()) || !latest.worker().equals(picked.worker())
                || !s.townPage.camp.authorized()) s.toast(TownInk.word("pick_again"));
        else s.townPage.inspectWorker(seen,latest.worker());
        return true;
    }
    void enter() {
        if (adjust(focus,0,true) || inspect(focus)) return;
        if (focus >= 0 && order != null && !order.needs().isEmpty()) material(focus);
        else invoke();
    }
    void number(int i) {
        if (drawn != frame() || plan != drawnPlan) return;
        select(tool(plan, i));
    }
    void click(double x, double y) {
        if (drawn != frame() || plan != drawnPlan) return;
        int index = drawn.tool(x,y), header = drawn.fact(x,y);
        if (index >= 0) select(tool(plan,index));
        else if (header >= 0) select(FIGURES.get(header));
        else if (drawn.primary(x,y)) invoke();
        else if (sheet != null) {
            int item=drawn.item(x,y,sheet.view().lines().size(),offset);
            if (!adjust(item,x,false) && !inspect(item)) material(item);
        }
    }

    private boolean canFrame() {
        return s.ground.idle() && seen!=null && (map.fitted() ||
                seen.equals(DistrictTray.town()) && !DistrictTray.book().isEmpty());
    }
    boolean zones() {
        return map.shows(plan || empty || seen==null || !s.stamps.pins(seen).isEmpty(),
                s.ground.active() || route.visiting());
    }
    private boolean canTurn() {
        return seen!=null && !route.locked() && !map.fitted()
                && (s.ground.idle() || s.ground.building());
    }
    boolean turnAt(double x,double y) {
        return canTurn() && drawn==frame() && frame().turnButton(x,y);
    }
    boolean turn(boolean reverse) {
        if (!canTurn()) return false;
        map.turn(reverse);
        return true;
    }
    private boolean canToggle() { return canFrame() && !map.fitted() && !route.visiting(); }
    boolean layerButton(double x,double y) { return map.layersAt(frame(),x,y); }
    boolean toggleLayer() {
        if (!canToggle()) return false;
        boolean value=!zones();
        map.choose(value);
        if (!value && district>=0) {
            district=-1;
            sheet=null;
            focus=-1;
            offset=0;
        }
        return true;
    }
    boolean fitButton(double x,double y) {
        return canFrame() && map.zoomAt(frame(),x,y);
    }
    boolean fit() {
        if (!canFrame() || !map.fit(frame())) return false;
        if (!route.locked()) forget();
        dismissed=true;
        return true;
    }
    boolean returnButton(double x,double y) {
        return route.locked() && drawn==frame() && frame().returnButton(x,y);
    }
    private void drawReturn(GuiGraphics g,Font f,int mx,int my) {
        if (!route.locked()) return;
        var b=frame();
        int x=b.returnX(),y=b.top()+b.pad(),w=b.returnWidth();
        boolean hot=b.returnButton(mx,my);
        String label=t(route.visiting()?"back_bill":"back_town").getString();
        g.fill(x,y,x+w,y+18,hot?SELECTED:BLACK);
        g.renderOutline(x,y,w,18,hot?GOLD:STROKE);
        TownInk.label(g,f,"‹ "+label,x+5,y+5,w-9,GOLD);
        if (hot) g.renderComponentTooltip(f,List.of(t("escape_to",label)),mx,my);
    }

    private int ribbonWidth(TownFrame b) { return Math.min(b.map()-b.pad()*2,b.compact()?131:202); }
    boolean previewContains(double x,double y) {
        if (previewWidth<=0 || drawn!=frame() || !s.ground.building()) return false;
        int left=drawn.pad(),top=drawn.top()+drawn.pad();
        return x>=left && x<left+previewWidth && y>=top && y<top+18;
    }
    private void preview(GuiGraphics g,Font f) {
        previewWidth=0;
        if (!s.ground.building()) return;
        var b=frame();
        var quote=s.stamps.quote();
        int lots=s.stamps.lots();
        int placed=s.stamps.pins(seen).size();
        boolean blocked=s.stamps.warning()!=LotFrame.Warning.NONE;
        int beds=quote==null || blocked ? 0 : quote.futureBeds(lots);
        var first=t(b.compact()?"site_count_small":"site_count",placed).getString();
        var next=blocked?t("blocked").getString():t(b.compact()?"preview_small":"preview_count",lots).getString();
        int x=b.pad(),y=b.top()+b.pad();
        String last=beds>0?"+"+beds:"";
        int combined=f.width(first)+f.width(next)+(beds>0 ? f.width(last)+22 : 0)+24;
        int w=Math.min(ribbonWidth(b),combined);
        previewWidth=w;
        if (combined>w) {
            first=t("site_count_small",placed).getString();
            next=t(blocked?"blocked":"preview_small",lots).getString();
        }
        g.fill(x,y,x+w,y+18,BLACK);
        g.renderOutline(x,y,w,18,blocked?ORANGE:STROKE);
        int px=x+6;
        TownInk.label(g,f,first,px,y+5,w-12,TEXT);
        px+=f.width(first)+6;
        g.fill(px,y+4,px+1,y+14,STROKE);
        px+=6;
        int gap=beds>0?f.width(last)+24:0;
        TownInk.label(g,f,next,px,y+5,x+w-px-gap-3,blocked?ORANGE:BLUE);
        if (beds>0) {
            int start=x+w-f.width(last)-6;
            Choice.BEDS.icon(g,start-9,y+9);
            TownInk.label(g,f,last,start,y+5,f.width(last)+1,GOLD);
        }
    }

    void reserve(MapCaptions places) {
        var b = frame();
        places.reserve(0, 0, b.width(), b.top()+4);
        if (s.ground.building()) places.reserve(b.pad(),b.top()+b.pad(),ribbonWidth(b),18);
        if (route.locked()) places.reserve(b.returnX(),b.top()+b.pad(),b.returnWidth(),18);
        if (canFrame()) places.reserve(b.pad(),b.top()+b.pad(),b.fitWidth(),18);
        if (canTurn()) places.reserve(b.turnX(),b.top()+b.pad(),b.turnWidth(),18);
        if (canToggle()) places.reserve(b.layerX(),b.top()+b.pad(),b.layerWidth(),18);
        places.reserve(b.map(), b.top(), b.side(), b.bottom()-b.top());
        int foot = b.bottom() - (s.ground.building() ? 38 : s.ground.painting() ? 18 : 0);
        places.reserve(0, foot, b.width(), b.height()-foot);
    }

    private CharterSheet read(GuiGraphics g, Font f, TownPlanPanel.View v, Roll roll, int mx, int my) {
        if (lastX!=mx || lastY!=my) dismissed=false;
        lastX=mx;
        lastY=my;
        var pins = s.stamps.pins(seen);
        var areas = seen.equals(DistrictTray.town()) ? DistrictTray.book() : List.<DistrictTray.Shown>of();
        var b = s.townPage.camp.latest();
        if (!s.ground.idle() || v.sign().review() || v.sign().pending()) {
            people.clear();
            route.clear();
            site = "";
            district = -1;
        } else {
            var worker=people.draw(g,f,frame(),roll,mx,my,s.townPage.posting.followed(seen));
            if (people.keyboard()) {
                route.clear();
                dismissed=false;
            }
            if (route.locked()) {
                var held=route.find(pins);
                if (held!=null) {
                    var plot=route.findSource(areas);
                    var row=WorksTab.tracked(seen,held.site());
                    int at=route.selected(row);
                    if (plot!=null && at>=0 && WorksTab.lead(row,at)!=null && WorksTab.lead(row,at).kind()==plot.kind())
                        return route.supply(plot,row);
                    route.back();
                    district=-1;
                    return CharterSheet.site(seen,held);
                }
                route.clear();
                site="";
                district=-1;
                dismissed=true;
            }
            if (worker!=null && !dismissed) return people.details(worker);
            var pin = dismissed ? null : s.stamps.over(mx,my);
            if (pin != null) { district = -1; site = pin.site(); }
            else if (!dismissed && s.overGround(mx,my)) {
                var entity = s.input.entityAt(mx,my,s.inSight);
                int i = entity == null ? -1 : s.townPage.camp.visibleResident(entity.getId());
                if (i >= 0) return CharterSheet.person(b.people().get(i),entity.getUUID());
                int at = zones() ? s.districts.under(mx,my) : -1;
                if (at >= 0 && at < areas.size()) {
                    site = "";
                    district = areas.get(at).view().id();
                }
            }
            if (!site.isBlank()) for (var p : pins) if (p.site().equals(site)) return CharterSheet.site(seen,p);
            if (!zones()) district=-1;
            if (district >= 0) for (var d : areas) if (d.view().id() == district) return CharterSheet.district(d);
        }
        var stroke=s.districts.stroke();
        if (stroke!=null && v.brush()!=null && v.brush().area==stroke.kind()) return stroke.sheet(v.brush());
        if (s.ground.idle() && !plan && !v.sign().empty()) {
            var post = s.townPage.posting.panel(seen);
            if (post != null) return post;
        }
        return CharterSheet.home(v, b, roll, s.stamps.estimate(), pins.size(), areas.size(), s.stamps.quote(), s.stamps.lots(), s.stamps.warning());
    }

    /** Return from a pinned site or plot before leaving the charter. */
    boolean back() {
        if (route.visiting()) {
            route.back();
            district=-1;
            sheet=null;
            dismissed=true;
            return true;
        }
        if ((!people.focused() || dismissed) && site.isEmpty() && district < 0) {
            if (plan || !s.townPage.posting.active(seen)) return false;
            s.townPage.posting.clear();
        }
        forget();
        dismissed=true;
        return true;
    }
    int district() { return district; }

    private static boolean sameCrew(Sheet left, Sheet right) {
        if (left.lines().size()!=right.lines().size()) return false;
        for(int i=0;i<left.lines().size();i++) {
            var before=left.lines().get(i).face();
            var after=right.lines().get(i).face();
            if (!java.util.Objects.equals(before==null ? null : before.worker(), after==null ? null : after.worker())) return false;
        }
        return true;
    }

    private static boolean sameItems(com.cybersicilian.exile_command.net.BuildNetwork.Row a,
                                     com.cybersicilian.exile_command.net.BuildNetwork.Row b) {
        if (a == null || b == null) return a == b;
        if (a.needs().size() != b.needs().size()) return false;
        for (int i = 0; i < a.needs().size(); i++)
            if (!a.needs().get(i).item().equals(b.needs().get(i).item())) return false;
        return true;
    }

    void draw(GuiGraphics g, Font f, TownPlanPanel.View v, int mx, int my) {
        var report = s.townPage.camp.survey();
        update(report, v.sign().empty());
        if (v.brush() != null) plan = true;
        TownFrame b = frame();
        int cell = b.tool(mx,my), fact = b.fact(mx,my);
        var next = read(g,f,v,report,mx,my);
        var row = next.site().isEmpty() ? null : WorksTab.tracked(seen,next.site());
        if (sheet == null || !sheet.site().equals(next.site()) || sheet.district()!=next.district() || !sheet.view().title().equals(next.view().title())
                || sheet.view().lines().size() != next.view().lines().size() || drawn != b
                || !sameItems(order,row) || !sameCrew(sheet.view(),next.view())) {
            focus = route.selected(row);
            offset = Math.max(0,focus-b.capacity()+1);
        }
        order = row;
        sheet = next;
        String title = t(v.sign().review() ? "review_title" : v.brush() != null ?
                (v.brush().area == null ? "street" : "designate") :
                !sheet.site().isEmpty() ? "build_progress" : sheet.district() >= 0 ? "designate" : v.sign().empty() ? "start" :
                sheet.shift()!=null ? "check_shift" :
                report.counts().people() <= 1 ? "first_arrival" : "manage").getString();
        if (b.compact()) {
            if (v.sign().review()) title=t("ui_review").getString();
            else if (!sheet.site().isBlank()) title=t("ui_works").getString();
            else if (sheet.district()>=0 || s.ground.painting()) title=t("ui_district").getString();
            else if (sheet.shift()!=null) title=t("short_shift").getString();
            if (order!=null) {
                var card=sheet.view();
                String shortText=t("built_short", order.done(),order.site().hands()).getString();
                sheet=sheet.withView(new Sheet(card.title(),shortText,card.lines(),card.hint(),card.button()));
            }
        }
        if (!sheet.trade().isBlank() && f.width(sheet.view().button())>b.side()-2*b.pad()-7) {
            var card=sheet.view();
            sheet=sheet.withView(new Sheet(card.title(),card.detail(),card.lines(),card.hint(),t("compare").getString()));
        }
        var leadNow=WorksTab.lead(order,focus);
        if (leadNow!=null) {
            var card=sheet.view();
            var part=order.needs().get(focus);
            String name=Component.translatable(DistrictTray.kindKey(leadNow.kind())).getString();
            String label=t("inspect_supply",name).getString();
            if (f.width(label)>b.side()-2*b.pad()-7) label=t("see_source",name).getString();
            String cue=t("need_supply",part.need()-part.have(),WorksTab.material(part.item())).getString();
            sheet=sheet.withView(new Sheet(card.title(),card.detail(),card.lines(),cue,label));
        }
        header(g,f,b,report,title,fact);
        int item = b.item(mx,my,sheet.view().lines().size(),offset);
        inspector(g,f,b,sheet.view(),mx,my,offset,item >= 0 ? item : focus);
        Choice current=v.brush();
        if (!plan) {
            current=!sheet.site().isEmpty()?Choice.WORKS:sheet.district()>=0?Choice.ZONES:
                    sheet.shift()!=null && (sheet.action()==Choice.GOODS || s.townPage.posting.made().isPresent())?Choice.GOODS:
                    sheet.worker()!=null?Choice.CREW:
                    sheet.action()==Choice.CREW && report.counts().people()<=4?Choice.CREW:Choice.CAMP;
        } else if (current==null && sheet.district()>=0) {
            for (var d:DistrictTray.book()) if (d.view().id()==sheet.district()) {
                for (var choice:BRUSHES) if (d.kind()==choice.area) current=choice;
            }
        }
        footer(g,f,b,plan,current,cell,v.marked(),v.paused());
        preview(g,f);
        drawReturn(g,f,mx,my);
        if (canTurn()) map.compass(g,f,b,mx,my);
        if (canFrame()) map.draw(g,f,b,mx,my,canToggle(),zones());
        else map.invalidate();
        drawn = b;
        drawnPlan = plan;
        if (cell >= 0) {
            Choice c = tool(plan,cell);
            var key = cell < 8 ? Integer.toString(cell+1) : cell == 8 ? "K" : "N";
            g.renderComponentTooltip(f,List.of(Component.literal(key + "   " + t("tool."+c.key).getString()),
                    TownPlanPanel.text(c.key+"_tip")),mx,my);
        } else if (fact >= 0) {
            String help = switch (fact) {
                case 0 -> "town"; case 1 -> "people"; case 2 -> "beds"; case 3 -> "work"; default -> "free";
            };
            g.renderComponentTooltip(f,List.of(t("hint."+help)),mx,my);
        } else if (item >= 0) {
            var r = sheet.view().lines().get(item);
            var lead = WorksTab.lead(order,item);
            var tip = new java.util.ArrayList<Component>();
            tip.add(Component.literal(r.label() + "   " + r.value()));
            if (r.ranks()!=null) {
                var nextRank=ZoneRank.at(b,mx);
                if (nextRank!=null) tip.add(t("rank_set",TownInk.rank(nextRank)));
                tip.add(t("rank_by_key"));
            }
            if (r.face()!=null) tip.add(t("see_worker"));
            if (lead != null) tip.add(t("see_source",Component.translatable(DistrictTray.kindKey(lead.kind()))));
            else if (order != null) tip.add(t("site"));
            g.renderComponentTooltip(f,tip,mx,my);
        } else if (b.compact() && b.primary(mx,my)) {
            g.renderComponentTooltip(f,sheet.view().describe(),mx,my);
        }
    }
}
