package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TownView.Good;
import com.cybersicilian.exile_command.net.WorkDirectory.Roll;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import static com.cybersicilian.exile_command.client.HallSheet.goods;
import static com.cybersicilian.exile_command.client.HallSheet.say;
import static com.cybersicilian.exile_command.client.TownDesk.*;
import static com.cybersicilian.exile_command.client.TownInk.label;

/** The first three columns always mean the same thing. At small sizes estimated rates stay in the inspector. */
record GoodsView(HallLayout a, GoodsRoute route, GuiGraphics g, Font f, int mx, int my) {
    private void bar(int x,int end,int y,String s,int ink,boolean active) {
        TownDesk.bar(g,f,a,mx,my,x,end,y,s,ink,active);
    }
    private static String heading(int col) {
        return say(switch(col) {
            case 0->"supply_good";
            case 1->"supply_stock";
            case 2->"supply_gap";
            case 3->"supply_make";
            default->"supply_use";
        });
    }
    private void cell(int col,int y,String text,int ink) {
        int available=a.supplyEdge(col+1)-a.supplyEdge(col)-8;
        int align=col==0?0:Math.max(0,available-f.width(text));
        label(g,f,text,a.supplyEdge(col)+4+align,y+(a.row()-9)/2,available,ink);
    }
    private void row(Good r,int y,boolean selected,boolean over) {
        g.fill(a.left(),y,a.end(),y+a.row()-1,selected?SELECTED:over?STROKE:SLATE);
        if (selected) g.fill(a.left(),y,a.left()+2,y+a.row()-1,GOLD);
        cell(0,y,goods(r.id()),selected?GOLD:TEXT);
        cell(1,y,Integer.toString(r.stock()),TEXT);
        cell(2,y,r.supply()>0?"! "+r.supply():"—",r.supply()>0?ORANGE:SOFT);
        if (!a.tight()) cell(3,y,SupplyTable.rate(r.madeTenths()),BLUE);
        if (a.wide()) cell(4,y,SupplyTable.rate(r.usedTenths()),BLUE);
    }
    void draw(Roll roll,List<Good> rows,GoodsSheet sheet) {
        var b=a.b();
        int first=route.first(),end=Math.min(first+a.count(),rows.size());
        g.fill(0,b.top(),b.map(),b.bottom(),BLACK);
        header(g,f,b,roll,say(b.compact()?"tool.goods":"supply_title"),b.fact(mx,my));
        String count=rows.isEmpty()?"0":(first+1)+"–"+end+"/"+rows.size();
        bar(a.left(),a.middle(),b.top(),count,GOLD,false);
        bar(a.middle(),a.find(),b.top(),say(route.gaps()?"supply_every":"supply_filter"),GOLD,route.gaps());
        bar(a.find(),a.end(),b.top(),route.find.title(say("search")),BLUE,route.find.typing());
        g.fill(a.left(),a.head(),a.end(),a.start()-1,STROKE);
        for (int col=0;col<a.bands();col++) cell(col,a.head(),heading(col),SOFT);
        int hover=a.at(mx,my,first);
        for (int i=first;i<end;i++) row(rows.get(i),a.start()+(i-first)*a.row(),i==route.index(),i==hover);
        if (rows.isEmpty()) label(g,f,say("supply_empty"),a.left()+5,a.start()+5,a.width()-10,SOFT);
        bar(a.left(),a.page(1),a.tail(),say(route.nested()?"supply_back":route.inspecting()?"supply_shift":"back_map"),BLUE,false);
        if (first>0) bar(a.page(1),a.page(2),a.tail(),say("supply_previous"),BLUE,false);
        boolean more=end<rows.size();
        if (more) bar(a.page(2),a.page(3),a.tail(),say("next"),BLUE,false);
        bar(a.page(3),a.end(),a.tail(),say("supply_details"),BLUE,false);
        var panel=sheet.panel(route.wanted());
        inspector(g,f,b,panel,mx,my,0,-1);
        int pick=b.tool(mx,my);
        footer(g,f,b,false,TownPlan.Choice.GOODS,pick,List.of(),List.of());
        if (pick>=0) g.renderComponentTooltip(f,List.of(t("tool."+tool(false,pick).key)),mx,my);
        else if (b.primary(mx,my) || b.item(mx,my,panel.lines().size(),0)>=0)
            g.renderComponentTooltip(f,panel.describe(),mx,my);
        else if (hover>=0 && hover<rows.size()) g.renderComponentTooltip(f,SupplyTable.describe(rows.get(hover)),mx,my);
        else if (mx>=a.left() && mx<a.end() && my>=a.head() && my<a.start())
            g.renderComponentTooltip(f,List.of(t("supply_legend")),mx,my);
    }
}
