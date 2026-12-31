package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.DisplayKeys;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.Channel;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Operating;
import com.cybersicilian.exile_core.multiblock.panel.DisplayView;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;

/** Keeps the same inertial response and phase law as the real cabinet. This local
 * adapter is only for drawing. It carries neither a lever hit target nor an address. */
final class DisplayMotion {
    InstrumentBook book;
    InstrumentBook.Rig rig;
    DisplayView view;
    Plate plate;
    PlateMotion motion;
    PanelShape shape;
    Kind kind;
    boolean moving;
    List<DisplayKeys.Key<Page>> pages=List.of();
    List<DisplayKeys.Key<Channel>> wires=List.of();
    private double down=Double.NEGATIVE_INFINITY, bounce, time;
    private boolean channel;
    private InstrumentBook.Clip click;
    double press(boolean wire) { return channel==wire?bounce:0; }

    void feedback(double now,Consumer<InstrumentBook.Clip> play) {
        if (click!=null && now-down<4) play.accept(click);
        click=null;
        double q=(now-down)/time;
        bounce=q>=1 || q<0 || !Double.isFinite(q)?0:Math.sin(Math.PI*Math.sqrt(q));
    }

    static InstrumentBook.Rig resolve(InstrumentBook book,String title) {
        int marker=title.indexOf(".multiblock.");
        if (marker>0) return book.find(title.substring(0,marker)+":"+title.substring(marker+".multiblock.".length()),"");
        return book.host("",title,"");
    }

    void sample(InstrumentBook book,Direction front,DisplayView next,double now) {
        if (view==next && this.book==book && plate.face()==front) return;
        var r=next.link().reading();
        String title=r==null?"":r.title();
        var rig=resolve(book,title);
        var era=r==null?Era.MILL:r.era();
        boolean reset=motion==null || this.book!=book || this.rig!=rig || view.link().tuned()!=next.link().tuned()
                || plate.era()!=era || !plate.glance().title().equals(title);
        // The only way a saved detent changes is a confirmed local adjustment.
        // A wire going live or a changed AUTO assignment never presses a button.
        if(view!=null && !view.tuning().equals(next.tuning()) && this.book==book && plate.face()==front) {
            channel=view.tuning().channel()!=next.tuning().channel();
            down=now;
            var material=InstrumentMotion.material(book,rig,era);
            time=Math.clamp(2.8+1.8*material.weight(),2.6,6.5);
            click=material.sounds().get(channel?InstrumentBook.Event.SNAP:InstrumentBook.Event.CLICK);
        }
        this.book=book;
        this.rig=rig;
        view=next;
        pages=DisplayKeys.pages(view);
        wires=DisplayKeys.wires(view);
        shape=PanelShape.display(front,next.joins());
        if (r==null) {
            motion=null;
            moving=false;
            kind=Kind.IDLE;
            plate=new Plate(BlockPos.ZERO,front,era,List.of(),Mount.FULL);
            return;
        }
        kind=switch (r.operation()) {
            case WORKING -> Kind.WORKING;
            case STARVED -> Kind.STARVED;
            case HOT -> Kind.HOT;
            case BLOCKED -> Kind.BLOCKED;
            default -> Kind.IDLE;
        };
        var gauges=r.dials().stream().map(d -> new MachinePanel.Gauge(
                d.kind(), Items.AIR, d.fill(),d.value(),d.unit(),d.label())).toList();
        var sample=new Glance(kind,r.progress(),r.stock(),r.drive().reverse()?1:0,title);
        plate=new Plate(BlockPos.ZERO,front,era,gauges,Mount.FULL,Lever.NONE,sample);
        if (reset) motion=new PlateMotion(book,rig,plate,now);
    }

    // A normalized readiness gauge is already a public server measurement.
    // Do not extrapolate a competing percentage alongside its engraved figure.
    double stroke() {
        var r=view.link().reading();
        if(r==null) return 0;
        return r.drive().recovery()?r.dials().getFirst().fill():motion.progress();
    }

    boolean alert() { return PlateMotion.fault(kind); }

    void tick(double now,Consumer<InstrumentBook.Clip> sound) {
        if (motion==null) return;
        var drive=view.link().reading().drive();
        moving=motion.update(plate,kind,drive.moving(),now,drive.period(),drive.began(),sound);
    }
}
