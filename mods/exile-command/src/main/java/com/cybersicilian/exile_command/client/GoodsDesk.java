package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView.Good;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import static org.lwjgl.glfw.GLFW.*;

/** Read-only charter supply navigation. A merchant or a command post still owns trade orders. */
final class GoodsDesk {
    private final TacticalScreen s;
    private final JobsTab jobs;
    private final GoodsRoute route=new GoodsRoute(r -> SupplyTable.query(r.id()));
    private final TableIntent<Good,String> intent=new TableIntent<>(Good::id);
    private HallLayout layout;
    private GoodsSheet drawn;
    private UUID town;
    private boolean details;

    GoodsDesk(TacticalScreen screen,JobsTab jobs) { s=screen; this.jobs=jobs; }
    boolean enabled() { return !details && s.ground!=null && s.ground.desk(); }
    TableSearch<Good> search() { return route.find; }
    void enter() {
        details=false;
        drawn=null;
        intent.reset();
        if (enabled()) {
            bind();
            if (jobs.directory(town)==null && SkillsTab.canPost()) JobsTab.ask();
        }
    }
    void close() { route.leave(); details=false; drawn=null; }
    void inspect(String id) { if (enabled()) { bind(); route.inspect(id); } }
    boolean returnFromDetails() {
        if (!details) return false;
        enter();
        return true;
    }
    private void bind() {
        town=s.townPage.camp.survey().town();
        route.enter(town);
    }
    private GoodsSheet sheet() { return GoodsSheet.of(route.current(),jobs.directory(town)); }
    private List<Good> rows() { return route.read(TownLayer.view().goods(),layout); }
    void draw(GuiGraphics g,Font f,int mx,int my) {
        bind();
        layout=new HallLayout(new TownFrame(s.width,s.height));
        var rows=rows();
        drawn=sheet();
        intent.paint(rows,route.first(),layout.count(),layout.at(mx,my,route.first()),mx,my);
        new GoodsView(layout,route,g,f,mx,my).draw(s.townPage.camp.survey(),rows,drawn);
    }
    private boolean ready() {
        return enabled() && layout!=null && layout.b().width()==s.width && layout.b().height()==s.height
                && town.equals(s.townPage.camp.survey().town());
    }
    private void announce() { TownInk.announce(sheet().panel(route.wanted()).describe()); }
    private void move(int index) {
        rows();
        if (route.move(index,layout)) { drawn=null;announce(); }
    }
    private void page(int direction) {
        rows();
        if (route.page(direction,layout)) { drawn=null;announce(); }
    }
    private void details() {
        if (route.current()!=null) s.townPage.highlightGood(route.current().id());
        details=true;
        route.find.blur();
    }
    private void action() {
        rows();
        if (drawn==null || !drawn.equals(sheet())) {
            s.toast(TownInk.word("pick_again"));
            return;
        }
        var target=drawn;
        drawn=null;
        route.find.blur();
        switch(target.next()) {
            case INPUT -> { route.follow(target.target()); rows(); announce(); }
            case JOB -> s.townPage.staff(target.target());
            case PLAN, STATIONS -> s.townPage.advice(target.row());
            case DETAILS -> details();
            case ALL -> { route.all();rows();announce(); }
        }
    }
    private void filter() { route.toggle(); rows(); drawn=null;announce(); }
    private void back() {
        if (route.back()) { drawn=null; rows(); announce(); }
        else s.townPage.back();
    }
    private void tool(TownPlan.Choice c) {
        if (c==null || c==TownPlan.Choice.GOODS) return;
        s.townPage.close();
        if (c==TownPlan.Choice.TOOLS) s.ground.plans();
        else s.ground.choose(c);
    }
    void click(double x,double y,int button) {
        if (!ready() || button<0 || button>1) return;
        var b=layout.b();
        if (button==0 && b.tool(x,y)>=0) { tool(TownDesk.tool(false,b.tool(x,y)));return; }
        if (button==0 && b.fact(x,y)>=0) { tool(TownPlan.FIGURES.get(b.fact(x,y)));return; }
        if (button==0 && b.primary(x,y)) { action();return; }
        if (x<layout.left() || x>=layout.end()) return;
        if (y>=b.top() && y<layout.head()) {
            if (x>=layout.find()) route.find.start();
            else if (x>=layout.middle()) filter();
            return;
        }
        if (y>=layout.tail() && y<b.bottom()) {
            switch(layout.control(x)) {
                case 0 -> back();
                case 1 -> page(-1);
                case 2 -> page(1);
                case 3 -> details();
            }
            return;
        }
        var rows=rows();
        int index=layout.at(x,y,route.first());
        if (index<0 || index>=rows.size() || !intent.accept(index,rows.get(index))) return;
        if (index==route.index() && (button==1 || drawn!=null)) action();
        else { route.find.blur();move(index); }
    }
    void scroll(double delta) {
        if (delta==0 || !ready()) return;
        rows();
        move(route.index()+(delta<0?1:-1));
    }
    void key(int key) {
        if (!ready()) return;
        if (key>=GLFW_KEY_1 && key<=GLFW_KEY_8) { tool(TownDesk.tool(false,key-GLFW_KEY_1)); return; }
        var rows=rows();
        if (key==GLFW_KEY_PAGE_DOWN || key==GLFW_KEY_PAGE_UP) {
            page(key==GLFW_KEY_PAGE_DOWN?1:-1);
            return;
        }
        int by=TableWindow.step(key,layout.count());
        if (by!=0) { move(route.index()+by);return; }
        switch(key) {
            case GLFW_KEY_HOME -> move(0);
            case GLFW_KEY_END -> move(rows.size()-1);
            case GLFW_KEY_ESCAPE,GLFW_KEY_LEFT -> back();
            case GLFW_KEY_RIGHT,GLFW_KEY_ENTER,GLFW_KEY_KP_ENTER -> action();
            case GLFW_KEY_U -> filter();
            case GLFW_KEY_I -> details();
            case GLFW_KEY_K -> tool(TownPlan.Choice.PAINT);
            case GLFW_KEY_N -> tool(TownPlan.Choice.BUILD);
            case GLFW_KEY_Z -> tool(TownPlan.Choice.ZONES);
        }
    }
}
