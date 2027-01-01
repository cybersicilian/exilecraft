package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One set of registered pockets for the outside of an unjoined cabinet. Shape
 * and position are shared by the public mechanism and its interactive view.
 * Missing state leaves a blank fitting, never a control with a guessed setting.
 */
record FaceLayout(List<Pocket> pockets,Set<String> handles,List<FaceHarness.Link> links,
                  List<FaceCoupler.Drop> drops) {
    FaceLayout(List<Pocket> pockets,Set<String> handles) {
        this(List.copyOf(pockets),Set.copyOf(handles),FaceHarness.cut(pockets),FaceCoupler.routes(pockets));
    }
    static final FaceLayout STANDARD=new FaceLayout(List.of(),Set.of());
    enum Style { CONTROL, APERTURE, CARVED, ENAMEL, GLASS, CELLS, ROUND, METER, REGISTER }
    record Pocket(Area box,Style style,String source,String content,boolean wired,String inspect) {
        int channel() { return source.equals("load") ? -1 : source.charAt(6)-'0'; }
        String id() { return source.substring(8); }
    }
    /** Recut the pockets and their connections together. Shared edges round to the
     * same coordinate and each instrument still fits its own undistorted drawing. */
    FaceLayout expand(int extra) {
        if (extra==0 || pockets.isEmpty()) return this;
        var fitted=new ArrayList<Pocket>(pockets.size());
        for (var p:pockets) {
            var b=p.box();
            int y=row(b.y(),extra);
            var box=new Area(b.x(),y,b.w(),row(b.bottom(),extra)-y);
            fitted.add(new Pocket(box,p.style(),p.source(),p.content(),p.wired(),p.inspect()));
        }
        return new FaceLayout(fitted,handles);
    }
    private static int row(int y,int extra) {
        int header=Math.min(extra,BatchReadout.HEIGHT);
        return y+header+Math.round((y-58)*(extra-header)/(301f-58));
    }

    boolean present() { return !pockets.isEmpty(); }

    static FaceLayout parse(JsonObject file,List<ControlRack.Switch> fittings,List<InstrumentRack.Dial> dials) {
        var result=new ArrayList<Pocket>();
        var handles=new HashSet<String>();
        var found=new HashSet<String>();
        for(var entry:array(file,"front")) {
            var p=entry.getAsJsonObject();
            fields(p,"box","style","source","content","wired","inspect");
            var a=array(p,"box");
            check(a.size()==4,"Expected four coordinates per pocket");
            var b=new Area(whole(a.get(0),12,516),whole(a.get(1),58,301),
                    whole(a.get(2),48,504),whole(a.get(3),48,243));
            check(b.end()<=516 && b.bottom()<=301,"Outside work surface");
            check(result.stream().noneMatch(v->v.box.touches(b)),"Overlapping fittings");
            var style=value(Style.class,text(p,"style","control"));
            String source=string(p,"source");
            String content=text(p,"content","");
            check(found.add(source),"Duplicate fitting "+source);
            if(style!=Style.REGISTER) check(b.h()>=65,"Fitting needs 65 units");
            if (style==Style.CONTROL) {
                check(b.w()>=85 && b.h()>=68,"Control too small");
                check(source.startsWith("control.") && fittings.stream().anyMatch(f->source.equals("control."+f.id())),
                        "Unsupported front control "+source);
                handles.add(source.substring(8));
            } else if (style==Style.METER) {
                check(b.w()>=94 && b.h()>=68,"An instrument needs room for its reading");
                check(dials.stream().anyMatch(d->source.equals("meter."+d.id()) &&
                        d.face()!=InstrumentRack.Face.PORT_FINDER),"Unknown instrument "+source);
            } else if (style==Style.APERTURE) {
                check(source.equals("work") && b.w()>=116 && b.h()>=80,"Process aperture needs room");
            } else {
                check(source.matches("gauge\\.[0-2]") || source.equals("load"),"Unknown reading "+source);
                if (style==Style.REGISTER)
                    check(b.w()>=145 && source.startsWith("gauge."),"A register needs a reading and 145 units");
                else if (style!=Style.GLASS && style!=Style.CELLS)
                    check(b.w()>=96 && b.h()>=90,"Dial too small");
                if (source.equals("load"))
                    check(style==Style.CARVED || style==Style.ENAMEL,"Load needs a scale");
            }
            if (style==Style.GLASS) check(SupplyTap.channel("tank",content),"A sight glass needs a tank channel");
            else if(style==Style.CELLS) {
                if(!p.has("content"))content="charge";
                check(SupplyTap.channel("charge",content),"Cells need a charge channel");
            }
            else check(content.isEmpty(),"Unexpected resource on "+source);
            String inspect=text(p,"inspect","");
            if(p.has("inspect")) {
                check(style!=Style.CONTROL && style!=Style.METER,"A fitting cannot override its own action");
                check(dials.stream().anyMatch(d->d.id().equals(inspect)),"Unknown inspection target "+inspect);
            }
            result.add(new Pocket(b,style,source,content,!p.has("wired") || flag(p,"wired"),inspect));
        }
        check(result.size()<=12,"Too many face fittings");
        return new FaceLayout(result,handles);
    }
}
