package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorkingBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One bridge for the in-world assembly and the inspectable miniature. The installed
 * signature mesh is drawn exactly once by the existing renderer, at the returned pose.
 * No new messages, sounds, world queries for recipes, ticks or simulated production. */
public final class WorkingParts {
    public record Travel(float pixels,double rise) {}
    record Load(BodyMesh.Finish input,int count,BodyMesh.Finish output,int outCount) {
        static final Load NONE=new Load(null,0,null,0);
    }
    record Frame(DrivenPose pose,double fraction,double elapsed,boolean moving,boolean recovering) {}
    private static final SurfaceMesh mesh=new SurfaceMesh();
    private static boolean drawing;

    private WorkingParts() {}

    static Frame frame(Site site,double gearing,double position,int ticks,boolean operating) {
        boolean known=Double.isFinite(position) && ticks>0;
        double part=known?clamp(position,0,1):1;
        boolean inStroke=known && part<1;
        return new Frame(DrivenPose.of(site,part*gearing),part,known?part*ticks:0,
                operating && inStroke,site.drive() instanceof Sieve && inStroke);
    }

    @Nullable
    public static Travel draw(FormedMasterBlockEntity master,FormLook.Signature signature,float partial,
                              PoseStack pose,MultiBufferSource buffers,int light,boolean inset) {
        var level=master.getLevel();
        if (drawing || level==null || !master.frameOffsets().isEmpty()) return null;
        var book=InstrumentAssets.current();
        // Do not infer a physical body from an analogous process or a translated title.
        var rig=book.machines().get(master.definition().toString());
        if (rig==null) return null;
        var site=book.working().sites().get(rig.id());
        if (site==null || !site.fits(master.model(),signature,master.data().getFloat("signature_scale"))) return null;
        var mc=Minecraft.getInstance();
        long tick=level.getGameTime();
        var delta=inset?mc.getTimer().getGameTimeDeltaPartialTick(false):partial;
        double position=BatchClock.position(master.data(),tick,delta);
        boolean operating=master.body().moving(master,tick);
        if (!operating && !BatchClock.parkedForDisplay(master.data())) position=1;
        var frame=frame(site,rig.speed(),position,PanelReadings.period(master,0),operating);
        var travel=new Travel(frame.pose().pixels(),frame.pose().rise());
        double range=inset?0:mc.gameRenderer.getMainCamera().getPosition().distanceTo(Vec3.atCenterOf(master.getBlockPos()));
        boolean detail=range<=book.world().detail();
        if (range>book.world().mechanisms()+8) return travel;
        drawing=true;
        try {
            boolean near=range<=book.world().mechanisms();
            var stock=near?WorkStock.of(master,site.drive() instanceof Sieve):WorkStock.EMPTY;
            var material=stock.onMesh(frame.recovering());
            int count=material.isEmpty()?0:frame.recovering()?material.getCount():stock.amount();
            var load=!near?Load.NONE:new Load(WorkStock.chip(material,light),count,
                    WorkStock.chip(stock.tray(),light),stock.tray().getCount());
            geometry(mesh,site,frame,load,light,detail);
            if(!site.glass().isEmpty()) {
                // The body transform rotates about the centre of the controller.
                var view=inset ? new Vec3(0,1,-6)
                        :mc.gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(master.getBlockPos()))
                            .yRot(master.rotation()*(float)(PI/2)).add(.5,.5,.5);
                windows(mesh,site,frame,load,light,detail,view);
            }
            mesh.emit(pose.last(),buffers);
            if (near) items(mc,pose,buffers,site,frame,stock,light);
            return travel;
        } finally {
            mesh.reset();
            drawing=false;
        }
    }

    static void geometry(SurfaceMesh parts,Site site,Frame frame,Load load,int light,boolean detail) {
        var work=new BodyMesh(parts,site.metals(),light,detail);
        if (site.drive() instanceof Sieve s) {
            SieveRig.draw(work,s,frame.pose());
            SieveRig.contents(work,s,frame.pose(),load,frame.fraction(),frame.recovering());
        } else if (site.drive() instanceof Press press) {
            PressRig.draw(work,press,frame.pose(),load,frame.moving(),frame.elapsed());
        }
    }

    private static void items(Minecraft mc,PoseStack pose,MultiBufferSource buffers,Site site,Frame frame,
                              WorkStock stock,int light) {
        if (site.drive() instanceof Sieve s) {
            var pile=frame.pose().tray(s.weave().centre().add(0,.102,0));
            if (!frame.recovering() || frame.fraction()<s.weave().release()+s.weave().spread())
                display(mc,pose,buffers,stock.onMesh(frame.recovering()),pile,.203f,light);
            display(mc,pose,buffers,stock.tray(),s.drawer().add(0,.152,.081),.225f,light);
            // The paid result can go straight to a hand or an attached chute.
            // Only the observed drawer stock appears below the moving sieve.
        } else if (site.drive() instanceof Press p && !stock.feed().isEmpty()) {
            var charge=p.bed().add(0,p.pad()+.065,0);
            display(mc,pose,buffers,stock.feed(),charge,.169f,frame.moving()?0xf000f0:light);
        }
    }

    private static void display(Minecraft mc,PoseStack pose,MultiBufferSource buffers,ItemStack item,
                                Vec3 point,float size,int light) {
        if (item.isEmpty()) return;
        pose.pushPose();
        try {
            pose.translate(point.x,point.y,point.z);
            pose.mulPose(Axis.XP.rotationDegrees(-61));
            pose.scale(size,size,size*.72f);
            mc.getItemRenderer().renderStatic(item,ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,
                    pose,buffers,mc.level,0);
        } finally {
            pose.popPose();
        }
    }

    static void windows(SurfaceMesh target,Site site,Frame frame,Load load,int light,boolean detail,Vec3 eye) {
        var work=new BodyMesh(target,site.metals(),light,detail);
        double heat=frame.moving() && load.count()>0 && site.drive() instanceof Press p
                ?p.heat()*(.6+.37*pow(sin(frame.pose().turn()*PI),2)):0;
        for(var pane:site.glass()) pane.draw(work,eye,heat);
    }
}
