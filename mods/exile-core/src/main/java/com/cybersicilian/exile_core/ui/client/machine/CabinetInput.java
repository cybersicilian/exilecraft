package com.cybersicilian.exile_core.ui.client.machine;

import java.util.HashMap;
import java.util.Map;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/** The same targets are used for the drawing, mouse, wheel, keyboard and narration. */
final class CabinetInput {
    static final MachineRows.Paint PRINTED = (g,x,y,lit) -> {};
    record Hit(Area area, Cell cell, @Nullable Part part, int detent) {
        boolean over(double x,double y) { return area.has(x,y); }
        boolean actionable() { return cell.click()!=null || cell.right()!=null || cell.shift()!=null; }
    }
    private record Grip(Hit hit,int button,int initial,double x,double y,long from) {}

    final InstrumentMotion motion;
    final Consumer<MachinePanels.Act> send;
    private Grip held;
    private record Pending(int requested, long retryAt) {}
    private final Map<String,Pending> pending = new HashMap<>();
    private int ignoredButton=-1;

    CabinetInput(InstrumentMotion motion,Consumer<MachinePanels.Act> send) {
        this.motion=motion;
        this.send=send;
    }

    static Cell cell(Area box,Component text,@Nullable Component info,@Nullable Runnable act) {
        return new Cell(box.w(),text,info,act,null,null,PRINTED);
    }

    private static int reading(MachinePanel p,Part part) {
        var v=InstrumentMotion.setting(p,part.key());
        return v==null?-1:v.chosen();
    }

    void sync(MachinePanel p) {
        pending.entrySet().removeIf(e -> reading(p,motion.layout.get(e.getKey()))==e.getValue().requested());
        if (held!=null && reading(p,held.hit().part())!=held.initial()) {
            ignoredButton=held.button();
            cancel();
        }
    }

    private boolean waiting(Part part,long now) {
        var request=pending.get(part.bind());
        return request!=null && now<request.retryAt();
    }

    boolean press(Hit hit,MachinePanel p,int button,double x,double y,long now) {
        if (hit==null || held!=null || !hit.actionable() || hit.part()==null) return false;
        var part=hit.part();
        if (button!=0 && (button!=1 || part.kind()!=Kind.SELECTOR)) return false;
        ignoredButton=-1;
        if (waiting(part,now)) {
            ignoredButton=button;
            return true;
        }
        if (part.kind()==Kind.CRANK && !InstrumentMotion.crank(p)) return false;
        held=new Grip(hit,button,reading(p,part),x,y,now);
        motion.press(part,now);
        return true;
    }

    boolean drag(int button,double x,double y) {
        if (held==null || held.button()!=button) return false;
        var part=held.hit().part();
        double dx=x-held.x(),dy=y-held.y();
        double r=motion.resistance(part);
        double displacement=switch (part.kind()) {
            case CRANK -> (dx-dy)*.1;
            case SELECTOR -> (dy+dx*.5)*.1;
            default -> (dy/part.area().h())*6;
        };
        if (hypot(dx,dy)>2) motion.resist(part,tanh(displacement)*(1-r*.45));
        return true;
    }

    boolean release(MachinePanel p,int button,double x,double y,long now) {
        if (button==ignoredButton) { ignoredButton=-1;return true; }
        if (held==null || held.button()!=button) return false;
        Grip grip=held;
        var hit=grip.hit();
        var part=hit.part();
        var box=part.area();
        cancel();
        double dx=x-grip.x(),dy=y-grip.y();
        boolean moved=hypot(dx,dy)>3;
        if (now-grip.from()>5000 || reading(p,part)!=grip.initial()) return true;
        if (part.kind()==Kind.BUTTON || part.kind()==Kind.CRANK) {
            if (!hit.over(x,y) || hit.cell().click()==null) return true;
            if (part.kind()==Kind.BUTTON) motion.sound(part,Event.RELEASE,now);
            hit.cell().click().run();
            return true;
        }
        if (!box.has(x,y) && (x<box.x()-5 || x>box.end()+5 || y<box.y()-9 || y>box.bottom()+9)) return true;
        if (!moved) return activate(hit,button==1,false,now);
        var setting=InstrumentMotion.setting(p,part.key());
        if (setting==null) return true;
        double d=part.kind()==Kind.SELECTOR ? dy+dx*.5 : dy;
        double distance=part.kind()==Kind.SELECTOR ? box.h() : abs(part.travel().reach());
        if (abs(d)<distance*(.14+.24*motion.resistance(part))) return true;
        int n=setting.options().size();
        double fraction=part.travel().position(setting.chosen(),n)+d/distance;
        int step=part.travel().closest(fraction,n);
        if (step==setting.chosen()) step=clamp(step+(d>0?1:-1),0,n-1);
        choose(p,part,step,now);
        return true;
    }

    boolean gripped() { return held!=null; }
    void cancel() { held=null; motion.release(); }
    void choose(MachinePanel p,Part part,int value,long now) {
        var s=InstrumentMotion.setting(p,part.key());
        if (s==null || waiting(part,now)) return;
        int target=floorMod(value,s.options().size());
        if (target==s.chosen()) return;
        pending.put(part.bind(),new Pending(target,now+650));
        send.accept(new MachinePanels.Act(p.at(),MachinePanels.SETTING,s.id(),target));
    }

    boolean activate(Hit hit,boolean secondary,boolean shifted,long now) {
        if (hit==null) return false;
        Runnable action=hit.cell().action(secondary,shifted);
        if (action==null) return false;
        if (hit.part()==null) motion.sound(Event.PRESS,now);
        else if (hit.part().kind()==Kind.BUTTON || hit.part().kind()==Kind.CRANK) {
            motion.press(hit.part(),now);
            motion.release();
            if (hit.part().kind()==Kind.BUTTON) motion.sound(hit.part(),Event.RELEASE,now);
        }
        action.run();
        return true;
    }

    Hit choice(MachinePanel p,Part part,MachinePanel.Setting s,int detent,Area a,java.util.function.LongSupplier time) {
        int n=s.options().size();
        int next=detent<0?(s.chosen()+1)%n:detent;
        var option=s.options().get(s.chosen());
        var label=switch(part.kind()) {
            case LEVER -> motion.notes.name("run_hold",s.label());
            case SELECTOR -> motion.notes.name("selector",s.label());
            case TOGGLE -> motion.notes.name("toggle",s.label());
            default -> s.label();
        };
        var name=FittingNames.join(label,option);
        var hint=detent==s.chosen()?tr("tab.selected"):tr("action.next",s.options().get(next));
        if (part.kind()==Kind.TOGGLE && (s.id().equals("feed") || s.id().equals("eject")))
            hint=tr("hardware."+s.id()+"."+s.chosen()).copy().append(" ").append(hint);
        var entry=new Cell(a.w(),name,hint,() -> choose(p,part,next,time.getAsLong()),
                part.kind()==Kind.SELECTOR?() -> choose(p,part,s.chosen()-1,time.getAsLong()):null,null,PRINTED);
        return new Hit(a,entry,part,detent);
    }
}
