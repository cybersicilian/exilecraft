package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import net.minecraft.core.Direction;
import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A renderer shared by formed controllers, third-party hosts and small plates on worktops.
 * Uses the normal level render pass and no screen capture or framebuffer replacement. */
final class WorldCabinet {
    private static final SurfaceMesh mesh=new SurfaceMesh();
    // Two paid panels can share a corner block. Do not let the west gauge borrow
    // the south needle, its movement clock or the spring state of a different island.
    record View(BlockPos origin,BlockPos cell,Direction face) {}
    private static final Map<View,PlateMotion> nearby=new LinkedHashMap<>(32,.75f,true);
    private static final Map<BlockPos,Long> sounds=new LinkedHashMap<>(32,.75f,true);
    private static int lastLevel;
    private static boolean rendering;
    private WorldCabinet() {}

    static void draw(Level level,BlockPos origin,Plate plate,PoseStack pose,MultiBufferSource buffers,
                        Kind state,PlateOperator operator) {
        drawMount(level,origin,plate,pose,buffers,state,operator,null,plate);
    }

    /** A null tile denotes an original cabinet, index zero an operator, positive indices passive dials.
     * Project onto the mounted cell, but drive every moving part from the complete controller
     * sample. A single enlarged dial still needs the real Hold state and the original gearing. */
    static void drawMount(Level level,BlockPos origin,Plate plate,PoseStack pose,MultiBufferSource buffers,
                          Kind state,PlateOperator operator,PanelWall.Tile tile,Plate source) {
        int tileIndex=tile==null?-1:tile.index();
        var mc=Minecraft.getInstance();
        var book=InstrumentAssets.current();
        project(level,origin,plate,pose,buffers,book,operator!=null,tile,(ink,distant) -> {
            var face=plate.face();
            var cell=origin.offset(plate.control());
            if (tile!=null) ink.fitted(level,origin,tile);
            if (operator!=null) operator.render(ink);
            else {
                Kind kind=state!=null?state:source.glance().state();
                if (distant) {
                    var rig=InstrumentAssets.resolve(book,mc,origin,source.glance().title());
                    drawDistant(ink,source,kind,book,rig,tileIndex);
                } else glance(mc,ink,new View(origin.immutable(),cell.immutable(),face),source,kind,book,tileIndex);
            }
            if (tile!=null && !ink.console()) CabinetCase.join(ink,tile);
        });
    }

    @FunctionalInterface interface DrawFace { void draw(WorldInk ink,boolean distant); }

    /** One projection and depth budget for local controls and remote receivers. */
    static void project(Level level,BlockPos origin,Plate plate,PoseStack pose,MultiBufferSource buffers,
                        InstrumentBook book,boolean focused,DrawFace draw) {
        project(level,origin,plate,pose,buffers,book,focused,null,draw);
    }

    private static void project(Level level,BlockPos origin,Plate plate,PoseStack pose,MultiBufferSource buffers,
                                InstrumentBook book,boolean focused,PanelWall.Tile tile,DrawFace draw) {
        float standoff=tile==null?0:PanelWall.RISE;
        var shape=tile==null?null:tile.shape();
        float half=PanelWall.single(shape)?PanelWall.SINGLE_HALF_HEIGHT:HALF_H;
        var mc=Minecraft.getInstance();
        if (mc.level!=level || rendering) return;
        var cell=origin.offset(plate.control());
        var eye=mc.gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(cell));
        var face=plate.face();
        var mount=plate.mount();
        if (eye.x*face.getStepX()+eye.z*face.getStepZ()<.49+standoff-mount.inset()) return;
        var world=book.world();
        double range=eye.length();
        boolean close=focused || range<=world.detail();
        var across=face.getCounterClockWise();
        double lateral=(eye.x*across.getStepX()+eye.z*across.getStepZ())/max(.06,range);
        int light=LevelRenderer.getLightColor(level,cell.relative(face));
        light=LightTexture.pack(max(8,LightTexture.block(light)),LightTexture.sky(light));
        rendering=true;
        pose.pushPose();
        try {
            pose.translate(plate.control().getX()+.5,plate.control().getY()+.5,plate.control().getZ()+.5);
            pose.mulPose(Axis.YP.rotationDegrees(-face.toYRot()));
            float scale=mount.scale();
            pose.translate(-HALF_W*scale,mount.rise()+half*scale,MachinePlate.OUT+standoff-mount.inset());
            pose.scale(2*HALF_W*scale/W,-2*half*scale/height(shape),(float)HousingBook.UNIT*scale);
            var ink=new WorldInk(mc.font,pose,buffers,mesh,world.finish(plate.era()),MachinePlate.material(plate.era()),
                    light,close,lateral,-eye.y/max(.06,range));
            draw.draw(ink,range>world.mechanisms());
            mesh.emit(pose.last(),buffers);
        } finally {
            mesh.reset();
            pose.popPose();
            rendering=false;
        }
    }

    static void drawDistant(WorldInk ink,Plate plate,Kind kind,InstrumentBook book,InstrumentBook.Rig rig,int tileIndex) {
        var layout=book.layouts().get(rig.layout());
        ink.mount(book.housing().select(plate.era(),rig.id()));
        ink.style(book.craft().select(plate.era(),rig.id()));
        if(ink.console()) {
            ConsoleFace.distant(ink,plate,kind,book,rig,tileIndex);
            return;
        }
        cabinet(ink,plate.era(),kind,plate.glance().stroke()/255.,false);
        int n=min(MAX_GAUGES,plate.gauges().size());
        // Extra cells show the process up close. At a distance, repeat the public bank.
        boolean enlarged=tileIndex>0 && tileIndex<=n;
        int count=enlarged?1:n;
        if (ink.extra()!=0) ink.push(0,ink.extra()*.5,1,1);
        for (int i=0;i<count;i++) {
            int source=enlarged?tileIndex-1:i;
            var travel=PlateMotion.gaugePart(layout,source).travel();
            PanelMeters.distant(ink,distantGauge(count,i),travel,InstrumentResponse.bounded(plate.gauges().get(source).share()));
        }
        if (ink.extra()!=0) ink.pop();
    }

    private static void glance(Minecraft mc,WorldInk ink,View view,Plate plate,
                               Kind kind,InstrumentBook book,int tileIndex) {
        var level=mc.level;
        var origin=view.origin();
        if (lastLevel!=System.identityHashCode(level)) {
            nearby.clear();
            sounds.clear();
            lastLevel=System.identityHashCode(level);
        }
        var entity=level.getBlockEntity(origin);
        var master=entity instanceof FormedMasterBlockEntity m?m:null;
        Component name=master==null?level.getBlockState(origin).getBlock().getName():MachinePanels.name(master);
        if (master==null && !plate.glance().title().isEmpty())
            name=Component.translatableWithFallback(plate.glance().title(),name.getString());
        var id=name.getContents() instanceof TranslatableContents t?t.getKey():"";
        var rig=InstrumentAssets.resolve(book,mc,origin,id);
        var motion=nearby.get(view);
        long tick=level.getGameTime();
        double now=tick+mc.getTimer().getGameTimeDeltaPartialTick(false);
        if (motion==null || motion.book!=book || motion.rig!=rig || motion.tileIndex!=tileIndex) {
            if (nearby.size()>=96) nearby.remove(nearby.keySet().iterator().next());
            motion=new PlateMotion(book,rig,plate,now,tileIndex);
            nearby.put(view,motion);
        }
        boolean working=master==null?kind==Kind.WORKING:master.body().moving(master,tick);
        int ticks=master==null?0:PanelReadings.period(master,0);
        long start=master==null?BatchClock.UNKNOWN:BatchClock.started(master.data());
        boolean moving=motion.update(plate,kind,working,now,ticks,start,clip-> {
            if (clip==null || clip.volume()<=0 || mc.screen!=null || !ink.close
                    || PlateOperator.operating(level,origin)) return;
            // Any visible island can report the edge. Play once for this controller.
            if (sounds.getOrDefault(origin,Long.MIN_VALUE)==tick) return;
            if (sounds.size()>=96 && !sounds.containsKey(origin)) sounds.remove(sounds.keySet().iterator().next());
            sounds.put(origin,tick);
            PlateOperator.play(level,plate.soundPosition(view.cell()),clip);
        });
        if(motion.glass.installed() && (ink.close || tileIndex<=0 || motion.sights.isEmpty()))
            motion.glass.observe(master,plate,tick);
        drawGlance(ink,name,plate,kind,motion,moving);
        if(ink.close && tileIndex>0 && ink.console())
            InstrumentFocus.passive(view.cell(),view.face(),plate,motion);
    }

    static void drawGlance(WorldInk ink,Component name,Plate plate,Kind kind,PlateMotion motion,boolean moving) {
        ink.mount(motion.book.housing().select(plate.era(),motion.rig.id()));
        ink.style(motion.book.craft().select(plate.era(),motion.rig.id()));
        ink.energized=kind==Kind.WORKING && plate.lever()!=Lever.HOLD;
        if(ink.console()) {
            ConsoleFace.glance(ink,name,plate,kind,motion,moving);
            return;
        }
        cabinet(ink,plate.era(),kind,motion.progress(),true);
        ink.plane(6);
        ink.text(name,264,32,477,23,CREAM);
        int n=min(MAX_GAUGES,plate.gauges().size());
        boolean heat=motion.rig.firebox() && kind==Kind.WORKING && plate.lever()!=Lever.HOLD;
        var status=plate.lever()==Lever.HOLD?tr("setting.run.1"):tr("state."+kind.id());
        if (motion.tileIndex<=0) {
            var station=motion.station(plate);
            ink.shared=true;
            var work=station.work(ink.extra());
            FaceInstruments.bed(ink,work,plate.era(),motion.rig,station.control("drive"));
            for(var p:work.pockets()) {
                var box=p.box();
                if(p.style()==FaceLayout.Style.APERTURE) {
                    engine(ink,motion.rig,box,motion.phase(),moving,(plate.glance().load()&1)!=0,
                            (plate.glance().load()&2)!=0,PlateMotion.fault(kind),heat,motion.glass);
                } else if(p.style()==FaceLayout.Style.METER) {
                    // The detailed meter belongs to the viewer's authorized snapshot.
                    FaceInstruments.blank(ink,box);
                } else if(p.style()==FaceLayout.Style.CONTROL) {
                    var h=station.control(p.id());
                    if(h==null) { FaceInstruments.blank(ink,box); continue; }
                    var plane=FaceInstruments.seat(ink,h,box);
                    plane.enter(ink);
                    SwitchArt.draw(ink,h,-1,-1);
                    ink.pop();
                } else {
                    int i=p.channel();
                    if(i>=n) { FaceInstruments.blank(ink,box); continue; }
                    FaceInstruments.meter(ink,p,i<0?null:motion.scale(i,plate.gauges().get(i)),
                            i<0?null:motion.travel(i),i<0?plate.glance().hardware().bed()/255.:motion.needle(i),
                            motion.glass,motion.millis());
                }
            }
            ink.shared=false;
            if (ink.extra()>0) BatchReadout.glance(ink,kind,motion.progress());
            ink.plane(9.55);
            ink.text(status,288,ink.extra()>0?337+ink.extra():330,416,24,CREAM);
            return;
        }
        int i=motion.tileIndex-1;
        var box=new Area(12,60,504,241);
        if (i<n) PanelMeters.mounted(ink,box,motion.scale(i,plate.gauges().get(i)),motion.travel(i),motion.needle(i));
        else engine(ink,motion.rig,box,motion.phase(),moving,(plate.glance().load()&1)!=0,
                (plate.glance().load()&2)!=0,PlateMotion.fault(kind),heat,motion.glass);
        ink.plane(9.55);
        ink.text(status,288,330+ink.extra(),416,24,CREAM);
    }
}
