package com.cybersicilian.exile_core.ui.client.machine;

import net.minecraft.network.chat.Component;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.smooth;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Presentation clock. Opposing a handle may move it a little. Only a new authoritative reading
 * can latch a switch, make a completion sound, advance the pen or start a working stroke.
 */
final class InstrumentMotion {
    private static final double EPSILON = 1e-5;
    final InstrumentBook book;
    final Layout layout;
    final Rig rig;
    final WindowBook.Plan windows;
    final FaceGlass glass;
    final Material body;
    final EraKit.Pattern style;
    final ConsoleSkin skin;
    final InspectionNotes notes;
    final List<InstrumentRack.Dial> gauges;
    final List<ControlRack.Switch> fittings;
    private final Consumer<Clip> audio;
    private final Map<Event, Long> allowed = new EnumMap<>(Event.class);
    private final Map<String, InstrumentResponse> responses = new HashMap<>();
    private MachinePanel panel;
    private final InstrumentDrive drive;
    private long frameAt, shiftedAt, lastPress, lastSeat, lastFitting;
    private int fittedSlot=-1;
    private InstrumentResponse pressure;
    private int previousCount;
    private String held = "";

    InstrumentMotion(InstrumentBook book, Rig rig, MachinePanel panel, long now, Consumer<Clip> audio) {
        this.book = book;
        this.layout = book.layouts().get(rig.layout());
        this.rig = rig;
        windows=book.windows().forRig(rig.id());
        glass=new FaceGlass(book,rig,panel.era(),0);
        this.audio = audio;
        style=book.craft().select(panel.era(),rig.id());
        skin=book.housing().select(panel.era(),rig.id()).skin();
        body=material(book,rig,panel.era());
        gauges=book.rack().forRig(rig.id()).stream().map(style::fit).toList();
        fittings=book.controls().forRig(rig.id()).stream().map(s->style.fit(s,book.materials())).toList();
        notes=new InspectionNotes(this);
        notes.observe(panel);
        frameAt = now;
        lastSeat = shiftedAt = now - 5000;
        this.panel = panel;
        drive = new InstrumentDrive(rig,layout.get("progress").travel(),reading(panel),now);
        sample(panel, now, true, false);
    }

    static Material material(InstrumentBook book,Rig rig,MachinePanel.Era era) {
        var style=book.craft().select(era,rig.id());
        String material=style.equipped() || rig.material().equals("era") ? style.base().material() : rig.material();
        return book.materials().get(material);
    }

    static void play(Clip clip) {
        var mc = Minecraft.getInstance();
        if (mc == null || mc.getSoundManager() == null || clip.volume() <= 0) return;
        BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.parse(clip.sound())).ifPresent(sound ->
                mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, clip.pitch(), clip.volume())));
    }

    Material material(Part part) { return book.materials().getOrDefault(part.travel().material(), body); }
    void sound(Part part, Event event, long now) { sound(material(part), event, now); }
    void sound(Event event, long now) { sound(body, event, now); }
    void sound(InstrumentRack.Dial dial, long now) {
        if (dial.silent()) return;
        sound(dial.part(),dial.event(),dial.sound(),now);
    }
    void sound(Part part,Event event,Clip clip,long now) {
        if (clip==null) { sound(part,event,now); return; }
        if (now<allowed.getOrDefault(event,Long.MIN_VALUE)) return;
        allowed.put(event,now+clip.restMs());
        audio.accept(clip);
    }
    private void sound(Material material, Event event, long now) {
        if (now < allowed.getOrDefault(event, Long.MIN_VALUE)) return;
        var clip = material.sounds().get(event);
        allowed.put(event, now + clip.restMs());
        audio.accept(clip);
    }

    static MachinePanel.Setting setting(MachinePanel p, String key) {
        for (var v : p.settings()) if (v.id().equals(key) && v.options().size() > 1) return v;
        return null;
    }

    static boolean crank(MachinePanel p) {
        return !p.flow().in().isEmpty() && p.flow().in().getFirst().allows(MachinePanel.Buffer.STROKE);
    }

    static Component status(MachinePanel p) {
        var run=setting(p,"run");
        if (run!=null && run.chosen()==1) return run.options().get(1);
        return MachineRows.tr("state."+p.state().kind().id());
    }

    static boolean running(MachinePanel p) {
        var run = setting(p,"run");
        return (run == null || run.chosen() == 0) && p.state().kind() == MachinePanel.Kind.WORKING;
    }

    static boolean fault(MachinePanel p) {
        return switch (p.state().kind()) {
            case STARVED, BLOCKED, HOT -> true;
            default -> false;
        };
    }

    static double rpm(Clock source,MachinePanel.Gauge v,boolean reverse) {
        if (v==null) return 0;
        if (source==Clock.INTERVAL && v.unit().endsWith(".ticks") && v.figure().matches("[1-9][0-9]{0,9}"))
            return 1200./Long.parseLong(v.figure());
        if (source==Clock.RPM && v.unit().endsWith(".rpm") && v.figure().matches("[0-9]{1,7}"))
            return Integer.parseInt(v.figure())*(reverse?-1:1);
        return 0;
    }

    private InstrumentDrive.Reading reading(MachinePanel p) {
        var v=rig.source()>=0 && rig.source()<p.gauges().size()?p.gauges().get(rig.source()):null;
        double share=rig.clock()==Clock.READING && v!=null?v.share():p.flow().progress();
        int ticks=p.recipe().batch()==null?0:p.recipe().batch().ticks();
        var direction=rig.clock()==Clock.RPM?setting(p,rig.reverse()):null;
        double rpm=rpm(rig.clock(),v,direction!=null && direction.chosen()!=0);
        double cycle=rig.clock()==Clock.INTERVAL && rpm>0?v.share():0;
        boolean working=running(p);
        boolean pulse=working || p.state().kind()==MachinePanel.Kind.IDLE
                && setting(p,"run")==null && setting(p,"redstone")==null;
        return new InstrumentDrive.Reading(working,pulse,share,ticks,rpm,cycle);
    }

    private static boolean shifted(List<Integer> was, List<Integer> now) {
        int n = was.size();
        return n > 1 && n == now.size() && !was.equals(now)
                && was.subList(1,n).equals(now.subList(0,n-1)) && !was.subList(0,n-1).equals(now.subList(0,n-1));
    }
    private static int last(List<Integer> a) { return a.isEmpty() ? 0 : a.getLast(); }
    private static boolean received(List<MachinePanel.Buffer> old, List<MachinePanel.Buffer> next) {
        for (int i=0; i<next.size(); i++) {
            var b=next.get(i);
            if (b.stack().isEmpty()) continue;
            if (i>=old.size()) return true;
            var a=old.get(i);
            if (a.stack().isEmpty() || !ItemStack.isSameItemSameComponents(a.stack(),b.stack())
                    || b.stack().getCount()>a.stack().getCount() || b.fill()>a.fill()+EPSILON) return true;
        }
        return false;
    }

    private static int newFitting(MachinePanel.Upgrades old, MachinePanel.Upgrades next) {
        if (old.equals(next)) return -1;
        for (int i=0; i<next.fitted().size(); i++) {
            var block=next.fitted().get(i);
            boolean existing=false;
            for (var prior : old.fitted()) {
                if (java.util.Objects.equals(block.at(),prior.at())
                        && ItemStack.isSameItemSameComponents(block.block(),prior.block())) {
                    existing=true;
                    break;
                }
            }
            if (!existing) return i;
        }
        return -1;
    }

    void accept(MachinePanel next, long now) { accept(next,now,true); }

    void accept(MachinePanel next,long now,boolean workSounds) {
        advance(now);
        notes.observe(next);
        boolean moved = shifted(panel.record(),next.record());
        if (moved) {
            shiftedAt = now;
            previousCount = panel.record().getFirst();
        }
        boolean produced = last(next.record()) > (moved ? 0 : last(panel.record()));
        boolean before=drive.moving();
        drive.accept(reading(next),now,produced);
        if (fault(next) && next.state().kind() != panel.state().kind()) sound(Event.WARNING,now);
        if (drive.moving() && !before) sound(Event.START,now);
        else if (produced) sound(Event.CYCLE,now);
        int added=newFitting(panel.upgrades(),next.upgrades());
        if (added>=0) {
            fittedSlot=added;
            lastFitting=now;
            sound(layout.get("upgrades"),Event.SEAT,now);
        }
        if (received(panel.flow().in(),next.flow().in())) {
            lastSeat=now;
            sound(layout.get("inventory"),Event.SEAT,now);
        }
        panel=next;
        sample(next,now,false,workSounds);
    }

    private void sample(MachinePanel p,long now,boolean first,boolean workSounds) {
        glass.frame(now);
        glass.observe(p,now);
        for (var part : layout.parts()) {
            double target;
            if (part.kind()==Kind.NEEDLE) {
                if (part.index() >= p.gauges().size()) continue;
                target=bounded(p.gauges().get(part.index()).share());
            } else if (part.bind().startsWith("setting.")) {
                var v=setting(p,part.key());
                if (v==null) continue;
                target=part.travel().position(v.chosen(),v.options().size());
            } else continue;
            InstrumentResponse r=responses.get(part.bind());
            if (first || r==null) responses.put(part.bind(),new InstrumentResponse(part,material(part),target));
            else if (abs(target-r.target)>EPSILON) {
                r.to(target);
                if (part.kind()!=Kind.NEEDLE) {
                    if (workSounds) sound(part,part.kind()==Kind.SELECTOR?Event.CLICK:Event.SNAP,now);
                    if (held.equals(part.bind())) release();
                }
            }
        }
        // Extra wall instruments share a travel calibration, never the previous gauge's value.
        for (int i=2;i<p.gauges().size();i++) {
            var part=PlateMotion.gaugePart(layout,i);
            String key="gauge."+i;
            double amount=bounded(p.gauges().get(i).share());
            var response=responses.get(key);
            if (first || response==null) responses.put(key,new InstrumentResponse(part,material(part),amount));
            else response.to(amount);
        }
        double peak=Math.max(1,p.record().stream().mapToInt(Integer::intValue).max().orElse(0));
        double tip=last(p.record())/peak;
        if (first) responses.put("record",new InstrumentResponse(layout.get("record"),material(layout.get("record")),tip));
        else responses.get("record").to(tip);
    }

    void advance(long now) {
        double seconds=clamp((now-frameAt)*.001,0,.125);
        frameAt=now;
        glass.frame(now);
        for (var r : responses.values()) r.advance(seconds);
        if (!held.isEmpty() && now-lastPress>5000) release();
        if (pressure!=null) pressure.advance(seconds);
        if (drive.advance(now)) sound(Event.CYCLE,now);
    }
    boolean moving() { return drive.moving(); }
    // A confirmed burning furnace remains hot between progress samples. Its mechanism
    // still needs evidence of motion. A hold or a fault extinguishes both immediately.
    boolean heating() { return rig.firebox() && running(panel); }
    double progress() {
        // An auxiliary gauge may animate a drive without measuring progress on the job.
        return rig.clock()==Clock.READING && rig.source()>=0 ? bounded(panel.flow().progress()) : drive.progress();
    }
    double phase() { return drive.phase(); }
    double paperOffset() { return 1-smooth((frameAt-shiftedAt)/(double)layout.get("record").travel().ms()); }
    int previousCount() { return previousCount; }
    double seat() { return 1-smooth((frameAt-lastSeat)/(double)layout.get("inventory").travel().ms()); }
    double fitting(int slot) {
        return fittedSlot==slot?1-smooth((frameAt-lastFitting)/(double)layout.get("upgrades").travel().ms()):0;
    }
    double gauge(int index) {
        var response=responses.get("gauge."+index);
        return response==null?0:bounded(response.x);
    }
    double value(Part part) {
        var response=responses.get(part.bind());
        return response==null?0:response.x;
    }
    double resistance(Part part) { return material(part).resistance(); }
    double pressure(Part part) {
        return pressure!=null && pressure.part==part?clamp(pressure.x,-1,1):0;
    }

    void press(Part part,long now) {
        held=part.bind();
        var current=setting(panel,part.key());
        int direction=part.kind()==Kind.LEVER && current!=null && current.chosen()==1?-1:1;
        pressure=new InstrumentResponse(part,material(part),.22*direction);
        pressure.to(direction);
        lastPress=now;
        sound(part,Event.PRESS,now);
    }
    void resist(Part part,double distance) {
        if (held.equals(part.bind())) pressure.to(clamp(distance,-1,1));
    }
    void release() {
        held="";
        if (pressure!=null) pressure.to(0);
    }
}
