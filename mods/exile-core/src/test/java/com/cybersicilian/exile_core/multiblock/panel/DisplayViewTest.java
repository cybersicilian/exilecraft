package com.cybersicilian.exile_core.multiblock.panel;

import net.minecraft.world.phys.Vec3;
import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.*;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class DisplayViewTest {
    private static final BlockPos A = new BlockPos(15,62,14), B = A.east();
    private static DisplayReading publicFace(Operating state) {
        return new DisplayReading("exile_core.multiblock.sintering_furnace", MachinePanel.Era.STAR, state, 127, 2,
                List.of(new Dial(Cue.Gauge.HEAT, .75f, "900","celsius","heat"),
                        new Dial(Cue.Gauge.FILL, 0, "0","mb","argon")),
                new Drive(7,state == Operating.WORKING,false,1200,34));
    }
    private static Input input(BlockPos at, Operating state) {
        var tap = new Input();
        tap.offer(new Source(at,publicFace(state)));
        return tap;
    }
    private static DisplayView view(Operating state, int seat) {
        var links = new DisplayLinks();
        links.accept(WireColour.BLUE,input(A,state));
        return new DisplayView(seat == 0 ? 2 : 1,seat,2,DisplayView.Tuning.DEFAULT,links.read(Channel.AUTO));
    }

    @Test void joinedAndFittedUseIdenticalMasksAndSplitInAllRotations() {
        for (var front : Direction.Plane.HORIZONTAL) {
            var right = front.getCounterClockWise();
            var c = A.relative(right);
            var tip = c.relative(right);
            var p = new HashMap<BlockPos,Direction>();
            for (var at : List.of(A,c,tip,A.above(),tip.below())) p.put(at,front);
            p.put(c.above(),right);
            p.put(c.relative(front),front);
            var group = DisplayWall.find(A,front,p::get);
            assertEquals(5,group.seats().size());
            assertEquals(A.above(),group.seats().getFirst().pos());
            assertEquals(group,DisplayWall.find(tip.below(),front,p::get));
            var fitted=PanelWall.arrange(p);
            for (var seat : group.seats()) {
                assertEquals(fitted.stream().filter(tile -> tile.offset().equals(seat.pos())).findFirst().orElseThrow()
                        .shape().joins(),seat.joins());
                assertEquals(0,seat.joins()&240);
            }
            p.remove(c);
            assertEquals(List.of(A.above(),A),DisplayWall.find(A,front,p::get).positions());
            assertEquals(List.of(tip,tip.below()),DisplayWall.find(tip,front,p::get).positions());
            assertEquals(List.of(c.above()),DisplayWall.find(c.above(),right,p::get).positions());
            assertEquals(List.of(c.relative(front)),DisplayWall.find(c.relative(front),front,p::get).positions());
            assertTrue(DisplayWall.find(c,front,p::get).seats().isEmpty());
            p.put(c,front);
            assertEquals(group,DisplayWall.find(c,front,p::get));
        }
    }

    @Test void holesStayOpenAndExcessLengthCannotElectLocalLeaders() {
        var face = Direction.EAST;
        var p = new HashMap<BlockPos,Direction>();
        for (int y=0;y<3;y++) for (int z=0;z<3;z++) if (z!=1 || y!=1) p.put(A.above(y).south(z),face);
        var ring=DisplayWall.find(A,face,p::get);
        assertEquals(8,ring.seats().size());
        for(var cell:ring.seats()) assertEquals(0,cell.joins()&240);
        p.clear();
        for (int i = 0; i < DisplayWall.MAX_CELLS; i++) p.put(A.south(i),face);
        assertEquals(DisplayWall.MAX_CELLS,DisplayWall.find(A,face,p::get).seats().size());
        p.put(A.north(),face);
        for (var at : p.keySet()) {
            var wall = DisplayWall.find(at,face,p::get);
            assertTrue(wall.overflow());
            assertTrue(wall.seats().isEmpty());
        }
    }

    @Test void touchingTheSameMachineTwiceDoesNotAddReadingsOrGrantAccess() {
        var links = new DisplayLinks();
        var meter = new Input();
        meter.offer(new Source(A,DisplayReading.meter("charge", MachinePanel.Era.STAR,new ChargeSignal(5,20,1))));
        links.accept(WireColour.RED,meter);
        var first = links.read(Channel.AUTO);
        assertEquals(Operating.METER,first.reading().operation());
        assertEquals(4,first.analog(Page.FIRST));
        assertEquals(0,first.analog(Page.STATUS));
        links.accept(WireColour.RED,input(A,Operating.WORKING));
        links.accept(WireColour.RED,input(A,Operating.WORKING));
        assertEquals(publicFace(Operating.WORKING),links.read(Channel.RED).reading());
        links.accept(WireColour.RED,input(B,Operating.WORKING));
        var clash = links.read(Channel.AUTO);
        assertEquals(Status.CONFLICT,clash.status());
        assertNull(clash.reading());
        assertEquals(0,clash.analog(Page.STATUS));
    }

    @Test void colourSeparationNoSilentFallbackAndNoFalseZero() {
        var disconnected = new DisplayLinks();
        assertEquals(Status.NO_WIRE,disconnected.read(Channel.AUTO).status());
        disconnected.accept(WireColour.YELLOW, new Input());
        assertEquals(Status.NO_SOURCE,disconnected.read(Channel.AUTO).status());
        var waiting = new Input();
        waiting.offer(new Source(A,null));
        disconnected.accept(WireColour.YELLOW,waiting);
        assertEquals(Status.WAITING,disconnected.read(Channel.YELLOW).status());
        var over = new Input();
        over.truncate();
        disconnected.accept(WireColour.YELLOW,over);
        assertEquals(Status.LIMIT,disconnected.read(Channel.YELLOW).status());
        for (var colour : WireColour.values()) {
            var single = new DisplayLinks();
            single.accept(colour,input(A,Operating.HOLD));
            assertEquals(Channel.of(colour),single.read(Channel.AUTO).tuned());
            for (var other : WireColour.values()) if (other != colour)
                assertEquals(Status.NO_WIRE,single.read(Channel.of(other)).status());
            var both = new DisplayLinks();
            var second = WireColour.values()[(colour.ordinal()+1)%WireColour.values().length];
            both.accept(colour,input(A,Operating.HOLD));
            both.accept(second,input(B,Operating.BLOCKED));
            assertEquals(Status.SELECT,both.read(Channel.AUTO).status());
            assertEquals(5,both.read(Channel.of(colour)).analog(Page.STATUS));
            assertEquals(10,both.read(Channel.of(second)).analog(Page.STATUS));
            assertEquals(0,both.read(Channel.of(colour)).analog(Page.SECOND));
            assertEquals("0",both.read(Channel.of(colour)).reading().dials().get(1).value());
        }
    }

    @Test void viewSurvivesOnlyAsAChoiceAndDamagedSamplesClear() {
        for (var op : Operating.values()) if (op != Operating.METER) {
            var v=view(op,1);
            assertEquals(v,DisplayView.read(v.update()));
            assertEquals(Page.FIRST,v.page());
            assertEquals(11,v.analog());
            assertEquals(Page.SECOND,v.tuning().turn(false,v).page());
            var saved = new CompoundTag();
            var choice = v.tuning().turn(true,v).turn(false,v);
            choice.save(saved);
            assertEquals(Set.of("channel","page"),saved.getAllKeys());
            assertEquals(choice,DisplayView.Tuning.load(saved));
            assertNull(DisplayView.read(saved).link().reading());
            var wire = v.update();
            assertEquals(Set.of("era","state","title","progress","stock","dials","drive"),wire.getCompound("reading").getAllKeys());
            wire.getCompound("reading").putInt("stock",12);
            assertEquals(DisplayView.EMPTY,DisplayView.read(wire));
            wire=v.update();
            wire.getCompound("reading").getList("dials",10).getCompound(0).putFloat("fill", Float.NaN);
            assertEquals(DisplayView.EMPTY,DisplayView.read(wire));
            wire=v.update();
            wire.putInt("count",0);
            assertEquals(DisplayView.EMPTY,DisplayView.read(wire));
        }
    }

    @Test void everyDetentStartsAtTheShownPageAndReturnsHomeInOneLap() {
        for (int station = 0; station < 11; station++) {
            var link = view(Operating.WORKING,0).link();
            var setting = DisplayView.Tuning.DEFAULT;
            var visited = new java.util.HashSet<Page>();
            for (int turn=0; turn<5; turn++) {
                var v = new DisplayView(2,station,11,setting,link);
                assertTrue(visited.add(v.page()));
                setting = setting.turn(false,v);
            }
            assertEquals(DisplayView.Tuning.DEFAULT,setting);
            assertEquals(Set.of(Page.STATUS,Page.FIRST,Page.SECOND,Page.CYCLE,Page.STOCK),visited);
        }
    }

    @Test void heldPlateOverridesAnOldStrokeAndKnobsAreStripped() {
        var p = new MachinePlates.Plate(A,Direction.SOUTH,MachinePanel.Era.MILL,List.of(),
                MachinePlates.Mount.FULL,MachinePlates.Lever.HOLD,
                new MachinePlates.Glance(MachinePanel.Kind.WORKING,130,1,2));
        var reading = DisplayReading.from("press",p);
        assertEquals(Operating.HOLD,reading.operation());
        assertEquals(130,reading.progress());
        assertEquals(5,reading.analog(Page.STATUS));
        assertEquals(0,reading.analog(Page.FIRST));
        assertFalse(reading.save().contains("control"));
        assertFalse(reading.save().contains("selector"));
    }

    @Test void distantRefreshLeaseExpiresWithoutRetainingAMachine() {
        var watches = new DisplaySources.Watches();
        watches.request(A,100);
        assertTrue(watches.observes(A,120));
        assertFalse(watches.observes(B,120));
        assertFalse(watches.observes(A,99));
        watches.request(A,145);
        assertTrue(watches.observes(A,181));
        assertFalse(watches.observes(A,205));
        watches.request(B,300);
        assertFalse(watches.observes(A,301));
    }

    @Test void absentChannelsAreNotPlottedAsEmptyOrSpinning() {
        var raw = new MachinePlates.Hardware(-1,-1,-1,MachinePlates.Hardware.OUT);
        assertEquals(2,raw.readings());
        var glance = new MachinePlates.Glance(MachinePanel.Kind.IDLE,0,0,-1,"",
                MachinePlates.Knob.NONE,false,raw);
        var plate = new MachinePlates.Plate(BlockPos.ZERO,Direction.SOUTH,MachinePanel.Era.HEARTH,
                List.of(), MachinePlates.Mount.FULL, MachinePlates.Lever.NONE,glance);
        var reading = DisplayReading.from("press",plate);
        assertFalse(reading.supports(Page.CYCLE));
        assertTrue(reading.supports(Page.STOCK));
        assertFalse(reading.drive().has(MachinePlates.Hardware.IN));
        assertFalse(reading.drive().moving());
        assertEquals(Page.STOCK,reading.page(Page.AUTO,1));
        assertEquals(Page.STATUS,reading.page(Page.AUTO,2));
        for (int mask=0;mask<8;mask++) for (int bed=-1;bed<256;bed++) {
            var h = new MachinePlates.Hardware(1,0,bed,mask);
            var v = new MachinePlates.Glance(MachinePanel.Kind.IDLE,0,0,-1,"",MachinePlates.Knob.NONE,false,h);
            var tag = new CompoundTag();
            v.write(tag);
            assertEquals(v, MachinePlates.Glance.load(tag));
        }
    }

    @Test void adjacentColoursShareHousingButKeepTitlesAndMeterOrder() {
        var blue = new DisplayView.Tuning(Channel.BLUE,Page.AUTO);
        var red = new DisplayView.Tuning(Channel.RED,Page.AUTO);
        var ports = Map.of(A,blue,B,blue,B.east(),red,B.east(2),blue);
        var g = DisplayWall.find(A,Direction.SOUTH,p->ports.containsKey(p) ? Direction.SOUTH : null);
        var bus = new DisplayLinks();
        bus.accept(WireColour.BLUE,input(A,Operating.WORKING));
        bus.accept(WireColour.RED,input(B,Operating.HOLD));
        var arrangement = g.layout(Direction.SOUTH,bus,ports);
        var one = arrangement.get(A);
        var two = arrangement.get(B);
        var three = arrangement.get(B.east());
        var four = arrangement.get(B.east(2));
        assertEquals(4,arrangement.size());
        assertEquals(PanelShape.RIGHT,one.shared());
        assertEquals(PanelShape.LEFT,two.shared());
        assertEquals(3,two.joins());
        assertEquals(3,three.joins());
        assertEquals(0,three.shared());
        assertEquals(Page.FIRST,two.page());
        assertTrue(DisplayKeys.pages(two).isEmpty());
        assertEquals(List.of(Page.AUTO,Page.SECOND),
                DisplayKeys.pages(one).stream().map(DisplayKeys.Key::value).toList());
        assertEquals(Page.STATUS,three.page());
        assertEquals(Page.STATUS,four.page());
        assertEquals(Operating.HOLD,three.link().reading().operation());
        assertEquals(Operating.WORKING,four.link().reading().operation());
        for(var view:arrangement.values()) assertEquals(view,DisplayView.read(view.update()));
    }

    @Test void autoAndMatchingTunedColourJoinAndAPinnedDisplayStaysDisconnected() {
        var ports = Map.of(A,DisplayView.Tuning.DEFAULT,B,new DisplayView.Tuning(Channel.RED,Page.AUTO),
                B.east(),new DisplayView.Tuning(Channel.BLUE,Page.AUTO));
        var g = DisplayWall.find(A,Direction.SOUTH,p->ports.containsKey(p) ? Direction.SOUTH : null);
        var bus = new DisplayLinks();
        bus.accept(WireColour.RED,input(A,Operating.WORKING));
        var v = g.layout(Direction.SOUTH,bus,ports);
        assertTrue(v.get(A).joinedTo(PanelShape.RIGHT));
        assertTrue(v.get(B).joinedTo(PanelShape.LEFT));
        assertFalse(v.get(B).joinedTo(PanelShape.RIGHT));
        assertEquals(Status.NO_WIRE,v.get(B.east()).link().status());
        assertEquals(0,v.get(B.east()).analog());
    }

    @Test void channelPlateAndMainSurfaceAreSeparateTargets() {
        var head = view(Operating.WORKING,0);
        var neighbour = view(Operating.WORKING,1);
        assertTrue(head.wireTarget(-.318,.33,false));
        assertFalse(neighbour.wireTarget(-.318,.33,false));
        for(var v:List.of(head,neighbour)) {
            assertFalse(v.wireTarget(.32,-.318,false));
            assertFalse(v.wireTarget(0,0,false));
            assertTrue(v.wireTarget(0,0,true));
        }
    }

    @Test void oneScalePerUnbrokenCourseInEveryOrientation() {
        for(var face:Direction.Plane.HORIZONTAL) {
            var axis=face.getCounterClockWise();
            var map=new HashMap<BlockPos,DisplayView.Tuning>();
            var blue=new DisplayView.Tuning(Channel.BLUE,Page.AUTO);
            for(int i=0;i<5;i++) map.put(A.relative(axis,i),blue);
            map.put(A.above(),blue);
            map.put(A.above().relative(axis,2),blue);
            var bus=new DisplayLinks();
            bus.accept(WireColour.BLUE,input(A,Operating.WORKING));
            bus.accept(WireColour.RED,input(B,Operating.IDLE));
            for(var phase:List.of("five","pin","gap","restore")) {
                var center=A.relative(axis,2);
                if(phase.equals("pin"))map.put(center,new DisplayView.Tuning(Channel.RED,Page.AUTO));
                if(phase.equals("gap"))map.remove(center);
                if(phase.equals("restore"))map.put(center,blue);
                var wall=DisplayWall.find(A,face,pos->map.containsKey(pos)?face:null);
                var views=wall.layout(face,bus,map);
                int width=phase.equals("pin") || phase.equals("gap")?2:5;
                assertEquals(1,views.get(A.above()).run().width());
                assertEquals(width,views.get(A).run().width());
                for(int i=0;i<width;i++){
                    var v=views.get(A.relative(axis,i));
                    assertEquals(v,DisplayView.read(v.update()));
                    assertEquals(i,v.run().tile());
                }
                for(double q:List.of(0.,.2,.37,.5,.83,1.)){
                    double fill=0;
                    for(int i=0;i<width;i++)fill+=views.get(A.relative(axis,i)).run().part(q);
                    assertEquals(q,fill/width,1e-8);
                }
                if(phase.equals("gap")) assertFalse(views.containsKey(center.relative(axis)));
                if(phase.equals("pin")) {
                    assertEquals(1,views.get(center).run().width());
                    assertEquals(0,views.get(center.relative(axis)).run().tile());
                }
            }
        }
    }

    private static DisplayKeys.Point slant(Direction face,double x,double y,double lateral,double height) {
        var normal=Vec3.atLowerCornerOf(face.getNormal());
        var right=Vec3.atLowerCornerOf(face.getCounterClockWise().getNormal());
        var point=normal.scale(DisplayKeys.SURFACE)
                .add(right.scale((x/DisplayKeys.WIDTH-.5)*2*MachinePlates.HALF_W))
                .add(0,(.5-y/DisplayKeys.HEIGHT)*2*MachinePlates.HALF_H,0);
        var ray=normal.add(right.scale(lateral)).add(0,height,0);
        return DisplayKeys.Point.project(face,point.add(ray.scale(2)),point.add(ray.scale(.5-DisplayKeys.SURFACE)));
    }

    @Test void eachRaisedKeySelectsItsExactFunctionIncludingObliqueClicks() {
        var bus=new DisplayLinks();
        for(var c:WireColour.values()) bus.accept(c,input(A,Operating.WORKING));
        var v=new DisplayView(0,0,1,new DisplayView.Tuning(Channel.BLUE,Page.AUTO),bus.read(Channel.BLUE));
        var wires=DisplayKeys.wires(v);
        var keys=DisplayKeys.pages(v);
        assertEquals(5,wires.size());
        assertEquals(List.of(Page.AUTO,Page.FIRST,Page.SECOND),keys.stream().map(DisplayKeys.Key::value).toList());
        assertFalse(keys.stream().anyMatch(k->k.value()==Page.THIRD));
        int count=0;
        for(var face:Direction.Plane.HORIZONTAL)
            for(double slope:List.of(-1.35,-.7,0.,.7,1.35)) for(double y:List.of(-.85,0.,.85)) {
                for(var key:wires){
                    var at=slant(face,key.x(),key.y(),slope,y);
                    assertEquals(new DisplayView.Tuning(key.value(),Page.AUTO),DisplayKeys.pick(v,at,false));
                    count++;
                }
                assertEquals(new DisplayView.Tuning(Channel.BLUE,Page.CYCLE),
                        DisplayKeys.pick(v,slant(face,188,116,slope,y),false));
                assertEquals(new DisplayView.Tuning(Channel.BLUE,Page.STOCK),
                        DisplayKeys.pick(v,slant(face,416,72,slope,y),false));
                count+=2;
                for(var key:keys){
                    var at=slant(face,key.x(),key.y(),slope,y);
                    assertEquals(new DisplayView.Tuning(Channel.BLUE,key.value()),DisplayKeys.pick(v,at,false));
                    count++;
                }
            }
        assertEquals(600,count);
        var lost=new DisplayView(0,0,1,v.tuning(),new DisplayLinks().read(Channel.BLUE));
        assertTrue(DisplayKeys.pages(lost).isEmpty());
        assertEquals(Page.AUTO,DisplayKeys.pick(lost,new DisplayKeys.Point(245,403),false).page());
    }

    @Test void bogusSpansAndCableIdsDoNotCreateLiveReadings() {
        var v=view(Operating.HOLD,1);
        for(var key:List.of("tile","row","channel","tuned","page")){
            var bad=v.update();
            bad.remove(key);
            assertEquals(DisplayView.EMPTY,DisplayView.read(bad));
        }
        var bad=v.update();bad.putInt("row",3);
        assertEquals(DisplayView.EMPTY,DisplayView.read(bad));
    }

    @Test void oneAnnunciatorPerBankAndOneMeasuringStripOnTheLowestLongestRun() {
        for(var front:Direction.Plane.HORIZONTAL) {
            var across=front.getCounterClockWise();
            var positions=List.of(A,A.relative(across),A.below(),A.below(2),A.below(2).relative(across));
            var map=new HashMap<BlockPos,DisplayView.Tuning>();
            for(var pos:positions)map.put(pos,DisplayView.Tuning.DEFAULT);
            var bus=new DisplayLinks();
            bus.accept(WireColour.BLUE,input(A,Operating.BLOCKED));
            var faces=DisplayWall.find(positions.getLast(),front,p->map.containsKey(p)?front:null).layout(front,bus,map);
            var kinds=List.of(DisplayView.Face.STATE,DisplayView.Face.DIAL,DisplayView.Face.DIAL,
                    DisplayView.Face.CLOCK,DisplayView.Face.STOCK);
            for(int i=0;i<positions.size();i++) {
                var v=faces.get(positions.get(i));
                assertEquals(kinds.get(i),v.face());
                assertEquals(i>=3,v.scale());
                assertEquals(i>=3?DisplayKeys.Part.SCALE:DisplayKeys.Part.NONE,
                        DisplayKeys.part(v,new DisplayKeys.Point(264,412),false));
                assertTrue(DisplayKeys.pages(v).isEmpty());
                assertEquals(v,DisplayView.read(v.update()));
            }
        }
    }

    @Test void aManualPinReservesItsPageAndAnAutomaticDuplicateKeepsItsOwnComparator() {
        var t=DisplayView.Tuning.DEFAULT;
        var first=new DisplayView.Tuning(Channel.BLUE,Page.FIRST);
        var bus=new DisplayLinks();
        bus.accept(WireColour.BLUE,input(A,Operating.WORKING));
        var row=List.of(A,B,B.east(),B.east(2),B.east(3),B.east(4));
        var wall=DisplayWall.find(A,Direction.SOUTH,p->row.contains(p)?Direction.SOUTH:null);
        var settings=new HashMap<BlockPos,DisplayView.Tuning>();
        for(var pos:row)settings.put(pos,t);
        var original=wall.layout(Direction.SOUTH,bus,settings);
        assertEquals(DisplayView.Face.TAP,original.get(row.getLast()).face());
        assertEquals(15,original.get(row.getLast()).analog());
        settings.put(B.east(),first);
        var after=wall.layout(Direction.SOUTH,bus,settings);
        assertEquals(DisplayView.Face.DIAL,after.get(B.east()).face());
        assertEquals(DisplayView.Face.TAP,after.get(B).face());
        assertEquals(11,after.get(B).analog());
        assertEquals(DisplayKeys.Part.TAP,DisplayKeys.part(after.get(B),new DisplayKeys.Point(264,152),false));
        assertEquals(List.of(Page.AUTO,Page.SECOND),DisplayKeys.pages(after.get(A)).stream().map(DisplayKeys.Key::value).toList());
        for(var p:row) if(!p.equals(B.east())) assertEquals(original.get(p).analog(),after.get(p).analog());
        settings.put(B,first);
        for(var pos:List.of(B,B.east())) {
            var pinned=wall.layout(Direction.SOUTH,bus,settings).get(pos);
            assertEquals(DisplayView.Face.DIAL,pinned.face());
            assertEquals(first,pinned.tuning());
        }
        settings.put(B,t);
        settings.put(B.east(),t);
        assertEquals(original,wall.layout(Direction.SOUTH,bus,settings));
    }

    @Test void everyAutomaticOverlapKeepsItsOwnComparatorReading() {
        for(var front:Direction.Plane.HORIZONTAL) {
            var channel=Channel.AUTO;
            var cells=new HashMap<BlockPos,DisplayView.Tuning>();
            var bus=new DisplayLinks();
            bus.accept(WireColour.BLUE,input(A,Operating.WORKING));
            for(int n=0;n<DisplayWall.MAX_CELLS;n++) {
                cells.put(A.relative(front.getCounterClockWise(),n),DisplayView.Tuning.DEFAULT);
                var g=DisplayWall.find(A,front,p->cells.containsKey(p)?front:null);
                var views=g.layout(front,bus,cells);
                assertEquals(n+1,views.size());
                for(var v:views.values()) {
                    assertEquals(v.index()>=5,v.face()==DisplayView.Face.TAP);
                    var reading=v.link().reading();
                    assertEquals(reading.analog(reading.page(Page.AUTO,v.index())),v.analog());
                    assertEquals(channel,v.tuning().channel());
                }
            }
        }
    }

    @Test void aSingleContactAndAClockCanBeFocusedAndReturnedWithoutAnExtraKey() {
        for(int mode:new int[]{MachinePlates.Hardware.IN,MachinePlates.Hardware.OUT}) {
            var data=publicFace(Operating.HOLD);
            var r=new DisplayReading(data.title(),data.era(),data.operation(),data.progress(),mode,
                    List.of(),new Drive(mode|MachinePlates.Hardware.CYCLE,false,false,400,55));
            var link=new Result(Status.LIVE,Channel.BLUE,Channel.BLUE.bit(),r);
            var home=new DisplayView(0,0,1,DisplayView.Tuning.DEFAULT,link);
            assertTrue(DisplayKeys.pages(home).isEmpty());
            for(var p:List.of(Page.CYCLE,Page.STOCK)) {
                var point=new DisplayKeys.Point(p==Page.CYCLE?188:416,181);
                var focus=DisplayKeys.pick(home,point,false);
                assertEquals(p,focus.page());
                var detail=new DisplayView(0,0,1,focus,link);
                var center=new DisplayKeys.Point(264,136);
                assertEquals(p==Page.CYCLE?DisplayKeys.Part.CLOCK:mode==MachinePlates.Hardware.IN?
                        DisplayKeys.Part.INPUT:DisplayKeys.Part.OUTPUT,DisplayKeys.part(detail,center,true));
                assertEquals(DisplayView.Tuning.DEFAULT,DisplayKeys.pick(detail,center,false));
            }
        }
    }

    @Test void onlyAnActualHandRecoveryMergesWithTheCycle() {
        for(boolean stroke:List.of(false,true)) {
            var sample=new DisplayReading("hand",MachinePanel.Era.HEARTH,Operating.WORKING,158,1,
                    List.of(new Dial(Cue.Gauge.PROGRESS,.62f,"62%","","batch")),
                    new Drive(7,true,false,40,33L,stroke));
            var line=new DisplayLinks();
            var wire=new Input();
            wire.offer(new Source(A,sample));
            line.accept(WireColour.BLUE,wire);
            var row=Map.of(A,DisplayView.Tuning.DEFAULT,B,DisplayView.Tuning.DEFAULT);
            var views=DisplayWall.find(A,Direction.SOUTH,x->row.containsKey(x)?Direction.SOUTH:null).layout(Direction.SOUTH,line,row);
            assertEquals(stroke,sample.drive().recovery());
            assertEquals(stroke?DisplayView.Face.STOCK:DisplayView.Face.OVERVIEW,views.get(A).face());
            assertEquals(DisplayView.Face.DIAL,views.get(B).face());
            assertEquals(views.get(A),DisplayView.read(views.get(A).update()));
            var longRow=Map.of(A,row.get(A),B,row.get(B),B.east(),DisplayView.Tuning.DEFAULT);
            var wide=DisplayWall.find(A,Direction.SOUTH,x->longRow.containsKey(x)?Direction.SOUTH:null).layout(Direction.SOUTH,line,longRow);
            assertEquals(stroke?DisplayView.Face.TAP:DisplayView.Face.CLOCK,wide.get(B.east()).face());
            assertEquals(sample.analog(Page.CYCLE),wide.get(B.east()).analog());
            assertEquals(views.get(B).analog(),wide.get(B).analog());
        }
        var bad=view(Operating.WORKING,1).update();
        bad.getCompound("reading").getCompound("drive").putBoolean("recovery",true);
        assertEquals(DisplayView.EMPTY,DisplayView.read(bad));
    }

    @Test void displacedStatusStillOffersHiddenContactsAndClock() {
        var data=publicFace(Operating.HOLD);
        var r=new DisplayReading(data.title(),data.era(),data.operation(),data.progress(),1,
                List.of(),new Drive(7,false,false,400,55));
        var link=new Result(Status.LIVE,Channel.BLUE,Channel.BLUE.bit(),r);
        var displaced=new DisplayView(PanelShape.RIGHT,0,2,DisplayView.Tuning.DEFAULT,link,PanelShape.RIGHT,
                new DisplayView.Run(0,2),1<<Page.STATUS.ordinal());
        assertEquals(DisplayView.Face.TAP,displaced.face());
        var keys=DisplayKeys.pages(displaced);
        assertEquals(3,keys.size());
        for(var goal:List.of(Page.STOCK,Page.CYCLE)) {
            var key=keys.stream().filter(k->k.value()==goal).findFirst().orElseThrow();
            assertEquals(goal,DisplayKeys.pick(displaced,new DisplayKeys.Point(key.x(),key.y()),false).page());
        }
    }
}
