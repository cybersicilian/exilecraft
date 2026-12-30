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

    CabinetHeader(MachinePanel panel, InstrumentMotion motion, MachinePage page, List<MachinePage> tabs,
                  Consumer<MachinePage> select,Runnable locate,Runnable controller,Runnable close) {
        this.panel=panel;
        this.tabs=tabs;
        selected=tabs.contains(page)?page:MachinePage.WORK;
        lamp=motion.layout.get("state").area();
        int start=511-Math.clamp(tabs.size()*43,132,222);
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
        int used=0;
        int units=tabs.stream().mapToInt(tab->weight(tab,tabs.size())).sum();
        for(int i=0;i<tabs.size();i++) {
            var tab=tabs.get(i);
            int left=start+used*(511-start)/units;
            used+=weight(tab,tabs.size());
            var a=new Area(left,2,start+used*(511-start)/units-left,22);
            var name=tab.label().copy();
            if (selected==tab) name.append(" · ").append(tr("tab.selected"));
            targets.add(new Hit(a,cell(a,name,tab.description(panel),()->select.accept(tab)),null,-1));
        }
        var x=new Area(511,8,12,13);
        targets.add(new Hit(x,cell(x,tr("action.close"),null,close),null,-1));
    }

    void draw(CabinetInk ink,List<Hit> hits) {
        ink.die(TITLE,21,2);
        ink.text(panel.name(),97,12.45,133,12.1,LETTER);
        if (warning) ink.die(HALO,lamp.cx()-19,lamp.cy()-15,38,30);
        ink.die(warning?FAULT:InstrumentMotion.running(panel)?READY:OFF,lamp);
        ink.die(ANNUNCIATOR,sign);
        if (ink.font.width(reading)*.8<=sign.w()-18)
            ink.text(reading,sign.cx(),sign.cy()-.33,sign.w()-18,9.4,warning?LIT:CREAM);
        else ink.pair(reading,sign.cx(),sign.cy()-.24,sign.w()-17,15.6,warning?LIT:CREAM);
        for(int i=0;i<tabs.size();i++) {
            var tab=tabs.get(i);
            var a=targets.get(3+i).area();
            boolean active=tab==selected;
            ink.die(active?DOWN:TAB,a);
            int colour=active?CREAM:0x291205;
            Component label=tabs.size()>6?tab.compact():tab.label();
            if (a.w()>=17 && ink.font.width(label)*.55+4<=a.w())
                ink.lettering(label,a.cx(),a.cy()-(active?1.4:2),a.w()-(tabs.size()>=6?5:9),9.1,colour,active);
            else {
                int[] mask=tab.mark.rows();
                double pitch=Math.min(1.9,(a.w()-3)/5.);
                for (int r=0;r<5;r++) for (int c=0;c<5;c++) if ((mask[r]&(1<<c))!=0)
                    ink.tile(a.cx()+(c-2.5)*pitch,a.cy()-1.5+(r-2.5)*pitch,pitch,pitch,0xff000000|colour);
            }
        }
        ink.text("×",517,14,8.3,8.7,LETTER);
        hits.addAll(targets);
    }

    private static int weight(MachinePage tab,int size) {
        if (size<=5) return 1;
        if (size>=8 && tab.service==null && tab!=MachinePage.WORK) return 4;
        return Math.clamp(tab.compact().getString().length()+3,7,11);
    }
}
