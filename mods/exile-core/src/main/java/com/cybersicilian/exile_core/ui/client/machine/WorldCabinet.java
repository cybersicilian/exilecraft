package com.cybersicilian.exile_core.ui.client.machine;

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
    private static final Map<BlockPos,PlateMotion> nearby=new LinkedHashMap<>(32,.75f,true);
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
        if (mc.level!=level || rendering) return;
        var cell=origin.offset(plate.control());
        var eye=mc.gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(cell));
        var face=plate.face();
        var mount=plate.mount();
        if (eye.x*face.getStepX()+eye.z*face.getStepZ()<.49-mount.inset()) return;
        var book=InstrumentAssets.current();
        var world=book.world();
        double range=eye.length();
        boolean close=operator!=null || range<=world.detail();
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
            pose.translate(-HALF_W*scale,mount.rise()+HALF_H*scale,MachinePlate.OUT-mount.inset());
            pose.scale(2*HALF_W*scale/W,-2*HALF_H*scale/H,(float)HousingBook.UNIT*scale);
            var ink=new WorldInk(mc.font,pose,buffers,mesh,world.finish(plate.era()),MachinePlate.material(plate.era()),
                    light,close,lateral,-eye.y/max(.06,range));
            if (operator!=null) operator.render(ink);
            else {
                Kind kind=state!=null?state:source.glance().state();
                if (range>world.mechanisms()) {
                    var rig=InstrumentAssets.resolve(book,mc,origin,source.glance().title());
                    drawDistant(ink,source,kind,book,rig,tileIndex);
                } else glance(mc,ink,origin,cell,source,kind,book,tileIndex);
            }
            if (tile!=null) CabinetCase.join(ink,tile);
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
        cabinet(ink,plate.era(),kind,plate.glance().stroke()/255.,false);
        int n=min(MAX_GAUGES,plate.gauges().size());
        // Extra cells show the process up close. At a distance, repeat the public bank.
        boolean enlarged=tileIndex>0 && tileIndex<=n;
        int count=enlarged?1:n;
        for (int i=0;i<count;i++) {
            int source=enlarged?tileIndex-1:i;
            var travel=PlateMotion.gaugePart(layout,source).travel();
            PanelMeters.distant(ink,distantGauge(count,i),travel,InstrumentResponse.bounded(plate.gauges().get(source).share()));
        }
    }

    private static void glance(Minecraft mc,WorldInk ink,BlockPos origin,BlockPos cell,Plate plate,
                               Kind kind,InstrumentBook book,int tileIndex) {
        var level=mc.level;
        if (lastLevel!=System.identityHashCode(level)) {
            nearby.clear();
            lastLevel=System.identityHashCode(level);
        }
        var entity=level.getBlockEntity(origin);
        var master=entity instanceof FormedMasterBlockEntity m?m:null;
        Component name=master==null?level.getBlockState(origin).getBlock().getName():MachinePanels.name(master);
        if (master==null && !plate.glance().title().isEmpty())
            name=Component.translatableWithFallback(plate.glance().title(),name.getString());
        var id=name.getContents() instanceof TranslatableContents t?t.getKey():"";
        var rig=InstrumentAssets.resolve(book,mc,origin,id);
        var motion=nearby.get(cell);
        long tick=level.getGameTime();
        double now=tick+mc.getTimer().getGameTimeDeltaPartialTick(false);
        if (motion==null || motion.book!=book || motion.rig!=rig || motion.tileIndex!=tileIndex) {
            if (nearby.size()>=96) nearby.remove(nearby.keySet().iterator().next());
            motion=new PlateMotion(book,rig,plate,now,tileIndex);
            nearby.put(cell.immutable(),motion);
        }
        boolean working=master==null?kind==Kind.WORKING:master.body().moving(master,tick);
        boolean moving=motion.update(plate,kind,working,now,clip-> {
            if (tileIndex<0 && mc.screen==null && ink.close && !PlateOperator.operating(level,origin))
                PlateOperator.play(level,cell,clip);
        });
        drawGlance(ink,name,plate,kind,motion,moving);
    }

    static void drawGlance(WorldInk ink,Component name,Plate plate,Kind kind,PlateMotion motion,boolean moving) {
        ink.mount(motion.book.housing().select(plate.era(),motion.rig.id()));
        ink.style(motion.book.craft().select(plate.era(),motion.rig.id()));
        cabinet(ink,plate.era(),kind,motion.progress(),true);
        ink.plane(6);
        ink.text(name,264,32,477,23,CREAM);
        int n=min(MAX_GAUGES,plate.gauges().size());
        var status=plate.lever()==Lever.HOLD?tr("setting.run.1"):tr("state."+kind.id());
        if (motion.tileIndex>0) {
            int i=motion.tileIndex-1;
            var box=new Area(12,60,504,241);
            if (i<n) PanelMeters.mounted(ink,box,motion.scale(i,plate.gauges().get(i)),motion.travel(i),motion.needle(i));
            else engine(ink,motion.rig,box,motion.phase(),moving,(plate.glance().load()&1)!=0,
                    (plate.glance().load()&2)!=0,PlateMotion.fault(kind));
            ink.plane(9.55);
            ink.text(status,288,330,416,24,CREAM);
            return;
        }
        boolean hasLever=plate.lever()!=Lever.NONE;
        var plan=motion.book.windows().forRig(motion.rig.id());
        int a=n==0?12:plan.begin(),b=hasLever || n>2?plan.edge()-2:516;
        int load=plate.glance().load();
        var motor=new Area(a,60,b-a,241);
        engine(ink,motion.rig,motor,motion.phase(),moving,(load&1)!=0,(load&2)!=0,PlateMotion.fault(kind));
        for (int i=0;i<n;i++) {
            var box=i==2?plan.run(true):i==0?plan.first():plan.second();
            PanelMeters.mounted(ink,box,motion.scale(i,plate.gauges().get(i)),motion.travel(i),motion.needle(i));
        }
        if (hasLever) {
            var box=n==3?plan.stop():plan.run(false);
            double scale=min(box.w()/128.,box.h()/241.);
            ink.push(box.cx()-448*scale,box.cy()-192*scale,scale,scale);
            lever(ink,plate.lever(),motion.lever(),false);
            ink.pop();
        }
        ink.plane(9.55);
        ink.text(status,288,330,416,24,CREAM);
    }
}
