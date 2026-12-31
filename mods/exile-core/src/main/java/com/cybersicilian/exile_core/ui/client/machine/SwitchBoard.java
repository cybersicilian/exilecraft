package com.cybersicilian.exile_core.ui.client.machine;

import java.util.ArrayList;
import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.ui.client.machine.CabinetInput.Hit;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The hand can test resistance and cross stops. Only a matching snapshot seats the fitting. */
final class SwitchBoard {
    private final InstrumentMotion motion;
    private final RackLayout.Bay bay;
    private final LongSupplier clock;
    private final Consumer<MachinePanels.Act> send;
    private final Map<String,MediumSurface> windows=new HashMap<>();
    private final Map<String,SwitchMotion> handles=new LinkedHashMap<>();
    private final Map<Hit,SwitchGesture> regions=new IdentityHashMap<>();
    private final Map<String,Request> pending=new HashMap<>();
    private record Request(int target,long until) {}
    private record Grip(SwitchGesture gesture,int button,int from,int limit,double x,double y,long at) {
        boolean valid() {
            var a=gesture.channel();
            return a.value()==from && a.max()==limit && gesture.handle().binding.enabled();
        }
    }
    private Grip grip;
    private double angle,sweep;
    private int ghost=-1;
    private RackLayout.Panel<SwitchMotion> panel;
    private ServiceLayout.Drawing casting;
    ServiceLayout.Drawing casting() { return casting; }
    private List<SwitchMotion> drawer=List.of();

    SwitchBoard(InstrumentMotion motion,LongSupplier clock,Consumer<MachinePanels.Act> send,RackLayout.Bay bay) {
        this.bay=bay;
        this.motion=motion;
        this.clock=clock;
        this.send=send;
    }

    void observe(MachinePanel p,boolean audible) {
        windows.clear();
        var order=new LinkedHashMap<String,SwitchMotion>();
        long now=clock.getAsLong();
        for (var spec:motion.fittings) {
            var binding=SwitchBinding.resolve(spec,p);
            if (binding==null) continue;
            for (var axis:binding.axes()) {
                var wait=pending.get(axis.key());
                if (wait!=null && (axis.value()==wait.target() && !axis.key().equals("action.stroke")
                        || axis.key().equals("action.stroke") && !binding.enabled() || now>=wait.until()))
                    pending.remove(axis.key());
            }
            var h=handles.get(spec.id());
            if (h==null) h=new SwitchMotion(motion,binding);
            else h.observe(binding,now,audible && visible(h));
            order.put(spec.id(),h);
            var surface=motion.book.media().select(p.era(),motion.rig.id(),spec.shape().id(),spec.id(),"");
            if (!surface.source().isEmpty())
                windows.put(spec.id(),MediumSurface.resolve(surface,p,true));
        }
        handles.clear();
        handles.putAll(order);
    }

    /** Resolve duties before arranging a page. Building a temporary all-device page
     * here would invalidate a live grip when the same handle was on a later page. */
    void assigned(ServiceRack tasks) {
        drawer=handles.values().stream()
                .filter(h->!tasks.placed(ServiceTab.SourceKind.CONTROL,h.binding.spec().id())).toList();
        arrange(panel==null?0:panel.page());
        if (grip!=null) {
            var g=grip.gesture();
            if (!visible(g.handle()) || !grip.valid())cancel();
        }
    }

    int pages() { return panel.pages(); }
    int page() { return panel.page(); }
    boolean exists() { return !drawer.isEmpty(); }

    boolean gripped() { return grip!=null; }
    private final List<SwitchMotion> front = new ArrayList<>();

    private boolean visible(SwitchMotion h) {
        if(handles.get(h.binding.spec().id())!=h) return false;
        if (!front.isEmpty()) return front.contains(h);
        if (panel!=null) for (var mount:panel.entries()) if (mount.value()==h) return true;
        return false;
    }
    void arrange(int requested) {
        var bank=DrawerBank.fit(drawer,h->h.binding.spec().span(),h->h.binding.spec().id(),
                ServiceTab.SourceKind.CONTROL,requested,bay,motion.windows);
        panel=bank.panel();
        casting=bank.drawing();
        regions.clear();
    }
    void cancel() {
        if (grip!=null) grip.gesture().handle().release();
        grip=null;
        ghost=-1;
        sweep=0;
    }
    void leave() {
        front.clear();
        cancel();
        for (var h:handles.values()) h.cover(false,0);
        regions.clear();
    }
    void advance(double dt,long now) {
        if (grip!=null && now-grip.at()>5000) cancel();
        for (var h:handles.values()) h.advance(dt,now);
        pending.values().removeIf(r->now>=r.until());
    }

    void draw(InstrumentCanvas ink,List<Hit> hits,long now) {
        front.clear();
        regions.clear();
        for (var entry:panel.entries()) {
            fit(ink,hits,now,entry.value(),entry.tile(),witness(entry.value()));
        }
    }

    void beginFront() {
        front.clear();
        regions.clear();
    }

    /** Use the actual binding even on the small front plate. A target button is not a toggle. */
    SwitchMotion control(String key) { return handles.get(key); }

    void show(InstrumentCanvas ink,List<Hit> hits,long now,SwitchMotion h,InstrumentBook.Area tile) {
        show(ink,hits,now,h,tile,witness(h));
    }

    MediumSurface witness(SwitchMotion h) { return windows.get(h.binding.spec().id()); }

    void show(InstrumentCanvas ink,List<Hit> hits,long now,SwitchMotion h,InstrumentBook.Area tile,MediumSurface mark) {
        front.add(h);
        fit(ink,hits,now,h,tile,mark);
    }

    private void fit(InstrumentCanvas ink,List<Hit> hits,long now,SwitchMotion h,InstrumentBook.Area tile,MediumSurface mark) {
        var b=h.binding;
        var plane=RackLayout.Plane.fit(tile,b.spec().scale());
        boolean drag=grip!=null && grip.gesture().handle()==h && ghost>=0;
        Component line=drag?tr("switch.test",grip.gesture().channel().format().apply(ghost)):caption(h,now);
        ControlMark.print(ink,tile,b.title(),line,mark,
                drag || h.armed(now)?CabinetInk.LIT:CabinetInk.CREAM);
        RackPlate.annotation(ink,tile,motion.notes.forDevice(b.spec().shape().id()));
        attach(ink,hits,h,plane,drag,now,false);
    }

    /** No duplicate name strip on a common casting. The same gesture regions and
     * narrator information remain available on every mounted control. */
    void station(WorldInk ink,List<Hit> hits,SwitchMotion h,RackLayout.Plane plane,long now) {
        front.add(h);
        attach(ink,hits,h,plane,grip!=null && grip.gesture().handle()==h && ghost>=0,now,true);
    }

    private void attach(InstrumentCanvas ink,List<Hit> hits,SwitchMotion h,RackLayout.Plane plane,boolean drag,long now,boolean station) {
        if(grip!=null && grip.gesture().handle()==h && !grip.gesture().plane().equals(plane)) {
            cancel();
            drag=false;
        }
        var b=h.binding;
        if(station)ControlMark.witness(ink,windows.get(b.spec().id()),plane);
        plane.enter(ink);
        if(!station) ControlSeat.fit(ink,motion.skin,b.spec().shape());
        SwitchArt.draw(ink,h,drag?grip.gesture().axis():-1,ghost);
        ink.pop();
        for (var region:SwitchGesture.regions(h,plane)) {
            var g=station && region.box().equals(plane.tile())
                    ?new SwitchGesture(h,plane,region.axis(),region.sub(),GripPlane.contact(region.shape(),plane)):region;
            var a=g.channel();
            // A reading and the action always remain accessible. The die's
            // mechanical name appears on inspection, never on all nearby plates.
            var topic=motion.notes.name(g.shape().id(),b.title());
            var label=FittingNames.join(FittingNames.join(topic,a.label()),a.reading());
            var medium=windows.get(b.spec().id());
            if (medium!=null && medium.known()) label=FittingNames.join(label,medium.name());
            var hint=drag && station && grip.gesture().axis()==g.axis()
                    ?tr("switch.test",a.format().apply(ghost)):motion.notes.with(hint(g,now),g.shape().id());
            var cell=new Cell(g.box().w(),label,hint,b.enabled()?()->tap(g,false,false):null,
                    b.enabled() && !a.moment() && b.spec().target()<0?()->tap(g,true,false):null,
                    b.enabled() && a.numeric()?()->tap(g,false,true):null,CabinetInput.PRINTED);
            var hit=new Hit(g.box(),cell,null,g.sub());
            regions.put(hit,g);
            hits.add(hit);
        }
    }

    private static Component caption(SwitchMotion h,long now) {
        var b=h.binding;
        // The common Run and Hold buttons already have a name and a pilot.
        // Never hide the destination of a custom or inverted binding.
        var axis=b.main();
        if(axis.key().equals("setting.run") &&
                (b.spec().shape()==Shape.START && b.spec().target()==0 ||
                 b.spec().shape()==Shape.STOP && b.spec().target()==1))return null;
        if(axis.max()==1 && (axis.key().equals("setting.feed") || axis.key().equals("setting.eject")))
            return tr(axis.value()==0?"mode.open":"mode.closed");
        return switch(b.spec().shape()) {
            case START,STOP -> axis.format().apply(b.spec().target());
            case THUMBWHEELS -> axis.key().equals("adjust.take_size") && axis.value()!=axis.max()
                    && b.spec().title().equals("exile_core.machine.dial.adjust.take_size")?null:axis.reading();
            case RESET -> h.armed(now)?tr("switch.confirm"):b.main().reading();
            case LIMITS -> tr("switch.bounds",b.main().value(),b.axes().get(1).value());
            case MIXTURE -> tr("switch.mix",b.main().value(),b.axes().get(1).value(),b.axes().get(2).value());
            default -> b.main().reading();
        };
    }

    private static Component hint(SwitchGesture g,long now) {
        var a=g.channel();
        if (!g.handle().binding.enabled()) return tr("switch.unavailable");
        if (g.shape()==Shape.RESET) return tr(g.handle().armed(now)?"switch.reset_help":"switch.cover_help");
        if (a.moment()) return tr("switch.stroke_help");
        if (g.shape()==Shape.THUMBWHEELS) return tr("switch.digit_help",g.multiplier());
        if (a.numeric()) return tr(g.shape()==Shape.FINE_TUNE?"switch.fine_help":"switch.range_help",
                a.format().apply(g.step(false)),a.format().apply(g.step(true)));
        return tr("action.next",a.format().apply(g.activate(false,false)));
    }

    private boolean waiting(SwitchGesture g,long now) {
        var wait=pending.get(g.channel().key());
        return wait!=null && now<wait.until();
    }

    boolean press(Hit hit,int button,double x,double y) {
        var g=regions.get(hit);
        if (g==null) return false;
        var now=clock.getAsLong();
        if (grip!=null || !visible(g.handle()) || !g.handle().binding.enabled() || waiting(g,now) || button==1 && hit.cell().right()==null) return true;
        grip=new Grip(g,button,g.channel().value(),g.channel().max(),x,y,now);
        g.handle().press(g.sub(),now);
        angle=g.angle(x,y);
        sweep=0;
        return true;
    }
    boolean drag(int button,double x,double y,boolean coarse) {
        if (grip==null || grip.button()!=button) return false;
        var g=grip.gesture();
        if (g.shape().turn()) {
            double next=g.angle(x,y);
            sweep=RotaryDrive.advance(angle,next,sweep);
            angle=next;
        }
        if(!g.channel().moment()) {
            boolean moved=hypot(x-grip.x(),y-grip.y())>1.2 || abs(sweep)>.1;
            ghost=moved?target(g,x,y,coarse):-1;
        }
        return true;
    }
    private int target(SwitchGesture g,double x,double y,boolean coarse) {
        return g.target(grip.x(),grip.y(),x,y,grip.button()==1,coarse,sweep);
    }
    boolean release(int button,double x,double y,boolean coarse) {
        if (!drag(button,x,y,coarse)) return false;
        var g=grip.gesture();
        int value=target(g,x,y,coarse);
        long now=clock.getAsLong();
        boolean valid=now-grip.at()<5000 && grip.valid() && g.plane().tile().has(x,y)
                && (g.channel().numeric() || g.box().has(x,y));
        cancel();
        if (valid) submit(g,value,now);
        return true;
    }
    private void submit(SwitchGesture g,int value,long now) {
        var h=g.handle();
        var a=g.channel();
        if (!visible(h) || !h.binding.enabled() || waiting(g,now)) return;
        if (g.shape()==Shape.RESET) {
            if (!h.armed(now)) { h.cover(true,now);return; }
            if (h.lid()<.8) return;
            h.cover(false,now);
        }
        if (a.value()==value && !a.moment() || value<0 || value>a.max()) return;
        pending.put(a.key(),new Request(value,now+650));
        send.accept(a.command().apply(value));
    }
    private void click(SwitchGesture g,int value) {
        long now=clock.getAsLong();
        if (grip!=null || waiting(g,now) || !g.handle().binding.enabled()) return;
        g.handle().press(g.sub(),now);
        g.handle().release();
        submit(g,value,now);
    }
    private void tap(SwitchGesture g,boolean reverse,boolean coarse) { click(g,g.activate(reverse,coarse)); }
    boolean wheel(Hit hit,int by,boolean coarse) {
        var g=regions.get(hit);
        if (g==null || g.channel().moment() || g.handle().binding.spec().target()>=0) return false;
        click(g,g.bump(by,coarse));
        return true;
    }
    boolean key(Hit hit,int key,boolean coarse) {
        var g=regions.get(hit);
        if (g==null) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER -> tap(g,false,coarse);
            case GLFW.GLFW_KEY_SPACE -> tap(g,hit.cell().right()!=null,coarse);
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_DOWN -> {
                return wheel(hit,key==GLFW.GLFW_KEY_UP?1:-1,coarse);
            }
            case GLFW.GLFW_KEY_HOME,GLFW.GLFW_KEY_END -> {
                if (!g.channel().numeric()) return false;
                click(g,g.handle().binding.limit(g.axis(),key==GLFW.GLFW_KEY_HOME?0:g.channel().max()));
            }
            default -> { return false; }
        }
        return true;
    }
}
