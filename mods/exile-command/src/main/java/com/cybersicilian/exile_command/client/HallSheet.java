package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.net.PostingNetwork.Opening;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.Row;
import com.cybersicilian.exile_command.net.WorkDirectory.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.HallLayout.View.*;

/** Everything behind one frame comes from the same books. Job titles, rooms and skills are data, not columns. */
record HallSheet(HallLayout.View mode, Roll report, JobsTab jobs, List<JobNetwork.Row> roles, JobNetwork.Row role,
                 Trade trade, SkillNetwork.Book staff, Row person, int selected, boolean free, boolean waiting,
                 int column, int firstSkill, boolean vacancies, PostingReview confirmation) {
    static String say(String key, Object... args) { return t(key,args).getString(); }
    static String tradeName(String id) { return SkillTable.trade(id).getString(); }
    static String skillName(String id) { return SkillTable.skill(id).getString(); }
    static String goods(String id) { return SupplyTable.good(id); }
    static String room(String id) { return SupplyTable.label(id).getString(); }
    static int open(JobNetwork.Row r) {
        return r == null || r.duty() || r.closed() ? 0 : Math.max(0,r.posts()-Math.max(r.people(),r.pinned()));
    }
    static String staffing(JobNetwork.Row r) {
        return r.closed() ? say("closed") : staffing(r.people(), r.posts());
    }
    static String staffing(int workers, int minimum) {
        return minimum == 0 || workers > minimum ? Integer.toString(workers) : workers+" / "+minimum;
    }
    static String tradePriority(Row person) { return priority(person,WorkPlan.Work.TRADE.ordinal()); }
    static String priority(Row r, int col) {
        return TownInk.rank(new WorkPlan(r.state().plan()).rank(WorkerTable.WORK[col]));
    }
    static String work(int i) { return TownInk.word("work."+WorkerTable.WORK[i].id()).getString(); }
    static String status(Row r, boolean free) {
        if (free) return say("available");
        if (!r.held().isBlank()) return say("employed");
        if (!r.job().isBlank()) return tradeName(r.job());
        return !r.pin().isBlank() ? say("reserved") : WorkerTable.activity(r).getString();
    }
    int level(Row r, int i) {
        return r == null || i < 0 || i >= r.cells().size() ? 0 : XpCurve.levelForXp(r.cells().get(i).xp());
    }
    String skill(int slot) { return slot >= 0 && staff != null && slot < staff.skills().size() ? staff.skills().get(slot) : ""; }
    List<Integer> compareSkills() {
        if (staff == null) return List.of();
        var ids = staff.skills();
        var pick = new java.util.LinkedHashSet<Integer>();
        if (trade != null && ids.contains(trade.skill())) pick.add(ids.indexOf(trade.skill()));
        for (var id : List.of("mining","construction")) if (ids.contains(id)) pick.add(ids.indexOf(id));
        for (int i=0;i<ids.size() && pick.size()<3;i++) pick.add(i);
        return List.copyOf(pick);
    }
    Optional<Peer> peer() {
        return trade == null ? Optional.empty() : trade.workplace().flatMap(Workplace::peer);
    }
    boolean clear() {
        return Opening.canChoose(role) && trade != null && !trade.skill().isBlank()
                && trade.workplace().map(w -> w.free() > 0).orElse(false);
    }
    boolean missing() {
        if (role == null || role.closed()) return false;
        var need=role.lack().split(":");
        return need.length >= 2 && !need[1].isBlank() && (need[0].equals("no_room") || need[0].equals("no_district"));
    }
    String why() {
        if (mode!=COMPARE || person==null || trade==null || !free || waiting || staff==null) return "";
        var q=staff.header().query();
        if (q.sort()<0 || q.sort()>=staff.skills().size() || !q.work().isBlank()) return "";
        String skill=skill(q.sort());
        int rank=offset()+selected+1;
        return say("ranked",SkillTable.name(person),rank,count(),skillName(skill));
    }
    boolean comparing() { return mode == COMPARE || mode == REVIEW; }
    int rows() { return mode == JOBS ? roles.size() : staff == null ? 0 : staff.people().size(); }
    int count() { return mode == JOBS ? rows() : staff == null ? 0 : staff.header().total(); }
    int offset() { return mode == JOBS || staff == null ? 0 : staff.header().query().page()*SkillNetwork.PAGE; }
    PostingReview proposal() {
        return !comparing() || waiting ? null : PostingReview.prepare(jobs.page(),role,trade,staff,person,free);
    }
    String title() {
        return say(switch (mode) {
            case JOBS -> "job_title"; case COMPARE -> "compare_title"; case REVIEW -> "assign_title";
            case CREW -> "crew_title"; case SKILLS -> "skills_title";
        });
    }

    Sheet panel(boolean compact) {
        if (waiting) return new Sheet(say("refreshing"),"",List.of(),"","");
        var lines = new ArrayList<Line>();
        if (mode == JOBS) {
            if (role == null) return empty();
            if (trade != null) {
                lines.add(new Line(say("skill"), skillName(trade.skill()),BLUE));
                lines.add(new Line(say("workplace"), room(trade.room()),TEXT));
                lines.add(new Line(say("product"), goods(trade.product()),TEXT));
                trade.workplace().ifPresent(site -> {
                    if (!site.inputs().isEmpty()) {
                        var names=site.inputs().stream().map(HallSheet::goods).toList();
                        String full=String.join(" / ",names);
                        String brief=names.size()>1 ? say("input_count",names.size()) : full;
                        lines.add(Line.detail(say("input"),full,brief,BLUE));
                    }
                    lines.add(new Line(say("spaces"),Integer.toString(site.free()),site.free()>0 ? GREEN : ORANGE));
                });
            }
            lines.add(new Line(say("staffed"), staffing(role), open(role)>0 ? ORANGE : GREEN));
            String lack = role.lack();
            String sub = !lack.isEmpty() ? say("requires",JobsTab.missing(lack)) :
                    role.closed() ? say("closed") : trade != null && trade.workplace().map(w -> w.free()==0).orElse(false) ?
                    say("no_space") : !clear() ? say("no_vacancy") :
                    open(role)==0 ? say("spare_seat") : say("opening",open(role));
            String action = missing() ? (lack.startsWith("no_room:") ? "choose_room" : "choose_land") :
                    !clear() ? "posts" : open(role)==0 ? "choose_name" : "choose";
            return new Sheet(tradeName(role.trade()),sub,lines,
                    say(missing() ? "plan_hint" : clear() ? "compare_hint" : "posts_hint"),say(action));
        }
        if (person == null) return empty();
        String name = SkillTable.name(person);
        if (mode == REVIEW) {
            lines.add(new Line(say("staffed"),role.people()+" → "+(role.people()+1),GREEN));
            int count = report.counts().available();
            if (count>0) lines.add(new Line(say("available"),count+" → "+(count-1),BLUE));
            lines.add(new Line(skillName(trade.skill()),Integer.toString(confirmation.level()),BLUE));
            lines.add(new Line(say("priority"),tradePriority(person),TEXT));
            lines.add(new Line(say("workplace"),room(trade.room()),TEXT));
            if (compact) lines.add(new Line(say("for"),tradeName(trade.id()),GOLD));
            return new Sheet(say(open(role)==0 ? "personal" : "confirm"),compact?name:name+" / "+tradeName(trade.id()),lines,"",
                    compact || name.length()>16 ? say("assign_short") : say("assign",name));
        }
        if (mode == COMPARE && trade != null) {
            int c = staff.skills().indexOf(trade.skill());
            if (c>=0) {
                lines.add(new Line(skillName(trade.skill()),Integer.toString(level(person,c)),BLUE));
                lines.add(pace(trade.skill(),level(person,c)));
            }
            lines.add(new Line(say("priority"),tradePriority(person),TEXT));
            lines.add(new Line(say("trade"),person.job().isBlank()?say("no_post"):tradeName(person.job()),TEXT));
            lines.add(new Line(say("workplace"),room(trade.room()),TEXT));
            lines.add(new Line(say("for"),tradeName(trade.id()),GOLD));
            boolean ready = proposal()!=null;
            String hint=ready ? "inspect_hint" : !clear() ? "no_vacancy" : "available_hint";
            String action=ready ? (open(role)==0 ? "review_name" : "review_post") :
                    !clear() ? "back_jobs" : free ? "posts" : "show_free";
            return new Sheet(name,status(person, free),lines,say(hint),say(action));
        }
        if (mode == CREW) {
            int work = Math.clamp(column,0,WorkerTable.WORK.length-1);
            var profile = person.state().profile();
            var id = WorkerTable.WORK[work].skill(profile.tradeSkill());
            lines.add(new Line(say("task"),work(work),GOLD));
            lines.add(new Line(say("priority"),priority(person,work),BLUE));
            if (work<profile.work().size() && !id.isEmpty()) {
                int level=XpCurve.levelForXp(profile.work().get(work).xp());
                lines.add(new Line(skillName(id),Integer.toString(level),TEXT));
                lines.add(pace(id,level));
            }
        } else {
            int i=Math.clamp(column,0,staff.skills().size()-1);
            lines.add(new Line(say("skill"),skillName(skill(i)),BLUE));
            lines.add(new Line(say("level"),Integer.toString(level(person,i)),TEXT));
            lines.add(pace(skill(i),level(person,i)));
            if (i < person.cells().size()) lines.add(new Line(say("learning"),"×"+person.cells().get(i).learning(),TEXT));
        }
        lines.add(new Line(say("activity"),WorkerTable.activity(person).getString(),BLUE));
        lines.add(new Line(say("mood"),person.state().needs().mood()+"%",TEXT));
        return new Sheet(name,status(person,free),lines,say(mode==CREW?"order_hint":"more_skills"),say("person_details"));
    }

    private static Line pace(String skill, int level) {
        return new Line(say(skill.equals("agility")?"carry":"pace"),SkillTable.speed(skill,level),BLUE);
    }

    Sheet empty() { return new Sheet(say("no_rows"),"", List.of(),say("clear_hint"),say("reset")); }
}
