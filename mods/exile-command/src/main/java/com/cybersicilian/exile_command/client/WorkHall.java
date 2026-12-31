package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.Row;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import static org.lwjgl.glfw.GLFW.*;
import static com.cybersicilian.exile_command.client.HallLayout.View.*;
import static com.cybersicilian.exile_command.client.TownPlan.Choice;
import static com.cybersicilian.exile_command.client.TownDesk.t;

/** A charter view of the existing Jobs and Skills cursors. The legacy ledger retains its advanced orders. */
final class WorkHall {
    private final TacticalScreen s;
    private final JobsTab jobs;
    private final SkillsTab residents;
    private int top, col, pageStart;
    private boolean trades, settings, vacancies, reveal, lastRow;
    private PostingReview review;
    private SkillPicker picker;
    private boolean suppressShortcut;
    private HallSheet drawn;
    private HallLayout layout;
    private final TableIntent<JobNetwork.Row, JobNetwork.Row> roles = new TableIntent<>(r->r);
    private record Hand(UUID id,String job,String pin,String held,int plan) {
        Hand(Row r) { this(r.worker(),r.job(),r.pin(),r.held(),r.state().plan()); }
    }
    private final TableIntent<Row,Hand> hands = new TableIntent<>(Hand::new);

    WorkHall(TacticalScreen s, JobsTab jobs, SkillsTab residents) {
        this.s=s;
        this.jobs=jobs;
        this.residents=residents;
    }

    void enter(boolean jobs) {
        trades=jobs;
        settings=false;
        reset();
    }
    void reset() {
        top=col=pageStart=0;
        lastRow=false;
        picker=null;
        suppressShortcut=false;
        reveal=true;
        review=null;
        drawn=null;
        hands.reset();
        roles.reset();
    }
    void allow(String trade) {
        if (vacancies && jobs.page().rows().stream().noneMatch(r->r.trade().equals(trade) && HallSheet.open(r)>0))
            vacancies=false;
    }
    boolean returnToDesk(TownPage.Tab tab) {
        if (!settings || (tab!=TownPage.Tab.WORKERS && tab!=TownPage.Tab.JOBS)) return false;
        if (tab==TownPage.Tab.JOBS && jobs.back()) return true;
        enter(tab==TownPage.Tab.JOBS);
        return true;
    }
    boolean reviewing() { return review!=null; }
    boolean picking() { return picker!=null; }
    boolean typed(char c) {
        if (suppressShortcut && (c=='g' || c=='G')) {
            suppressShortcut=false;
            return true;
        }
        return picker!=null && picker.typed(c);
    }
    private void findSkill(boolean shortcut) {
        if (!ready() || mode()!=SKILLS) return;
        var index=jobs.directory(drawn.report().town());
        if (!SkillPicker.supports(index,drawn.staff())) { JobsTab.ask();return; }
        if (search()!=null) search().blur();
        picker=new SkillPicker(index,drawn.skill(col));
        suppressShortcut=shortcut;
    }
    private void selectSkill(int slot) {
        var index=jobs.directory(s.townPage.camp.latest().town());
        if (slot<0 || picker==null) return;
        if (!picker.matches(index) || !SkillPicker.supports(index,residents.sheet())) {
            picker=null;
            again();
            return;
        }
        if (!residents.showSkill(slot)) return;
        picker=null;
        col=slot%SkillNetwork.WIDTH;
        pageStart=layout.tight()?col/3*3:0;
        drawn=null;
        reveal=true;
    }
    boolean enabled() {
        return !settings && s.ground!=null && s.ground.desk() && SkillsTab.canPost();
    }
    void details() {
        settings=true;
        reset();
        if (trades) s.townPage.resumeJob();
    }
    private SkillsTab people() { return trades ? jobs.crew() : residents; }
    private TableSearch<?> search() { return trades ? jobs.search() : residents.filter(); }
    private HallLayout.View mode() {
        if (trades) return !jobs.comparing()?JOBS:review==null?COMPARE:REVIEW;
        return residents.matrix()?CREW:SKILLS;
    }

    private List<JobNetwork.Row> roles() {
        var all=jobs.visible().stream().filter(r->!r.duty() && (!vacancies || HallSheet.open(r)>0));
        // Stable openings first. Clicking a different row never reorders its neighbors.
        return all.sorted(Comparator.comparingInt(r->HallSheet.open(r)>0?0:1)).toList();
    }

    private HallSheet sheet() {
        var mode=mode();
        var report=s.townPage.camp.survey();
        var page=jobs.page();
        boolean here=page.jobless()>=0 && report.town().equals(page.town());
        var entries=here && trades ? roles():List.<JobNetwork.Row>of();
        var role=entries.stream().filter(r->r.trade().equals(jobs.target())).findFirst().orElse(null);
        if (role==null && mode==JOBS && !entries.isEmpty()) {
            role=entries.getFirst();
            jobs.focus(role.trade());
        }
        var list=people();
        var staff=mode==JOBS?null:list.sheet();
        if (staff!=null && !report.town().equals(staff.header().query().town())) staff=null;
        boolean waiting=trades && !here || mode!=JOBS && (list.busy() || staff==null);
        int selected=mode==JOBS?(role==null?-1:entries.indexOf(role)):list.index();
        if (staff!=null && !waiting && review==null) {
            if (selected<0 && !staff.people().isEmpty()) {
                list.select(lastRow?staff.people().getLast():staff.people().getFirst());
                selected=list.index();
            }
            lastRow=false;
        }
        Row who=staff!=null && selected>=0 && selected<staff.people().size()?staff.people().get(selected):null;
        boolean free=staff!=null && list.bar()!=null && list.bar().free();
        return new HallSheet(mode,report,jobs,entries,role,role==null?null:jobs.entry(role.trade()),staff,
                who,selected,free,waiting,col,pageStart,vacancies,review);
    }
    private void again() {
        review=null;
        drawn=null;
        s.toast(TownInk.word("pick_again"));
    }
    void draw(GuiGraphics g, Font f, int mx,int my) {
        if (trades?jobs.refreshed():residents.refreshed()) reveal=true;
        var b=new TownFrame(s.width,s.height);
        if (layout==null || !layout.b().equals(b)) {
            layout=new HallLayout(b);
            pageStart=0;
            reveal=true;
            if (mode()==SKILLS && layout.tight()) pageStart=(col/3)*3;
        }
        var m=sheet();
        if (review!=null && !m.waiting() && !review.equals(m.proposal())) {
            again();
            m=sheet();
        }
        if (m.mode()==REVIEW && m.waiting()) {
            // A refresh may be in flight. Leave the named decision in place and prevent another submission.
            if (drawn!=null && drawn.mode()==REVIEW && review.equals(drawn.confirmation())) m=drawn;
            else { review=null; m=sheet(); }
        }
        boolean assigned=m.mode()==COMPARE && m.free() && !m.waiting() && m.rows()>0 && m.peer().isPresent();
        if (layout.assignedRow()!=assigned) {
            layout=new HallLayout(b,assigned);
            reveal=true;
        }
        if (drawn==null || drawn.mode()!=m.mode()) reveal=true;
        top=reveal?layout.reveal(top,m.rows(),m.selected()):layout.fit(top,m.rows());
        reveal=false;
        drawn=m;
        int over=layout.at(mx,my,top);
        if (m.mode()==JOBS) roles.paint(m.roles(),top,layout.count(),over,mx,my);
        else if (m.staff()!=null) hands.paint(m.staff().people(),top,layout.count(),over,mx,my);
        if (picker!=null && (m.mode()!=SKILLS || !picker.matches(jobs.directory(m.report().town())))) picker=null;
        if (picker!=null) picker.draw(layout,m,g,f,mx,my);
        else new HallView(layout,m,g,f,top,mx,my).draw(search());
    }
    private boolean ready() {
        return drawn!=null && layout!=null && layout.b().width()==s.width && layout.b().height()==s.height
                && drawn.mode()==mode() && !drawn.waiting() && drawn.report().sameOrders(s.townPage.camp.survey())
                && (mode()==JOBS || !people().busy() && drawn.staff()==people().sheet());
    }
    private void announce() { TownInk.announce(sheet().panel(layout.b().compact()).describe()); }
    private void move(int i) {
        if (i<0 || i>=drawn.rows()) return;
        if (mode()==JOBS) jobs.focus(drawn.roles().get(i).trade());
        else people().select(drawn.staff().people().get(i));
        reveal=true;
    }
    private void back() {
        if (review!=null) {
            review=null;
            drawn=null;
            reveal=true;
        } else if (trades && jobs.comparing()) {
            jobs.back();
            reset();
        } else s.townPage.back();
    }
    private void action() {
        if (!ready()) {
            if (review!=null && drawn!=null && (!drawn.report().sameOrders(s.townPage.camp.survey())
                    || !people().busy() && !review.equals(sheet().proposal()))) again();
            return;
        }
        var m=sheet();
        if (m.role()!=drawn.role() || m.person()!=drawn.person() || m.trade()!=drawn.trade()) { again();return; }
        if (m.panel(layout.b().compact()).button().isBlank()) return;
        if (mode()==JOBS) {
            if (m.role()==null) { vacancies=false; search().clear(); reset(); }
            else if (m.missing()) jobs.followRequirement(m.role());
            else if (m.clear()) {
                jobs.available(m.role());
                reset();
            } else details();
        } else if (m.person()==null) {
            search().clear();
            if (people().bar()!=null && people().bar().free()) people().bar().toggle();
            reset();
        } else if (mode()==COMPARE) {
            if (HallSheet.open(m.role())==0) { back();return; }
            if (!m.free()) { filter(); return; }
            var next=m.proposal();
            if (next==null) { details(); return; }
            review=next;
            search().blur();
            drawn=null;
            announce();
        } else if (mode()==REVIEW) {
            if (!review.equals(m.proposal()) || review!=drawn.confirmation()) { again();return; }
            var target=review;
            review=null;
            drawn=null;
            people().post(target);
        } else details();
    }
    private void filter() {
        if (mode()==REVIEW || search()==null) return;
        if (mode()==JOBS) {
            if (search().filtered() || vacancies) {
                vacancies=false;
                search().clear();
            } else vacancies=true;
        } else if (people().bar()!=null) people().bar().toggle();
        reset();
    }
    private void columns(int dir) {
        if (mode()!=SKILLS || !ready()) return;
        int width=layout.cols(SKILLS)-1;
        if (dir>0 && pageStart+width<drawn.staff().skills().size()) pageStart+=width;
        else if (dir<0 && pageStart>=width) pageStart-=width;
        else {
            int groups=drawn.staff().header().groups();
            if (groups>1) people().skillGroup(dir);
            pageStart=0;
        }
        col=pageStart;
        drawn=null;
    }
    /** Page through the rows on screen before requesting another server page. */
    private void page(int by) {
        if (mode()==REVIEW || !ready() || drawn.rows()==0) return;
        int next=top+by*layout.count();
        if (by>0 ? next<drawn.rows() : top>0) {
            top=layout.fit(next,drawn.rows());
            move(Math.max(0,next));
            return;
        }
        int offset=drawn.offset();
        if (mode()!=JOBS && (by>0 ? offset+drawn.rows()<drawn.count() : offset>0)) {
            turn(by,by<0);
        } else if (by>0) edge(false);
    }
    private void turn(int by, boolean last) {
        lastRow=last;
        people().turnPage(by);
        top=0;
        reveal=true;
        drawn=null;
    }
    private void edge(boolean last) {
        if (mode()==REVIEW || !ready() || drawn.rows()==0) return;
        int page=last?(drawn.count()-1)/SkillNetwork.PAGE:0;
        int by=page-drawn.offset()/SkillNetwork.PAGE;
        if (mode()!=JOBS && by!=0) turn(by,last);
        else move(last?drawn.rows()-1:0);
    }
    private void inspect() {
        if (mode()==COMPARE && ready() && drawn.person()!=null) s.townPage.fromJob(drawn.person());
    }
    private void option(int i) {
        switch(i) {
            case 0 -> back();
            case 1 -> page(-1);
            case 2 -> page(1);
            case 3 -> {
                if (mode()==SKILLS) columns(1);
                else if (mode()==CREW) { residents.flip(); reset(); }
                else details();
            }
        }
    }
    private void tool(Choice choice) {
        if (choice==null) return;
        if (!trades && (choice==Choice.SKILLS || choice==Choice.CREW)) {
            if (residents.matrix()==(choice==Choice.SKILLS)) {residents.flip();reset();}
            return;
        }
        s.townPage.close();
        if (choice==Choice.TOOLS) s.ground.plans();
        else s.ground.choose(choice);
    }
    private void sort(int c) {
        if (!ready() || c<1) return;
        switch (mode()) {
            case CREW -> { col=c-1;people().arrange(col); }
            case SKILLS -> { int slot=pageStart+c-1;if (!drawn.skill(slot).isEmpty()) { col=slot; people().sortSkill(slot); } }
            case COMPARE -> {
                var keys=drawn.compareSkills();
                if (c<=(layout.wide()?3:1) && c<=keys.size()) people().sortSkill(keys.get(c-1));
            }
            case JOBS -> { if (c==1 && drawn.trade()!=null) jobs.filterSkill(drawn.trade().skill()); }
            default -> {}
        }
    }
    void click(double x,double y,int button) {
        if (drawn==null || layout==null || button!=0 && button!=1) return;
        var b=layout.b();
        if (b.width()!=s.width || b.height()!=s.height) return;
        if (picker!=null) {
            if (button==1) picker=null;
            else if (b.primary(x,y)) {
                if (picker.empty()) picker.reset();
                else selectSkill(picker.chosen());
            } else if (b.tool(x,y)>=0) { picker=null;tool(TownDesk.tool(false,b.tool(x,y))); }
            else if (b.fact(x,y)>=0) { picker=null;tool(TownPlan.FIGURES.get(b.fact(x,y))); }
            else if (x>=b.map() || y<b.top() || y>=layout.tail()) picker=null;
            else selectSkill(picker.click(layout,x,y));
            return;
        }
        if (b.primary(x,y)) { if (button==0) action(); return; }
        if (review!=null) {
            if (button==1 || x>=layout.left() && x<layout.end() && y>=layout.tail() && y<b.bottom()) back();
            return;
        }
        int pick=b.tool(x,y), fact=b.fact(x,y);
        if (pick>=0 && button==0) { tool(TownDesk.tool(false,pick));return; }
        if (fact>=0 && button==0) {tool(TownPlan.FIGURES.get(fact));return;}
        if (x>=b.map() || y>=b.bottom() || y<b.top()) return;
        if (y<layout.head()) {
            if (x>=layout.find()) {
                if (search()==null) return;
                if (button==1) search().clear(); else search().start();
            } else if (x>=layout.middle()) filter();
            else if (mode()==SKILLS) {
                if (button==1) columns(-1);
                else findSkill(false);
            }
            return;
        }
        if (button==0 && y>=layout.tail()) { option(layout.control(x)); return; }
        if (!ready()) return;
        int c=layout.column(mode(),x);
        if (y<layout.start()) { if (button==0) sort(c);return; }
        int i=layout.at(x,y,top);
        if (i<0 || i>=drawn.rows()) return;
        if (mode()==JOBS) {
            var current=roles();
            if (i>=current.size() || !roles.accept(i,current.get(i))) {again();return;}
            move(i);
            var t=jobs.entry(current.get(i).trade());
            if (c==1 && t!=null) jobs.filterSkill(t.skill());
        } else {
            var person=people().sheet().people().get(i);
            if (!hands.accept(i,person)) {again();return;}
            move(i);
            if (mode()==CREW && c>0) {
                col=c-1;
                people().prefer(person,col,button==0?1:-1);
            } else if (mode()==SKILLS && c>0 && !drawn.skill(pageStart+c-1).isEmpty()) col=pageStart+c-1;
            else if (mode()==COMPARE && c==0 && button==1) s.townPage.fromJob(person);
        }
    }
    void scroll(double delta) {
        if (picker!=null) { picker.scroll(delta);return; }
        if (delta==0 || !ready() || mode()==REVIEW) return;
        int dir=delta<0?1:-1;
        int next=layout.fit(top+dir,drawn.rows());
        if (next==top && mode()!=JOBS) {
            if (dir>0?drawn.offset()+drawn.rows()<drawn.count():drawn.offset()>0) page(dir);
        } else {
            top=next;
            if (drawn.selected()<top || drawn.selected()>=top+layout.count())
                move(dir>0?top:Math.min(top+layout.count()-1,drawn.rows()-1));
        }
    }
    boolean key(int key) {
        if (picker!=null) {
            suppressShortcut=false;
            if (key==GLFW_KEY_ESCAPE) picker=null;
            else if (key==GLFW_KEY_ENTER || key==GLFW_KEY_KP_ENTER) selectSkill(picker.chosen());
            else picker.key(key);
            return true;
        }
        if (key==GLFW_KEY_G && mode()==SKILLS) {findSkill(true);return true;}
        if (key==GLFW_KEY_ESCAPE) {back();return true;}
        if (key==GLFW_KEY_ENTER || key==GLFW_KEY_KP_ENTER) {action();return true;}
        if (review!=null) return true;
        if (key>=GLFW_KEY_1 && key<=GLFW_KEY_8) {tool(TownDesk.tool(false,key-GLFW_KEY_1));return true;}
        if (key==GLFW_KEY_U) {filter();return true;}
        if (key==GLFW_KEY_I) {details();return true;}
        if (key==GLFW_KEY_R && mode()==COMPARE) {inspect();return true;}
        if (key==GLFW_KEY_HOME || key==GLFW_KEY_END) {edge(key==GLFW_KEY_END);return true;}
        if (key==GLFW_KEY_V && !trades) {residents.flip();reset();return true;}
        if (key==GLFW_KEY_PAGE_DOWN || key==GLFW_KEY_PAGE_UP) {page(key==GLFW_KEY_PAGE_DOWN?1:-1);return true;}
        if (key==GLFW_KEY_TAB && mode()==SKILLS) {columns(1);return true;}
        if (!ready() || drawn.rows()==0) return true;
        int i=drawn.selected();
        switch (key) {
            case GLFW_KEY_UP,GLFW_KEY_DOWN -> {
                int dir=key==GLFW_KEY_UP?-1:1;
                if (i+dir<0 || i+dir>=drawn.rows()) {
                    if (dir<0 ? drawn.offset()>0 : drawn.offset()+drawn.rows()<drawn.count()) page(dir);
                } else { move(i+dir);announce(); }
            }
            case GLFW_KEY_RIGHT,GLFW_KEY_LEFT -> {
                int step=key==GLFW_KEY_RIGHT?1:-1;
                if (mode()==CREW) col=Math.floorMod(col+step,WorkerTable.WORK.length);
                if (mode()==SKILLS) {
                    int n=col+step;
                    if (n<pageStart || n>=pageStart+layout.cols(SKILLS)-1 || n>=drawn.staff().skills().size()) columns(step);
                    else col=n;
                }
                announce();
            }
            case GLFW_KEY_SPACE -> {
                if (mode()==CREW && i>=0) people().prefer(drawn.person(),col,1);
                else if (mode()==SKILLS) sort(col-pageStart+1);
                else if (mode()==JOBS) sort(1);
            }
            case GLFW_KEY_S -> { if (mode()==SKILLS || mode()==CREW) sort(col-pageStart+1); }
            case GLFW_KEY_J -> { if (mode()==CREW && i>=0) s.townPage.forWorker(drawn.person()); }
            default -> { return false; }
        }
        return true;
    }
}
