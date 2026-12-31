package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInput.cell;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Inspect the live mechanism and its fitted dials using the open cabinet's samples and clock.
 * Index zero is the drive. Spare panels repeating the drive need no duplicate selector. */
final class WallView {
    private static final Area MAIN=new Area(11,29,311,290);
    private final PanelWall.Tile tile;
    private final MachinePlates.Plate.Aim aim;
    private int selected;
    private boolean opening=true;
    private PanelMeters meters;

    WallView(PanelWall.Tile tile,MachinePlates.Plate.Aim aim) {
        this.tile=tile;
        this.aim=aim;
    }

    // A fitted cell is not a gauge index. One bank may carry several gauges.
    // Only choose an initial view. A refresh must leave the player's tab alone.
    MachinePage openAt(DisplayPlan plan,MachinePage page) {
        if (!opening) return page;
        opening=false;
        if (tile.operator()) return page;
        return switch (plan.bay(tile.index())) {
            case DRIVE -> MachinePage.WALL;
            case GAUGES -> {
                selected=dial(aim,count()-1);
                yield MachinePage.WALL;
            }
            case STOCK,CYCLE -> MachinePage.PROCESS;
            case STATE -> MachinePage.CHECKS;
            case VENT -> page;
        };
    }

    static int dial(MachinePlates.Plate.Aim aim,int count) {
        if (count<=0) return 0;
        if (aim==null) return 1;
        double x=aim.u()*PlateFrame.W,y=aim.v()*PlateFrame.H;
        int best=1;
        double dist=Double.POSITIVE_INFINITY;
        for(int i=0;i<count;i++) {
            var seat=ConsoleFace.dialBox(count,i);
            double d=Math.hypot(seat.cx()-x,seat.cy()-y);
            if (d<dist) {
                best=i+1;
                dist=d;
            }
        }
        return best;
    }

    void observe(MachinePanel panel) {
        meters=new PanelMeters(panel);
        if (selected>=count()) selected=0;
    }

    int count() { return 1+Math.min(MachinePlates.MAX_GAUGES,meters.count()); }
    int selected() { return selected; }

    boolean scroll(int delta) {
        int next=Math.clamp(selected+delta,0,count()-1);
        if (next==selected) return false;
        selected=next;
        return true;
    }

    static Area row(int index,int count) {
        int height=Math.min(112,MAIN.h()/count);
        return new Area(326,MAIN.y()+(MAIN.h()-height*count)/2+height*index,190,height-2);
    }

    void draw(CabinetInk ink,InstrumentMotion motion,MachinePanel panel,List<Hit> hits) {
        instrument(ink,motion,panel,selected,MAIN);
        for (int i=0;i<count();i++) {
            int index=i;
            var box=row(i,count());
            ink.die(i==selected?InstrumentSprite.DOWN:InstrumentSprite.TAB,box);
            int side=Math.min(68,box.h()-16);
            var icon=new Area(box.x()+10,box.y()+(box.h()-side)/2,side,side);
            instrument(ink,motion,panel,i,icon);
            var label=i==0?tr("wall.drive"):meters.plate(i-1).name();
            var value=i==0?InstrumentMotion.status(panel):Component.literal(meters.plate(i-1).figure());
            int width=box.end()-icon.end()-22;
            double center=icon.end()+6+width*.5;
            int color=i==selected?CabinetInk.CREAM:0x301a0b;
            ink.text(label,center,box.cy()-9,width,12,color);
            ink.text(value,center,box.cy()+8,width,13,color);
            var help=i==0?panel.state().why():motion.notes.gauge(null,panel.gauges().get(i-1));
            var name=label.copy().append(" · ").append(value);
            if (selected==i) name.append(" · ").append(tr("tab.selected"));
            hits.add(new Hit(box,cell(box,name,help,()->selected=index),null,-1));
        }
    }

    private void instrument(CabinetInk ink,InstrumentMotion motion,MachinePanel panel,int index,Area box) {
        if (index>0) {
            int i=index-1;
            var travel=PlateMotion.gaugePart(motion.layout,i).travel();
            if (box==MAIN) PanelMeters.mounted(ink,box,meters.plate(i),travel,motion.gauge(i));
            else PanelMeters.distant(ink,box,travel,motion.gauge(i));
            return;
        }
        ink.die(RackSprite.FASCIA,box.x(),box.y(),box.w(),box.h());
        double scale=Math.min((box.w()-8.)/160,(box.h()-8.)/112);
        ink.clip(box);
        ink.push(box.cx()-80*scale,box.cy()-56*scale,scale,scale);
        MachineDrive.mechanism(ink,motion.rig,motion.phase(),motion.moving(),
                MachineDrive.stocked(panel.flow().in()),MachineDrive.stocked(panel.flow().out()),InstrumentMotion.fault(panel));
        ink.pop();
        ink.unclip();
    }
}
