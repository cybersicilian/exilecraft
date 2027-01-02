package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Fault;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.multiblock.panel.UpgradePage;
import com.cybersicilian.exile_core.multiblock.panel.UpgradePage.Entry;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** The cabinet owns selection, tooltips, keyboard navigation, narration and world highlighting. */
final class UpgradeTable {
    private static final String[] AGES={"Primitive","Brass","Bronze","Steel","Cobalt","Duratium"};
    private static final int AGE=52,RANGE=34,POWER=51,STATUS=68,ON=27,PRIORITY=25,PIN=17;
    private final Font font;
    private final int width,title;
    private final UpgradePage view;
    private final Consumer<MachinePanels.Act> send;
    private final BiConsumer<BlockPos,Component> locate;

    UpgradeTable(Font font,int width,UpgradePage view,Consumer<MachinePanels.Act> send,
                 BiConsumer<BlockPos,Component> locate) {
        this.font=font;
        this.view=view;
        this.width=width;
        this.title=width-AGE-RANGE-POWER-STATUS-ON-PRIORITY-PIN;
        this.send=send;
        this.locate=locate;
    }

    List<Row> rows() {
        var rows=new ArrayList<Row>();
        rows.add(new Row(null,List.of(head(title,"Upgrade"),head(AGE,"Age"),head(RANGE,"Dist."),
                head(POWER,"Power"),head(STATUS,"Status"),head(ON,"Use"),head(PRIORITY,"Rank"),head(PIN,"At"))));
        for (int i=0;i<view.entries().size();i++) rows.add(entry(i,view.entries().get(i)));
        String direct=view.direct()+" direct";
        String space=view.used()+" / "+view.capacity()+" remote slots";
        String detail=direct+"    "+space;
        if (view.entries().isEmpty()) rows.add(line("No connected tools. Fit an assembly or trace the link.",null));
        rows.add(line(detail+"    "+view.total()+" installed",null));
        if (view.feedback()!=UpgradePage.Feedback.NONE) {
            var message=switch (view.feedback()) {
                case DENIED -> "Access changed. Check build permission at both ends.";
                case STALE -> "The selection changed. Choose the current fitting.";
                default -> "The link is unavailable. Check the host and branch.";
            };
            rows.add(line(message,null));
        } else if (view.fault()!=Fault.NONE) {
            Component why=Component.literal(fault(view.fault()));
            rows.add(line("!   "+why.getString()+"     "+view.faultAt().toShortString(),
                    ()->locate.accept(view.faultAt(),why)));
        }
        int last=UpgradePage.last(view.total());
        if (last>0) rows.add(new Row(null,List.of(
                label(58,"< Previous",view.page()>0?()->turn(-1):null),
                label(width-116,"Page "+(view.page()+1)+" / "+(last+1),null),
                label(58,"Next >",view.page()<last?()->turn(1):null))));
        return rows;
    }

    private void turn(int delta) {
        send.accept(new MachinePanels.Act(view.host(),UpgradePage.PAGE,Long.toString(view.ticket()),view.page()+delta));
    }

    private Row entry(int index,Entry e) {
        String grade=AGES[e.age()];
        String reading=power(e.watts());
        String distance=e.distance()<0?"—":e.distance()==0?"Here":e.distance()+"b";
        String report=e.fault()!=Fault.NONE?fault(e.fault()):e.working()?"Working":
                e.state()==Status.WAITING?"Fitted":pretty(e.state().name());
        Component name=Component.literal(e.name());
        Component where=Component.literal("Locate "+e.name()+" · "+e.at().toShortString()+" "+e.face().getSerializedName());
        Component hint=name.copy().append(" · "+grade+" · "+
                (e.distance()<0?"Link unavailable":e.distance()==0?"Direct mount":e.distance()+" blocks along the route"))
                .append("\n"+(e.watts()<0?"No power meter":reading+" · Last 20 ticks")+" · "+report)
                .append("\n").append(where);
        String key=view.ticket()+"/"+index;
        Runnable pin=()->locate.accept(e.at(),name);
        Runnable toggle=e.adjustable()?()->send.accept(new MachinePanels.Act(view.host(),UpgradePage.ENABLE,key,e.enabled()?0:1)):null;
        Runnable priority=e.adjustable()?()->send.accept(new MachinePanels.Act(view.host(),UpgradePage.PRIORITY,key,(e.priority()+1)%4)):null;
        String mode=e.enabled()?"On":"Off";
        String access=e.adjustable()?"":" · Read only";
        var use=Component.literal((e.enabled()?"Disable ":"Enable ")+e.name()+access);
        var rank=Component.literal(e.name()+" · Power priority "+e.priority()+" of 3 · 3 is highest"+access);
        return new Row(null,List.of(
                new Cell(title,name,hint,pin,null,null,(g,x,y,lit)->{
                    ground(g,x,y,title,lit);
                    CabinetType.column(g,font,name,x+1,y,title-4,ink(Dusk.GILT_HI));
                }).pointing(e.at()),
                reading(AGE,grade,hint),reading(RANGE,distance,hint),reading(POWER,reading,hint),
                status(e,report,hint),button(ON,mode,use,toggle),button(PRIORITY,"P"+e.priority(),rank,priority),
                new Cell(PIN,where,where,pin,null,null,(g,x,y,lit)->{
                    ground(g,x,y,PIN,lit);
                    int c=ink(Dusk.GILT_HI);
                    g.fill(x+2,y+9,x+15,y+10,c);
                    g.fill(x+8,y+3,x+9,y+16,c);
                    g.fill(x+5,y+6,x+12,y+13,c);
                    g.fill(x+6,y+7,x+11,y+12,ink(Dusk.PANEL));
                    g.fill(x+8,y+9,x+9,y+10,c);
                }).pointing(e.at())));
    }

    static String power(double watts) {
        if (!Double.isFinite(watts) || watts<0) return "—";
        if (watts==0) return "0 W";
        if (watts<.1) return "<0.1 W";
        if (watts>=1000) return String.format(Locale.ROOT,"%.2f kW",watts/1000);
        return String.format(Locale.ROOT,watts<10?"%.1f W":"%.0f W",watts);
    }

    private static String pretty(String raw) {
        return raw.substring(0,1)+raw.substring(1).replace('_',' ').toLowerCase(Locale.ROOT);
    }

    static String fault(Fault f) {
        return switch (f) {
            case UNLINKED -> "Reconnect conduit";
            case CONTESTED -> "Separate owners";
            case OVER_RANGE -> "Extend with a distributor";
            case NEEDS_SUPPORT -> "Support the line";
            case NEEDS_DISTRIBUTOR -> "Add a distributor";
            case BLOCKED -> "Clear the work face";
            case WRONG_HOST -> "Incompatible host";
            case NEEDS_HARDWARE -> "Check hardware";
            case WRONG_GRADE -> "Raise the rack grade";
            case FULL -> "Add connector capacity";
            case CONTROL -> "Check control link";
            case UNLOADED -> "Branch unloaded";
            case RECHECK -> "Checking link";
            case OFF -> "Disabled";
            case NONE -> "Connected";
        };
    }

    private Cell status(Entry e,String report,Component hint) {
        var state=Component.literal(report);
        boolean stopped=e.fault()==Fault.OFF || e.state()==Status.PAUSED;
        boolean fault=e.fault()!=Fault.NONE && !stopped;
        String symbol=stopped?"II":fault?"!":e.working()?">":"·";
        return new Cell(STATUS,state,hint,null,null,null,(g,x,y,lit)->{
            g.drawString(font,symbol,x+1,y+5,ink(fault?0xffa47c:Dusk.HEADING),false);
            CabinetType.column(g,font,state,x+10,y,STATUS-11,ink(Dusk.TEXT));
        });
    }
    private static int ink(int color) { return DuskArt.opaque(color); }
    private static void ground(GuiGraphics g,int x,int y,int w,boolean lit) {
        if (lit) g.fill(x,y,x+w-1,y+18,ink(Dusk.BUTTON_LIT));
    }
    private Cell head(int w,String text) {
        Component label=Component.literal(text);
        return new Cell(w,label,null,(g,x,y,lit)->CabinetType.inline(g,font,label,x+1,y+5,w-3,ink(Dusk.HEADING),false));
    }
    private Cell reading(int w,String label,Component hint) {
        var name=Component.literal(label);
        return new Cell(w,name,hint,null,null,null,(g,x,y,lit)->
                CabinetType.inline(g,font,name,x+1,y+5,w-3,ink(Dusk.TEXT),false));
    }
    private Row line(String label,@Nullable Runnable action) {
        return new Row(null,List.of(label(width,label,action)));
    }
    private Cell label(int w,String label,@Nullable Runnable action) {
        return button(w,label,Component.literal(label),action);
    }
    private Cell button(int w,String label,Component spoken,@Nullable Runnable action) {
        var text=Component.literal(label);
        return new Cell(w,spoken,spoken,action,null,null,(g,x,y,lit)->{
            ground(g,x,y,w,lit && action!=null);
            CabinetType.inline(g,font,text,x+1,y+5,w-2,ink(action!=null?Dusk.GILT_HI:Dusk.TEXT),false);
        });
    }
}
