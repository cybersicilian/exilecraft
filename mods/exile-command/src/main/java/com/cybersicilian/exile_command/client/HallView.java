package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.Row;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.TownInk.label;
import static com.cybersicilian.exile_command.client.HallLayout.View.*;
import static com.cybersicilian.exile_command.client.HallSheet.*;

/** The dossier, table and navigation share one set of horizontal and vertical edges. */
record HallView(HallLayout a, HallSheet m, GuiGraphics g, Font f, int first, int mx, int my) {
    private void cell(int col, int y, String text, int ink) {
        int pad = a.tight()?3:5;
        label(g,f,text,a.edge(m.mode(),col)+pad,y+(a.row()-9)/2,a.size(m.mode(),col)-2*pad,ink);
    }

    private void bar(int x, int right, int top, String text, int ink, boolean active) {
        TownDesk.bar(g,f,a,mx,my,x,right,top,text,ink,active);
    }

    private String heading(int col) {
        return switch (m.mode()) {
            case JOBS -> say(switch(col) { case 0 -> "profession"; case 1 -> "skill"; case 2 -> "staffed";
                    case 3 -> "product"; default -> "workplace"; });
            case REVIEW -> say(switch(col) { case 0 -> "resident"; case 1 -> "skill";
                    case 2 -> "status"; case 3 -> "trade"; default -> "workplace"; });
            case CREW -> col==0 ? say("resident") : work(col-1);
            case SKILLS -> col==0 ? say("resident") : skillName(m.skill(m.firstSkill()+col-1));
            case COMPARE -> {
                if (col==0) yield say("resident");
                if (col==a.cols(COMPARE)-1) yield say("status");
                if (col==a.cols(COMPARE)-2 && !a.tight()) yield say("priority");
                var list=m.compareSkills();
                yield col<=list.size()?skillName(m.skill(list.get(col-1))):"";
            }
        };
    }

    /** The same tools used on the land identify their duties at every zoom level. */
    private void duty(int col,String name,int x,int w) {
        var duty=WorkerTable.WORK[col-1];
        int mid=x+w/2, cy=a.head()+a.row()/2;
        String brief=say("short."+duty.id());
        String title=w>=20+f.width(name)?name:w>=20+f.width(brief)?brief:"";
        int run=title.isBlank()?11:15+f.width(title);
        FieldGlyph.of(duty).center(g,mid-run/2+5,cy);
        if (!title.isBlank()) label(g,f,title,mid-run/2+15,cy-4,f.width(title),TEXT);
        if (m.staff()!=null && duty.id().equals(m.staff().header().query().work()))
            g.fill(x+2,a.start()-2,x+w-2,a.start(),GOLD);
    }

    private void key(int y) {
        if (y+16>a.tail()) return;
        int width=0;
        for (var rank:WorkPriority.values()) width+=16+f.width(TownInk.rank(rank));
        if (width>a.width()-6) return;
        int gap=Math.min(32,(a.width()-width)/3);
        int x=a.left()+(a.width()-width-3*gap)/2;
        for (int i=0;i<4;i++) {
            var rank=WorkPriority.fromNumber((i+1)%4);
            String name=TownInk.rank(rank);
            TownInk.priority(g,f,x,y,14,14,rank,true,false);
            label(g,f,name,x+16,y+3,f.width(name),SOFT);
            x+=16+f.width(name)+gap;
        }
    }

    private void level(int i, int y, Row r, int slot) {
        if (slot >= r.cells().size() || slot < 0) return;
        int n=m.level(r,slot), x=a.edge(m.mode(),i), w=a.size(m.mode(),i);
        boolean chosen = slot==m.column() && m.mode()==SKILLS && r==m.person();
        if (chosen) g.renderOutline(x+1,y+1,w-2,a.row()-2,GOLD);
        cell(i,y,Integer.toString(n),chosen?GOLD:TEXT);
        if (w>=42) {
            int span=w-31;
            int pos=y+a.row()/2-1;
            g.fill(x+23,pos,x+23+span,pos+3,STROKE);
            if (n>0) g.fill(x+23,pos,x+23+Math.max(1,span*Math.min(n,XpCurve.MAX_LEVEL)/XpCurve.MAX_LEVEL),pos+3,BLUE);
        }
    }

    private void line(int i, int y, boolean selected, boolean hover) {
        g.fill(a.left(),y,a.end(),y+a.row(),selected?SELECTED:hover?STROKE:i%2==0?EVEN:SLATE);
        if (selected) g.fill(a.left(),y,a.left()+2,y+a.row(),GOLD);
        g.fill(a.left(),y+a.row()-1,a.end(),y+a.row(),BLACK);
    }

    private void job(int i, int y, JobNetwork.Row r) {
        var t=m.jobs().entry(r.trade());
        boolean selected=i==m.selected();
        cell(0,y,tradeName(r.trade()),selected?GOLD:TEXT);
        if (t!=null) {
            String skill=skillName(t.skill());
            if (f.width(skill)+6<=a.size(JOBS,1)) cell(1,y,skill,TEXT);
            else SkillTable.heading(g,f,t.skill(),a.edge(JOBS,1)+a.size(JOBS,1)/2,y+(a.row()-18)/2,a.size(JOBS,1));
        }
        cell(2,y,staffing(r),open(r)>0?ORANGE:SOFT);
        if (!a.tight() && t!=null) cell(3,y,goods(t.product()),SOFT);
        if (a.wide() && t!=null) cell(4,y,room(t.room()),r.lack().isEmpty()?SOFT:ORANGE);
    }
    private void face(int y, java.util.UUID id, String name, boolean chosen) {
        int x=a.left()+5;
        int w=a.size(m.mode(),0)-8;
        boolean withIcon=f.width(name)<=w-14;
        if (withIcon) ResidentPortrait.draw(g,id,x+5,y+a.row()/2,chosen);
        int pad=withIcon?14:0;
        label(g,f,name,x+pad,y+(a.row()-9)/2,w-pad,chosen?GOLD:TEXT);
    }
    private void worker(int i, int y, Row r) {
        boolean selected=i==m.selected();
        face(y,r.worker(),SkillTable.name(r),selected);
        if (m.mode()==CREW) {
            var priorities=new WorkPlan(r.state().plan());
            boolean edit=m.staff().header().mayEdit() && r.held().isBlank();
            for (int c=0;c<WorkerTable.WORK.length;c++) {
                TownInk.priority(g,f,a.edge(CREW,c+1),y,a.size(CREW,c+1),a.row(),
                    priorities.rank(WorkerTable.WORK[c]),edit,selected && c==m.column());
            }
        } else if (m.mode()==SKILLS) {
            for (int c=1;c<a.cols(SKILLS);c++) level(c,y,r,m.firstSkill()+c-1);
        } else {
            var choices=m.compareSkills();
            int last=a.cols(COMPARE)-1;
            int n=a.wide()?3:1;
            for (int c=0;c<Math.min(choices.size(),n);c++) level(c+1,y,r,choices.get(c));
            if (!a.tight()) cell(last-1,y,tradePriority(r),SOFT);
            String state=m.free()?say(a.tight()?"short_free":"available"):status(r,false);
            cell(last,y,state,m.free()?GREEN:SOFT);
        }
    }

    private void review(int i, int y, java.util.UUID person, String name, int level) {
        line(i,y,i==0,false);
        face(y,person,name,i==0);
        String id=skillName(m.trade().skill());
        cell(1,y,a.size(REVIEW,1)>=f.width(id)+30?id+" "+level:Integer.toString(level),BLUE);
        cell(2,y,say(i==0?"proposed":"assigned"),i==0?GOLD:GREEN);
        if (!a.tight()) cell(3,y,tradeName(m.trade().id()),TEXT);
        if (a.wide()) cell(4,y,room(m.trade().room()),TEXT);
    }
    private int peer(int y, boolean review) {
        var peer=m.peer().orElse(null);
        if (peer==null || y+a.row()>a.tail()) return y;
        if (review) review(1,y,peer.worker(),peer.name(),peer.level());
        else {
            line(1,y,false,false);
            g.fill(a.left(),y,a.end(),y+1,STROKE);
            face(y,peer.worker(),peer.name(),false);
            cell(1,y,Integer.toString(peer.level()),BLUE);
            cell(a.cols(COMPARE)-1,y,say("assigned"),SOFT);
        }
        return y+a.row();
    }

    private void summary(int y) {
        if (y+18>a.tail() || m.trade()==null) return;
        y+=a.tight()?5:12;
        if (m.mode()==REVIEW) {
            paragraph(y, open(m.role())==0 ? say("personal_hint",m.role().posts()) : say("no_transfer"), TEXT);
            return;
        }
        y=paragraph(y,say("skill_hint"),SOFT)+6;
        String why=m.why();
        if (why.isBlank()) return;
        if (y+32<=a.tail()) {
            y=paragraph(y,say("why",SkillTable.name(m.person())),GOLD)+3;
            y=paragraph(y,why,TEXT);
            if (m.peer().isPresent()) paragraph(y,say("compare_peer",m.peer().get().name()),BLUE);
        } else paragraph(y,why,TEXT);
    }

    private int paragraph(int y, String words, int ink) {
        int w=a.width()-6;
        for(String part:wrap(f,words,w,(a.tail()-y)/12)) {
            label(g,f,part,a.left()+3,y,w,ink);
            y+=12;
        }
        return y;
    }

    private void navigation(TableSearch<?> search) {
        var b=a.b();
        int top=b.top();
        if (m.mode()==REVIEW) {
            var role=m.trade();
            label(g,f,say("order_for",tradeName(role.id()),room(role.room())),a.left()+3,top+(a.bar()-9)/2,a.width()-6,GOLD);
            bar(a.left(),a.end(),a.tail(),say("back_candidates"),BLUE,false);
            return;
        }
        String count=m.mode()==JOBS?say(a.tight()?"short_jobs":"trades",m.count()):say(a.tight()?"short_people":"hands_n",m.count());
        if (m.mode()==COMPARE && m.trade()!=null) {
            count=tradeName(m.trade().id());
            if (!a.tight()) count+="  /  "+m.count();
        }
        if (m.mode()==SKILLS && m.staff()!=null) {
            count=say(a.tight()?"pick_short":"pick_key");
            if (a.wide()) count+="   /   "+say("groups",m.staff().header().query().group()+1,m.staff().header().groups());
        }
        bar(a.left(),a.middle(),top,count,GOLD,false);
        if (search==null) return;
        boolean filter=m.mode()==JOBS?search.filtered() || m.vacancies():m.free();
        String text=m.mode()==JOBS?say(filter?"reset":"vacant"):say(filter?"all":"only");
        bar(a.middle(),a.find(),top,text,filter?GOLD:BLUE,filter);
        bar(a.find(),a.end(),top,search.title(say("search")),search.filtered()?GOLD:BLUE,search.typing());
        int low=m.offset()+first, high=Math.min(m.offset()+m.rows(),low+a.count());
        int total=m.count();
        String range=total==0?"0":(low+1)+"–"+high;
        String full=range+" / "+total;
        int space=a.page(2)-a.page(1)-5;
        String arrow=low>0?"‹ ":"";
        if (f.width(arrow+full)<=space) range=full;
        if (f.width(arrow+range)>space) arrow=low>0?"‹":"";
        String[] labels={
                m.mode()==COMPARE?say("back_jobs"):say("back_map"),
                arrow+range,
                high<total?say("next"):say("top"),
                say(switch(m.mode()) { case CREW->"skills";case SKILLS->"next_skills";default->"settings"; })};
        if (high>=total && low==0) labels[2]="";
        for(int i=0;i<4;i++) {
            if(labels[i].isEmpty()) continue;
            bar(a.page(i),a.page(i+1),a.tail(),labels[i],i==1 && low==0?SOFT:BLUE,false);
        }
    }

    void draw(TableSearch<?> search) {
        var b=a.b();
        var view=m.mode();
        g.fill(0,b.top(),b.map(),b.bottom(),BLACK);
        header(g,f,b,m.report(),a.tight() && view==REVIEW
                ? say(open(m.role())==0 ? "review_name" : "short_assignment") : m.title(),b.fact(mx,my));
        navigation(search);
        g.fill(a.left(),a.head(),a.end(),a.start()-1,STROKE);
        int hover=a.column(view,mx);
        for (int j=0;j<a.cols(view);j++) {
            String name=heading(j);
            int x=a.edge(view,j), w=a.size(view,j);
            if (hover==j && my>=a.head() && my<a.start()) g.fill(x,a.head(),x+w,a.start()-1,SELECTED);
            if (j>0 && view==CREW) {
                duty(j,name,x,w);
            } else if (j>0 && view==SKILLS && !name.isEmpty() && w<f.width(name)+9) {
                SkillTable.heading(g,f,m.skill(m.firstSkill()+j-1),x+w/2,a.head()+(a.row()-18)/2,w);
            } else {
                if (view==COMPARE && j==1 && w<f.width(name)+6 && m.trade()!=null) name=say("skill");
                cell(j,a.head(),name,SOFT);
            }
        }
        int over=a.at(mx,my,first), y=a.start();
        if (view==REVIEW) {
            review(0,y,m.confirmation().id(),m.confirmation().name(),m.confirmation().level());
            summary(peer(y+a.row(),true));
        } else {
            for(int i=first;i<m.rows() && i<first+a.count();i++,y+=a.row()) {
                line(i,y,i==m.selected(),i==over);
                if (view==JOBS) job(i,y,m.roles().get(i));
                else worker(i,y,m.staff().people().get(i));
            }
            if (view==CREW) key(y+3);
            if (view==COMPARE && m.free() && !m.waiting() && m.rows()>0) {
                summary(peer(y+(y+a.row()+2<=a.tail()?2:0),false));
            }
        }
        var sheet=m.panel(b.compact());
        inspector(g,f,b,sheet,mx,my,0,-1);
        var current=switch (view) { case JOBS->TownPlan.Choice.JOBS; case COMPARE, SKILLS->TownPlan.Choice.SKILLS;
            default->TownPlan.Choice.CREW; };
        int pick=b.tool(mx,my);
        footer(g,f,b,false,current,pick,List.of(),List.of());
        if (pick>=0) g.renderComponentTooltip(f,List.of(t("tool."+tool(false,pick).key)),mx,my);
        else if (b.primary(mx,my) && b.compact()) g.renderComponentTooltip(f,sheet.describe(),mx,my);
        else if (view!=REVIEW && mx>=a.page(1) && mx<a.page(2) && my>=a.tail() && my<b.bottom() && m.count()>0)
            g.renderComponentTooltip(f,List.of(t("full_count",m.offset()+first+1,
                    m.offset()+Math.min(first+a.count(),m.rows()),m.count())),mx,my);
        else if (mx>=b.map() && my>=b.firstRow()) {
            int i=b.item(mx,my,sheet.lines().size(),0);
            if(i>=0) {
                var detail=sheet.lines().get(i);
                g.renderComponentTooltip(f,List.of(Component.literal(detail.label()+"   "+detail.value())),mx,my);
            }
        } else if (hover>=0 && my>=a.head() && my<a.start()) {
            var tip=heading(hover);
            if (view==CREW && hover>0)
                g.renderComponentTooltip(f,List.of(Component.literal(tip),t("order_sort")),mx,my);
            else if (!tip.isBlank()) g.renderComponentTooltip(f,List.of(Component.literal(tip)),mx,my);
        } else if (over>=0 && over<m.rows() && view!=REVIEW) {
            var lines=new ArrayList<Component>();
            if (view==JOBS) {
                var r=m.roles().get(over);
                lines.add(SkillTable.trade(r.trade()));
                var t=m.jobs().entry(r.trade());
                if (t!=null) lines.add(Component.literal(skillName(t.skill())+"   /   "+room(t.room())+"   /   "+goods(t.product())));
            } else {
                var r=m.staff().people().get(over);
                if (view==CREW && hover>0) lines.addAll(WorkerTable.describe(r,hover-1,m.staff().header().mayEdit()));
                else {
                    lines.add(Component.literal(SkillTable.name(r)+"  /  "+status(r,m.free())));
                    if (view==SKILLS && hover>0) {
                        int slot=m.firstSkill()+hover-1;
                        if (slot<r.cells().size()) lines.add(SkillTable.words("level",SkillTable.skill(m.skill(slot)),
                                m.level(r,slot),r.cells().get(slot).learning()));
                    }
                }
            }
            g.renderComponentTooltip(f,lines,mx,my);
        }
    }
}
