package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.CampNetwork;
import com.cybersicilian.exile_command.net.PostingNetwork.Reading;
import com.cybersicilian.exile_command.net.StampNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory.Face;
import com.cybersicilian.exile_command.net.WorkDirectory.Roll;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.TownPlan.Choice;
import static com.cybersicilian.exile_command.client.TownPlan.Choice.*;

/** The inspector reads actual civic records. A designation, a paid order and a staffed post are separate states. */
record CharterSheet(Sheet view, Choice action, String site, String trade, int district, java.util.UUID worker, Reading shift) {
    CharterSheet(Sheet view, Choice action, String site, String trade, int district, java.util.UUID worker) {
        this(view,action,site,trade,district,worker,null);
    }
    CharterSheet withView(Sheet replacement) {
        return new CharterSheet(replacement,action,site,trade,district,worker,shift);
    }
    private static String say(String key, Object... args) { return t(key, args).getString(); }
    private static String tool(Choice c) { return say("tool." + c.key); }
    static CharterSheet page(String title, String sub, List<Line> lines, String help, String button, Choice key) {
        return new CharterSheet(new Sheet(title, sub, lines, help, button), key, "", "", -1, null);
    }

    static CharterSheet district(DistrictTray.Shown area) {
        var d = area.view();
        var report = d.status();
        var rows = new ArrayList<Line>();
        rows.add(new Line(say("area"), say("squares", area.cells().size()), BLUE));
        if (com.cybersicilian.exile.rules.work.WorkPriority.valid(d.priority())) rows.add(Line.district(area));
        if (area.kind() == YARD.area) {
            // This tests only the marked shape. Permission, soil and reserved lots need a survey.
            rows.add(new Line(say("yard_space"),area.fitsYard()?ZoneStroke.yard():say("too_small"),
                    area.fitsYard()?BLUE:ORANGE));
        } else if (area.kind() == WOOD.area) {
            // The stock report says how many stumps still need real planting material.
            String due = report.lacks().stream().filter(s -> s.startsWith("renew:")).findFirst().orElse("");
            boolean stopped = d.priority() == 0;
            String text = !due.isBlank() ? say("owed",due.substring(6))
                    : stopped ? TownInk.word("paused").getString() : say("auto");
            rows.add(new Line(say("replant"), text, !due.isBlank() || stopped ? ORANGE : GREEN));
            String kind = d.peg().isBlank() ? say("native") : WorksTab.material(d.peg());
            rows.add(new Line(say("species"), kind, BLUE));
        } else if (area.kind() == MINE.area) {
            rows.add(new Line(say("cut"), (d.peg().isBlank() ? "6" : d.peg()) + " ↓", BLUE));
        } else if (area.kind() == FIELD.area && !d.peg().isBlank()) {
            rows.add(new Line(say("crop"), WorksTab.material(d.peg()),BLUE));
        }
        rows.add(new Line(say("hands"), Integer.toString(report.workers()), TEXT));
        rows.add(new Line(say("yield"), Long.toString(report.yield()), GREEN));
        String desc = Component.translatable(DistrictTray.kindKey(area.kind())).getString();
        boolean yard=area.kind()==YARD.area;
        String hint=yard && !area.fitsYard() ? say("yard_keep",ZoneStroke.yard())
                : !report.lacks().isEmpty() ? DistrictTable.lacks(report)
                : yard ? say("yard_patch",ZoneStroke.yard()) : say(d.priority()>=0 ? "rank_guide" : "zone_hint");
        var card = new Sheet(d.name(), desc, rows, hint, say("edit_zone"));
        return new CharterSheet(card, ZONES, "", "", d.id(), null);
    }

    static CharterSheet person(CampNetwork.Resident p, java.util.UUID id) {
        String state = Component.translatable(p.task().activityKey(p.duty())).getString();
        String job = p.trade().isEmpty() ? say("no_post") : SkillTable.trade(p.trade()).getString();
        return new CharterSheet(new Sheet(p.name(), state, List.of(new Line(say("trade"), job, BLUE),
                new Line(say("bed"), say(p.housed() ? "housed" : "unhoused"), p.housed() ? GREEN : ORANGE)),
                say("person_hint"), say("see_worker")), CREW, "", "", -1, id);
    }

    static CharterSheet site(java.util.UUID town, StampNetwork.Pin pin) {
        var order = WorksTab.tracked(town, pin.site());
        var rows = new ArrayList<Line>();
        String detail = say("footprint", pin.width(), pin.depth());
        if (order != null) {
            detail = say("built", order.done(), order.site().hands());
            for (var need : order.needs()) {
                rows.add(Line.progress(WorksTab.material(need.item()), need.have(), need.need()));
            }
        }
        if (rows.isEmpty()) rows.add(new Line(say("order"),
                say(pin.mode().held() ? "held" : "queued"), pin.mode().held() ? ORANGE : BLUE));
        return new CharterSheet(new Sheet(StampTray.name(pin.blueprint()).getString(), detail, rows,
                say(order == null ? "bill_hint" : "stock_hint"), say("site")), WORKS, pin.site(), "", -1, null);
    }

    private static CharterSheet brush(TownPlanPanel.View v, StampNetwork.Timber bill,
                                      com.cybersicilian.exile_command.net.PlanCosts.Quote quote, int lots,
                                      LotFrame.Warning warning, int pins) {
        Choice c = v.brush();
        var lines = new ArrayList<Line>();
        String title = say("brush." + c.key);
        String sub = say(c.area == null ? "place" : "draw");
        if (c.area == null && bill != null) {
            sub = Component.translatable("block.minecraft." + bill.species() + "_log").getString();
            if (quote != null && quote.plan().equals(c.plan) && quote.variant().equals(bill.wood())) {
                String variant = say(bill.masonry() ? "masonry" : "timber");
                String species=Component.translatableWithFallback("town.exile_command.wood."+bill.species(),
                        SupplyTable.title(bill.species().replace('_',' '))).getString();
                sub = lots>1 ? say("street_cost",lots) : species + " · " + variant;
                for (var material : quote.lines()) {
                    int n = material.cost(lots);
                    lines.add(new Line(WorksTab.material(material.item()), String.valueOf(n),
                            material.free()>=n ? GREEN : BLUE));
                }
            } else lines.add(new Line(say("wall"), say(bill.masonry() ? "masonry" : "timber"), BLUE));
            if (lots==1) {
                lines.add(Line.survey(say("standing"), say("seen_wood"), bill.standing(), bill.logs()));
                lines.add(Line.survey(say("quarry"), say("seen_stone"), bill.quarry(), bill.stone()));
            } else lines.add(new Line(say("shortage"),String.valueOf(bill.gaps().get(lots-1)),ORANGE));
        } else if (c.area != null) {
            if (c == YARD) lines.add(new Line(say("yard_floor"), ZoneStroke.yard(), BLUE));
            lines.add(new Line(say("drag"), say("mark"), TEXT));
            lines.add(new Line("Shift", say("erase"), TEXT));
            lines.add(new Line("Esc", say("cancel"), TEXT));
        }
        if (c.area==null && warning!=LotFrame.Warning.NONE) {
            boolean longRow=warning==LotFrame.Warning.TOO_LONG;
            return page(title, say(longRow?"row_limit":"unseen_lot"),lines,
                    say(longRow?"shorten":"move_plan"),say("stop_brush"),c);
        }
        // A footprint under the cursor has not been accepted. Review only placed sites.
        boolean review = c.area==null && v.sign().empty() && !v.sign().pending() && v.sign().space() && pins>0;
        return page(title, sub, lines, c.area == null ? say("rotate") : v.cue().getString(),
                say(review ? "review_placed" : "done"), review ? SIGN : c);
    }

    private static void census(List<Line> rows, Roll roll) {
        var c=roll.census();
        if (c.housed()>=0) {
            int people=roll.counts().people();
            rows.add(Line.detail(say("housed"),c.housed()+" / "+people,c.housed()+"/"+people,c.housed()<people?ORANGE:GREEN));
        }
        if (c.asleep()>=0) rows.add(new Line(say("asleep"),Integer.toString(c.asleep()),TEXT));
        if (c.trades()>=0) rows.add(new Line(say("staffed_trades"),Integer.toString(c.trades()),TEXT));
    }

    static Face face(Roll roll, CampNetwork.Resident resident) {
        if (roll==null) return null;
        Face match=null;
        for (var face : roll.census().visible()) if (face.person().entity()==resident.entity()) {
            if (match!=null || !resident.name().equals(face.person().name()) || !resident.trade().equals(face.person().trade())) return null;
            match=face;
        }
        return match;
    }

    static CharterSheet home(TownPlanPanel.View v, CampNetwork.Book b, Roll roll, StampNetwork.Timber estimate,
                             int pins, int districts, com.cybersicilian.exile_command.net.PlanCosts.Quote quote, int lots,
                             LotFrame.Warning warning) {
        if (v.brush() != null) return brush(v, estimate, quote, lots, warning, pins);
        if (v.sign().pending() || v.sign().review()) {
            return page(say("review_title"), say("one_pioneer"), List.of(
                    new Line(say("areas"), Integer.toString(districts), BLUE),
                    new Line(say("visible_sites"), Integer.toString(pins), BLUE),
                    new Line(say("recruits"), say("three"), TEXT)), v.cue().getString(),
                    say(v.sign().pending() ? "pending" : "sign"), SIGN);
        }
        var rows = new ArrayList<Line>();
        if (v.sign().empty()) {
            var next = v.next();
            boolean basics = !v.marked().contains(LODGE) && next == null;
            Choice target = basics ? LODGE : next == null ? SIGN : next;
            if (target == SIGN && !v.sign().space()) target = CAMP;
            if (pins == 0) {
                for (var c : List.of(YARD, WOOD, MINE, FIELD)) {
                    boolean ready = v.marked().contains(c);
                    boolean small = ready && c==YARD && next==YARD;
                    rows.add(new Line(say("source." + c.key), small ? say("extend") :
                            (ready ? "✓  " : (TownPlan.BRUSHES.indexOf(c)+1) + "  ") + tool(c),
                            small ? ORANGE : ready ? GREEN : BLUE));
                }
            } else {
                rows.add(new Line(say("areas"), String.valueOf(districts), BLUE));
                rows.add(new Line(say("visible_sites"), String.valueOf(pins), BLUE));
                rows.add(new Line(say("logs"), Long.toString(v.logs()), TEXT));
                rows.add(new Line(say("stone"), Long.toString(v.stone()), TEXT));
            }
            String label = target == SIGN ? say("review") : target == LODGE ? say("buildings")
                    : target.area == null ? tool(target) : say("draw_tool", tool(target));
            return page(say("charter"), say(pins == 0 ? "ui_compact" : "queued"), rows, v.cue().getString(), label, target);
        }

        var people = b.people();
        if (roll.counts().people() == 1 && !people.isEmpty()) {
            var p = people.getFirst();
            rows.add(new Line(say("trade"), p.trade().isBlank() ? say("pioneer") : SkillTable.trade(p.trade()).getString(), BLUE));
            rows.add(new Line(say("yard"), say(v.yardWorking() ? "working_yard" : "marked"), v.yardWorking() ? GREEN : TEXT));
            rows.add(new Line(say("logs"), Long.toString(v.logs()), TEXT));
            rows.add(new Line(say("stone"), Long.toString(v.stone()), TEXT));
            return page(p.name(), Component.translatable(p.task().activityKey(p.duty())).getString(), rows, v.cue().getString(), say("see_crew"), CREW);
        }
        if (roll.missing() > 0 && !roll.vacancy().isBlank()) {
            rows.add(new Line(say("open_posts"), Integer.toString(roll.missing()), ORANGE));
            rows.add(new Line(say("next_post"), SkillTable.trade(roll.vacancy()).getString(), BLUE));
            rows.add(new Line(say("available"), Integer.toString(roll.counts().available()), TEXT));
            census(rows,roll);
            return new CharterSheet(new Sheet(say("report"), say("needs_hands"), rows, say("vacancy_hint"),
                    say("find_trade", SkillTable.trade(roll.vacancy()).getString())), JOBS, "", roll.vacancy(), -1, null);
        }
        for (var p : people) if (rows.size() < 4) rows.add(Line.resident(p.name(),
                p.trade().isBlank() ? Component.translatable(p.task().activityKey(p.duty())).getString()
                        : SkillTable.trade(p.trade()).getString(), face(roll,p)));
        if (rows.isEmpty() || roll.counts().people() > 4) {
            rows.clear();
            rows.add(new Line(say("open_posts"), Integer.toString(roll.missing()), GREEN));
            rows.add(new Line(say("areas"), Integer.toString(districts), BLUE));
            rows.add(new Line(say("visible_sites"), Integer.toString(pins), TEXT));
            census(rows,roll);
        } else if (roll.census().housed()>=0) {
            int housed=roll.census().housed(), n=roll.counts().people();
            rows.add(Line.detail(say("housed"),housed+" / "+n,housed+"/"+n,housed<n?ORANGE:GREEN));
        }
        return page(say("report"), say("today"), rows, pins > 0 ? v.cue().getString() : say("jobs_hint"),
                say(pins > 0 ? "check_works" : "see_crew"), pins > 0 ? WORKS : CREW);
    }
}
