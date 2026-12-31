package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** The lamp, fault and tabs stay still while the process or ledger changes below them. */
final class CabinetHeader {
    private final MachinePanel panel;
    private final List<Hit> targets=new ArrayList<>();
    private final List<MachinePage> tabs;
    private final Area lamp, sign;
    private final Component reading;
    private final MachinePage selected;
    private final boolean warning;
    private final int services;

    private static boolean primary(MachinePage p) {
        return p==MachinePage.WORK || p==MachinePage.PORTS || p==MachinePage.SETUP;
    }

    private static final int RAIL=TabRail.SIDE;
    private final TabRail rail;
    TabRail rail() { return rail; }

    CabinetHeader(MachinePanel panel, InstrumentMotion motion, MachinePage page, List<MachinePage> tabs,
                  int width,int height,Consumer<MachinePage> select,Runnable locate,Runnable controller,Runnable close) {
        this.panel=panel;
        this.tabs=tabs;
        selected=tabs.contains(page)?page:MachinePage.WORK;
        lamp=motion.layout.get("state").area();
        int primary=(int)tabs.stream().filter(CabinetHeader::primary).count();
        int start=507-primary*49;
        sign=new Area(205,2,start-206,22);
        warning=InstrumentMotion.fault(panel);
        var state=panel.state();
        var kind=InstrumentMotion.status(panel);
        var why=state.why();
        var full=why.getString().isBlank()?kind:tr("hardware.status",kind,why);
        var run=InstrumentMotion.setting(panel,"run");
        if (run!=null && run.chosen()==1) reading=kind;
        else if (why.getContents() instanceof TranslatableContents t && t.getArgs().length==1
                && (t.getKey().endsWith("fe_short") || t.getKey().endsWith("argon_short"))
                && String.valueOf(t.getArgs()[0]).matches("[0-9]{1,12}"))
            reading=Component.translatable(t.getKey(),number(Long.parseLong(t.getArgs()[0].toString())));
        else if (warning && !why.getString().isBlank()) reading=why;
        else if (InstrumentMotion.crank(panel) && state.kind()==MachinePanel.Kind.WORKING) reading=kind;
        else if (InstrumentMotion.crank(panel) && state.kind()==MachinePanel.Kind.IDLE && !why.getString().isBlank()) reading=why;
        else reading=full;
        var tag=new Area(21,2,152,22);
        targets.add(new Hit(tag,cell(tag,panel.name(),tr("hardware.where",panel.at().toShortString()),controller),null,-1));
        targets.add(new Hit(lamp,cell(lamp,full,tr("action.show"),locate).pointing(state.at()),null,-1));
        var fault=cell(sign,full,tr("action.show"),locate).withItem(state.wanted()).pointing(state.at());
        targets.add(new Hit(sign,fault,null,-1));
        services=tabs.size()-primary;
        rail=TabRail.fit(services,width,height);
        int key=0,row=0;
        for (var tab:tabs) {
            Area a=primary(tab) ? new Area(start+49*key++,2,48,22)
                    : rail.key(row++);
            var name=tab.label().copy();
            if (selected==tab) name.append(" · ").append(tr("tab.selected"));
            targets.add(new Hit(a,cell(a,name,tab.description(panel),()->select.accept(tab)),null,-1));
        }
        var x=new Area(508,7,14,15);
        targets.add(new Hit(x,cell(x,tr("action.close"),null,close),null,-1));
    }

    void draw(CabinetInk ink,List<Hit> hits) {
        ink.die(TITLE,21,2);
        ink.lettering(panel.name(),97,12.45,ink.compact()?142:136,ink.em(12.1,14),LETTER,!ink.compact());
        if (warning) ink.die(HALO,lamp.cx()-19,lamp.cy()-15,38,30);
        ink.die(warning?FAULT:InstrumentMotion.running(panel)?READY:OFF,lamp);
        ink.die(ANNUNCIATOR,sign);
        // A duplicated process description can force two lines into a single
        // row of pixels. Retain the fault cause, and the full text on focus.
        double room=sign.w()-16, em=ink.em(10.6,13.5);
        var state=reading;
        if (!warning && InstrumentMotion.running(panel) && (ink.font.width(state)+1)*em>room*8)
            state=InstrumentMotion.status(panel);
        if (ink.compact() || ink.font.width(state)*.8<=sign.w()-18)
            ink.lettering(state,sign.cx(),sign.cy()-.33,room,em,warning?LIT:CREAM,!ink.compact());
        else ink.pair(state,sign.cx(),sign.cy()-.24,sign.w()-17,15.6,warning?LIT:CREAM);
        if (rail.horizontal()) shelf(ink);
        else if (services>0) column(ink);
        for (int i=0;i<tabs.size();i++) {
            var tab=tabs.get(i);
            var a=targets.get(3+i).area();
            boolean active=tab==selected;
            if (!primary(tab)) {
                if (rail.horizontal()) key(ink,a,tab,active);
                else selector(ink,a,tab,active);
                continue;
            }
            ink.die(active?DOWN:TAB,a);
            ink.lettering(tab.label(),a.cx(),a.cy()-(active?1:1.8),a.w()-7,ink.em(10.3,13.5),active?CREAM:0x291205,active && !ink.compact());
        }
        ink.text("×",515,14,8.3,8.7,LETTER);
        hits.addAll(targets);
    }

    // One selector track with a bronze index. Keep the page order for the keyboard
    // and narrator identical to the pack even though the three frequent actions sit above.
    private void column(CabinetInk ink) {
        int x=-RAIL+1,h=services*rail.pitch()+20;
        ink.frame(LEDGER,x,26,RAIL+4,h);
        for (int y:new int[]{31,21+h}) {
            ink.die(SCREW,x+3,y-3.5,7,7);
            ink.die(SCREW,-7,y-3.5,7,7);
            ink.die(ROD,-51,y-2.65,39,5.3);
            // The drawer hangs on two knuckles just inside the door seam.
            ink.tile(1,y-3,10,6,0xff150c06);
            ink.die(PIPE,.1,y-3.35,11.5,6.7);
        }
        int span=h-20;
        ink.tile(x+5,36,4.8,span,0xff110b08);
        ink.tile(x+6.2,36,1.5,span,0xff9a6329);
        ink.tile(x+6.2,36,.53,span,0xfff8cb78);
        ink.tile(x+8,36,.83,span,0xff4e311c);
    }
    private static void selector(CabinetInk ink,Area a,MachinePage tab,boolean active) {
        double cx=a.x()+14,cy=a.cy();
        int shade=active?0xffffd470:0xffc39661;
        if (active) {
            ink.die(DOWN,a.x()+5,a.y()+.7,a.w()-3,a.h()-1.4);
            ink.pivot(a.x()+3.4,cy,-90);
            ink.die(CURSOR,a.x()-.85,cy-5.5,8.5,11);
            ink.pop();
        } else {
            ink.tile(a.x()+2,cy-.35,3,.7,0xffbd9557);
            ink.tile(a.x()+10,a.bottom()-.7,a.w()-13,.57,0xff563923);
        }
        mark(ink,tab,cx,cy-(active?1:0),ink.em(8.8,10.5)/5,shade);
        Component label=ink.font.width(tab.label())<37?tab.label():tab.compact();
        ink.lettering(label,a.x()+41.7,cy-(active?1:0),40.5,ink.em(10.15,13),active?CREAM:LETTER,false);
    }

    private static void mark(CabinetInk ink,MachinePage tab,double cx,double cy,double pitch,int shade) {
        int[] rows=tab.mark.rows();
        for(int y=0;y<5;y++)for(int x=0;x<5;x++) if ((rows[y]&(1<<x))!=0)
            ink.tile(cx+(x-2.5)*pitch,cy+(y-2.5)*pitch,pitch,pitch,shade);
    }

    private void shelf(CabinetInk ink) {
        int top=-rail.extraY();
        ink.frame(LEDGER,1,top,InstrumentBook.WIDTH-2,-top+2);
        for (int x:new int[]{8,InstrumentBook.WIDTH-9}) {
            for (int y:new int[]{top+7,-6}) ink.die(SCREW,x-3.5,y-3.5,7,7);
            ink.die(ROD,x-2.5,top+14,5,-top-28);
        }
    }

    private static void key(CabinetInk ink,Area a,MachinePage tab,boolean active) {
        double x=a.x()+1,y=a.y()+1,w=a.w()-2,h=a.h()-2;
        ink.die(active?DOWN:TAB,x,y,w,h);
        int dark=active?CREAM:0x2d160a;
        double cy=a.cy()-(active?.35:1.15);
        Component label=ink.font.width(tab.label())*1.52<=w-12?tab.label():tab.compact();
        // Each key has one punched emblem and one baseline, never a mixture of
        // inline icons, centred words and empty slots along a crowded rail.
        mark(ink,tab,a.cx(),cy-7.75,1.79,active?0xffffcf6e:0xff8c491c);
        ink.lettering(label,a.cx(),cy+4.42,w-12.5,ink.em(11.8,12.95),dark,false);
        if (active) {
            ink.tile(a.cx()-w*.31,a.bottom()-4.4,w*.62,1.4,0xffffc056);
            ink.tile(a.cx()-w*.19,a.bottom()-4.4,w*.38,.7,0xfffff2be);
        }
    }
}
