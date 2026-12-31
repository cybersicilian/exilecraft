package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory.Catalog;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_command.client.HallSheet.*;
import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.TownInk.label;
import static org.lwjgl.glfw.GLFW.*;

/** Search the same column order the server uses. Filtering does not touch the roster's name or availability. */
final class SkillPicker {
    record Entry(int slot, String id, String name, String trades) {
        String key() { return name+" "+id+" "+trades; }
        String detail() { return trades.isEmpty()?name:name+"   /   "+trades; }
    }
    private final Catalog index;
    private final List<Entry> all;
    private final TableSearch<Entry> filter=new TableSearch<>(Entry::key,this::first);
    private int selected, top;
    private List<Entry> painted=List.of();
    private int start;
    private HallLayout layout;

    SkillPicker(Catalog index, String active) {
        this.index=index;
        var rows=new java.util.ArrayList<Entry>();
        for (int i=0;i<index.skills().size();i++) {
            String key=index.skills().get(i);
            String related=index.trades().stream().filter(t->key.equals(t.skill())).map(t->tradeName(t.id())).sorted()
                    .collect(java.util.stream.Collectors.joining(", "));
            rows.add(new Entry(i,key,skillName(key),related));
        }
        rows.sort(Comparator.comparing(Entry::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Entry::id));
        all=List.copyOf(rows);
        for (int i=0;i<all.size();i++) if(all.get(i).id().equals(active)) selected=i;
        filter.start();
        announce();
    }

    static boolean supports(Catalog index, SkillNetwork.Book book) {
        if(index==null || index.skills().isEmpty() || book==null || !index.town().equals(book.header().query().town())) return false;
        int offset=book.header().query().group()*SkillNetwork.WIDTH;
        return offset>=0 && offset+book.skills().size()<=index.skills().size()
                && index.skills().subList(offset,offset+book.skills().size()).equals(book.skills())
                && Math.ceilDiv(index.skills().size(),SkillNetwork.WIDTH)==book.header().groups();
    }
    boolean matches(Catalog current) {
        return current!=null && current.town().equals(index.town()) && current.skills().equals(index.skills());
    }
    private List<Entry> rows() {return filter.rows(all);}
    private void first() {top=selected=0;announce();}
    private void announce() {
        TownInk.announce(List.of(t("pick_skill"),rows().isEmpty()?t("no_rows"):Component.literal(rows().get(selected).detail())));
    }
    private void move(int to) {
        if(rows().isEmpty()) return;
        selected=Math.clamp(to,0,rows().size()-1);
        announce();
    }
    void scroll(double delta) {if(delta!=0)move(selected+(delta>0?-1:1));}
    boolean typed(char c) {return filter.typed(c);}
    boolean empty() { return rows().isEmpty(); }
    void reset() { filter.clear();filter.start(); }

    int chosen() {
        if(painted!=rows() || selected<start || layout==null || selected>=start+layout.count() || selected>=painted.size())
            return -1;
        return painted.get(selected).slot();
    }
    int click(HallLayout a, double x,double y) {
        if (!a.equals(layout) || painted!=rows()) return -1;
        int i=a.at(x,y,start);
        return i>=0 && i<painted.size()?painted.get(i).slot():-1;
    }
    void key(int key) {
        int n=layout==null?1:layout.count();
        switch(key) {
            case GLFW_KEY_UP -> move(selected-1);
            case GLFW_KEY_DOWN -> move(selected+1);
            case GLFW_KEY_HOME -> move(0);
            case GLFW_KEY_END -> move(rows().size()-1);
            case GLFW_KEY_PAGE_UP -> move(selected-n);
            case GLFW_KEY_PAGE_DOWN -> move(selected+n);
            default -> filter.key(key,net.minecraft.client.gui.screens.Screen.hasControlDown());
        }
    }

    private Sheet summary(HallSheet m) {
        if (painted.isEmpty()) return new Sheet(say("no_rows"),"",List.of(),say("pick_empty"),say("reset"));
        var entry=painted.get(selected);
        var facts=new java.util.ArrayList<Line>();
        if (m.person()!=null) facts.add(new Line(say("resident"),SkillTable.name(m.person()),GOLD));
        var detail=entry.trades().isEmpty()?say("field_only"):say("pick_jobs");
        if (!entry.trades().isEmpty()) for (String job:entry.trades().split(", ")) {
            if (facts.size()>=6) break;
            facts.add(new Line(say("trade"),job,TEXT));
        }
        return new Sheet(entry.name(),detail,facts,say("pick_note"),say("show_skill"));
    }

    void draw(HallLayout a, HallSheet m, GuiGraphics g, Font f, int mx,int my) {
        layout=a;
        painted=rows();
        start=top=a.reveal(top,painted.size(),selected);
        int x=a.left(), right=a.end(), width=a.width(), h=a.row(), head=a.b().top();
        int split=x+Math.min(170,Math.max(98,width*2/5));
        g.fill(0,head,a.b().map(),a.b().bottom(),BLACK);
        header(g,f,a.b(),m.report(),m.title(),a.b().fact(mx,my));
        var sheet=summary(m);
        inspector(g,f,a.b(),sheet,mx,my,0,-1);
        int pick=a.b().tool(mx,my);
        footer(g,f,a.b(),false,TownPlan.Choice.SKILLS,pick,List.of(),List.of());
        label(g,f,say("pick_skill"),x+3,head+(a.bar()-9)/2,split-x-8,GOLD);
        g.fill(split,head+2,right,head+a.bar()-2,SELECTED);
        label(g,f,filter.title(say("search")),split+4,head+(a.bar()-9)/2,right-split-8,TEXT);
        g.fill(x,a.head(),right,a.start()-1,STROKE);
        label(g,f,painted.size()==1?say("skill"):say("pick_count",painted.size()),x+3,a.head()+(h-9)/2,split-x-6,TEXT);
        label(g,f,say("pick_jobs"),split+3,a.head()+(h-9)/2,right-split-6,TEXT);
        int over=a.at(mx,my,top);
        int y=a.start();
        for (int i=top;i<Math.min(top+a.count(),painted.size());i++,y+=h) {
            var row=painted.get(i);
            g.fill(x,y,right,y+h-1,i==selected?SELECTED:i==over?STROKE:i%2==0?EVEN:SLATE);
            if(i==selected)g.fill(x,y,x+2,y+h-1,GOLD);
            SkillTable.heading(g,f,row.id(),x+12,y+(h-18)/2,Math.min(h,18));
            label(g,f,row.name(),x+23,y+(h-9)/2,split-x-25,i==selected?GOLD:TEXT);
            String jobs=row.trades().isEmpty()?"—":row.trades();
            if (f.width(jobs)>right-split-6) {
                String[] names=jobs.split(", ");
                if(names.length>1) jobs=names[0]+" +"+(names.length-1);
            }
            label(g,f,jobs,split+3,y+(h-9)/2,right-split-6,SOFT);
        }
        if (painted.isEmpty()) for(String note:wrap(f,say("pick_empty"),width-6,(a.tail()-y)/12)) {
            label(g,f,note,x+3,y+3,width-6,SOFT);
            y+=12;
        }
        int tail=a.tail()+(a.bar()-9)/2;
        label(g,f,say("pick_back"),x+3,tail,width/2-6,BLUE);
        if(!painted.isEmpty()) {
            String where=(selected+1)+" / "+painted.size();
            label(g,f,where,right-f.width(where)-3,tail,f.width(where),TEXT);
        }
        if (pick>=0) g.renderComponentTooltip(f,List.of(t("tool."+tool(false,pick).key)),mx,my);
        else if(a.b().primary(mx,my)) g.renderComponentTooltip(f,sheet.describe(),mx,my);
        else if (over>=0 && over<painted.size())
            g.renderComponentTooltip(f,List.of(Component.literal(painted.get(over).detail())),mx,my);
    }
}
