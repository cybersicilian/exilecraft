package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.WorkDirectory.Face;
import com.cybersicilian.exile_command.net.WorkDirectory.Roll;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import static com.cybersicilian.exile_command.client.TownDesk.*;

/** Inspect only the people the charter can see. Never add one to the military selection. */
final class ResidentPins {
    private final TacticalScreen screen;
    private final List<Pin> drawn = new ArrayList<>();
    private UUID town, keyboard;
    private int oldX, oldY;
    private Pin inspected;
    private Badge badge;
    private record Badge(Pin pin, StationTrace trace, MapCaptions.Bounds box) {
        boolean hot(int x,int y) {
            if (box.contains(x,y)) return true;
            return Math.abs(pin.x()-x)<=3 && y>=Math.min(pin.y(),box.mid()) && y<=Math.max(pin.y(),box.mid());
        }
    }
    private record Pin(Face face, MapCaptions.Bounds box,int anchorY) {
        int x() { return box.x()+box.w()/2; }
        int y() { return box.y()+box.h()/2; }
    }

    ResidentPins(TacticalScreen screen) { this.screen=screen; }

    void clear() {
        town=keyboard=null;
        drawn.clear();
        inspected=null;
        badge=null;
    }

    boolean cycle(int direction) {
        if (drawn.isEmpty()) return false;
        int before=direction>0?-1:0;
        for (int i=0;i<drawn.size();i++) if (drawn.get(i).face().worker().equals(keyboard)) before=i;
        var next=drawn.get(Math.floorMod(before+direction,drawn.size())).face();
        keyboard=next.worker();
        TownInk.announce(details(next).view().describe());
        return true;
    }

    /** Prioritize a followed worker, then use stable roster order. A crowd never hides a tool or a plot name. */
    Face draw(GuiGraphics g, Font f, TownFrame b, Roll report, int mx, int my, UUID followed) {
        if (!report.town().equals(town)) clear();
        if (mx!=oldX || my!=oldY) keyboard=null;
        oldX=mx;
        oldY=my;
        var previous=badge;
        town=report.town();
        drawn.clear();
        inspected=null;
        badge=null;
        var people=report.census().visible();
        if (people.isEmpty()) { keyboard=null; return null; }
        var labels=new MapCaptions(b.width(),b.height());
        screen.ground.reserve(labels);
        screen.districts.reserveNames(labels);
        screen.stamps.reserveLots(labels);
        int max=Math.clamp((b.map()/35)*((b.bottom()-b.top())/30)/8,4,20);
        for (int pass=0;pass<2;pass++) {
            for (var face:people) {
                if (drawn.size()>=max) break;
                boolean featured=followed==null ? !report.vacancy().isBlank()
                        && report.vacancy().equals(face.person().trade()) : face.worker().equals(followed);
                // A vacancy can identify a station visit but must never reorder keyboard selection.
                if ((pass==0)!=face.worker().equals(followed)) continue;
                var p=screen.projectResident(face,false);
                if (p==null || !Double.isFinite(p[0]) || !Double.isFinite(p[1])) continue;
                int x=(int)Math.round(p[0]), y=(int)Math.round(p[1])-7;
                if (!labels.exposed(x,y+7,0)) continue;
                var spot=labels.centred(x,y,14,16);
                // Two nearby heads can share one projected square. Lift the visiting hand one row
                // when there is space. A click must still match the original projected entity.
                if (spot.isEmpty() && featured && labels.exposed(x,y-9,0))
                    spot=labels.centred(x,y-18,14,16);
                if (spot.isEmpty()) continue;
                var pin=new Pin(face,spot.get(),y);
                drawn.add(pin);
                // Only an inspected worker can put a station name over the street.
                boolean retained=previous!=null && previous.pin().equals(pin) && previous.hot(mx,my);
                boolean selected=keyboard!=null ? keyboard.equals(face.worker()) : pin.box().contains(mx,my) || retained;
                if (badge==null && selected) {
                    var place=worksite(face);
                    if (place!=null) badge=locate(g,f,labels,pin,place);
                }
            }
        }
        if (keyboard==null) inspected=under(mx,my);
        else for (var pin:drawn) if (pin.face().worker().equals(keyboard)) inspected=pin;
        if (inspected==null) keyboard=null;
        for (var pin:drawn) if(pin.anchorY()!=pin.y()) {
            g.fill(pin.x()-1,pin.y()+6,pin.x()+1,pin.anchorY()+7,BLACK);
            g.fill(pin.x(),pin.y()+6,pin.x()+1,pin.anchorY()+7,GOLD);
        }
        for (var pin:drawn) {
            boolean focus=pin==inspected;
            int x=pin.x(),y=pin.y();
            boolean tracked=pin.face().worker().equals(followed);
            if (!focus && (b.compact() || people.size()>4 || b.height()<300)) {
                ResidentPortrait.mark(g,pin.face().worker(),x,y,tracked);
                continue;
            }
            if (focus || tracked) g.fill(x-7,y-8,x+7,y+8,BLACK);
            g.fill(x-2,y+5,x+2,y+7,BLACK);
            g.fill(x-1,y+7,x+1,y+8,focus?GOLD:BLACK);
            ResidentPortrait.draw(g,pin.face().worker(),x,y,focus || tracked);
        }
        return inspected==null?null:inspected.face();
    }

    private StationTrace worksite(Face face) {
        var place=StationTrace.at(TownLayer.view(),face.person().entity());
        return place!=null && screen.atStation(face,place.station().at()) ? place : null;
    }

    CharterSheet details(Face face) {
        var card=CharterSheet.person(face.person(),face.worker());
        var place=worksite(face);
        if (place==null) return card;
        var previous=card.view();
        var rows=new ArrayList<>(previous.lines());
        rows.add(new Line(t("workplace").getString(),HallSheet.room(place.room().type()),BLUE));
        boolean shortfall=place.shortOnInputs();
        rows.add(new Line(t("bench").getString(),t(shortfall?"bench_short":"bench_used").getString(),
                shortfall?ORANGE:GREEN));
        return card.withView(new Sheet(previous.title(),previous.detail(),rows,previous.hint(),previous.button()));
    }

    /** One local caption. A claimed room and a town vacancy remain independent facts. */
    private Badge locate(GuiGraphics g, Font f, MapCaptions labels, Pin pin, StationTrace place) {
        String room=HallSheet.room(place.room().type());
        String prefix=place.shortOnInputs() ? "! " : "";
        String name=pin.face().person().name();
        var compact=new TownFrame(screen.width,screen.height).compact();
        for (String caption:compact?List.of(prefix+room):List.of(prefix+room+" · "+name, prefix+room)) {
            int width=f.width(caption)+12;
            for (int dy:new int[]{-19,19}) {
                if (dy>0 && pin.anchorY()!=pin.y()) continue;
                var fit=labels.anchored(pin.x(),pin.y()+dy,width,16,b->true);
                if (fit.isEmpty()) continue;
                var box=fit.get();
                int line=place.shortOnInputs()?ORANGE:GOLD;
                int x=box.x(), y=box.y();
                g.fill(x,y,x+width,y+16,BLACK);
                g.renderOutline(x,y,width,16,line);
                int stem=dy<0?y+16:y-5;
                g.fill(pin.x()-1,stem,pin.x()+1,stem+5,line);
                TownInk.label(g,f,caption,x+6,y+4,width-12,TEXT);
                return new Badge(pin,place,box);
            }
        }
        return null;
    }

    private Pin under(int x,int y) {
        if (badge!=null && badge.hot(x,y)) return badge.pin();
        for (var pin:drawn) if (pin.box().contains(x,y)) return pin;
        return null;
    }

    /** Consume a stale hit without selecting a replacement or the district below it. */
    boolean click(double x,double y) {
        var pin=under((int)x,(int)y);
        if (pin==null) return false;
        boolean label=badge!=null && badge.hot((int)x,(int)y);
        if (label && !badge.trace().equals(worksite(pin.face()))) {
            clear();
            screen.toast(TownInk.word("pick_again"));
        } else open(pin);
        return true;
    }
    boolean focused() { return inspected!=null; }
    boolean keyboard() { return keyboard!=null; }
    void openInspected() { if (inspected!=null) open(inspected); }

    private void open(Pin pin) {
        var report=screen.townPage.camp.survey();
        var face=pin.face();
        if (report!=null && report.town().equals(town) && report.census().visible().stream().anyMatch(row ->
                row.worker().equals(face.worker()) && row.person().entity()==face.person().entity())) {
            var p=screen.projectResident(face,true);
            if (p!=null && Math.abs(p[0]-pin.x())<=7 && Math.abs(p[1]-7-pin.anchorY())<=8) {
                screen.townPage.inspectWorker(town,face.worker());
                return;
            }
        }
        clear();
        screen.toast(TownInk.word("pick_again"));
    }
}
