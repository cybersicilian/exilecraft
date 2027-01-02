package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorkingBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormLook;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/** One bridge for the in-world assembly and the inspectable miniature. The installed
 * signature mesh is drawn exactly once by the existing renderer, at the returned pose.
 * No new messages, sounds, world queries for recipes, ticks or simulated production. */
public final class WorkingParts {
    public record Chute(Vec3 bend,Vec3 mouth,double diameter) {}
    public record Catch(Vec3 first,Vec3 last,int slots,Vec3 vessel) {
        public Vec3 at(int index) { return slots==1?first:first.lerp(last,clamp(index,0,slots-1)/(slots-1.)); }
    }
    public sealed interface Seat permits Screen,Platen {
        @Nullable Chute chute();
        boolean visible();
    }
    public record Screen(Vec3 mesh,Vec3 drawer,Goods batch,double fraction,double lastDrop,
                         boolean recovering,boolean visible,@Nullable Chute chute,@Nullable Catch rack) implements Seat {}
    public record Platen(Vec3 bed,double thickness,double approach,double transfer,
                         double heat,boolean inDie,boolean visible,@Nullable Chute chute,PressTransfer shoe) implements Seat {}
    public record Travel(float pixels,double rise,Seat seat) {}
    record Load(BodyMesh.Finish input,int count,BodyMesh.Finish output,int outCount,
                List<BodyMesh.Finish> charges, BodyMesh.Finish wire) {
        Load(BodyMesh.Finish input,int count,BodyMesh.Finish output,int outCount) {
            this(input,count,output,outCount,List.of(),null);
        }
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
        var stroke=site.stroke();
        double turns=site.drive() instanceof Sieve?stroke.travel(part)*gearing:stroke.turn(part);
        return new Frame(DrivenPose.of(site,turns),part,known?part*ticks:0,
                operating && inStroke,site.drive() instanceof Sieve && inStroke);
    }

    private static Frame pose(FormedMasterBlockEntity master,Site site,double gearing,long now,float delta,
                              @Nullable Job job,@Nullable StrokeStock stock) {
        var data=master.data();
        boolean operating=master.body().moving(master,now);
        boolean parked=BatchClock.parkedForDisplay(data);
        double position=BatchClock.position(data,now,delta);
        if (site.drive() instanceof Press) {
            // A scheduled poll, valid recipe or charged battery is not a paid compression.
            // An empty inlet after delivery can simply mean this was the final batch.
            if (job==null || job.inputs().isEmpty()) return frame(site,1,1,0,false);
            int duration=min(job.period(),site.stroke().limit());
            double at=site.stroke().at(job.start(),job.period(),now,delta);
            return frame(site,1,at,duration,true);
        }
        // Once paid the job has delivered. A later hold inhibits the next
        // stroke, it cannot restart this one or trap the goods in the tool.
        if (job!=null && job.period()>0 && job.start()==BatchClock.started(data)
                && job.period()==data.getInt("stroke_period")) {
            double age=job.phase(now,delta);
            if (age<1) {
                var paid=frame(site,gearing,age,job.period(),true);
                if (stock==null || stock.assisted()==0) return paid;
                double turns=stock.assisted()+(gearing-stock.assisted())*site.stroke().travel(age);
                return new Frame(DrivenPose.of(site,turns),age,age*job.period(),true,true);
            }
            position=1;
        }
        if (!operating && !parked) position=1;
        var result=frame(site,gearing,position,PanelReadings.period(master,0),operating);
        int partial=data.getInt("shaft_rpm_ticks");
        int rev=com.cybersicilian.exile.rules.units.RotaryDrive.REVOLUTION;
        if (!result.recovering() && partial>0 && partial<rev) {
            // A partial turn can remain indefinitely without ever buying a stroke.
            var crank=DrivenPose.of(site,partial/(double)rev);
            return new Frame(crank,1,0,false,false);
        }
        return result;
    }

    @Nullable
    public static Travel draw(FormedMasterBlockEntity master,FormLook.Signature signature,float partial,
                              PoseStack pose,MultiBufferSource buffers,int light,boolean inset,
                              @Nullable Job job,@Nullable Goods waiting,@Nullable StrokeStock stock) {
        var level=master.getLevel();
        if (drawing || level==null) return null;
        var book=InstrumentAssets.current();
        // Do not infer a physical body from an analogous process or a translated title.
        var rig=book.machines().get(master.definition().toString());
        if (rig==null) return null;
        var site=book.working().sites().get(rig.id());
        if (site==null || !site.fits(master.model(),signature,master.data().getFloat("signature_scale"))) return null;
        boolean fitted=!master.frameOffsets().isEmpty();
        if (fitted && !site.fitted()) return null;
        var mc=Minecraft.getInstance();
        long tick=level.getGameTime();
        var frame=pose(master,site,rig.speed(),tick,partial,job,stock);
        double range=inset?0:mc.gameRenderer.getMainCamera().getPosition().distanceTo(Vec3.atCenterOf(master.getBlockPos()));
        boolean detail=range<=book.world().detail();
        boolean near=range<=book.world().mechanisms();
        Goods material=near?WorkStock.material(master,site,frame,job,waiting):Goods.EMPTY;
        var seat=seat(site,frame,material,near);
        var travel=new Travel(frame.pose().pixels(),frame.pose().rise(),seat);
        if (range>book.world().mechanisms()+8) return travel;
        drawing=true;
        try {
            var load=near?WorkStock.load(site,material,job,stock,light):Load.NONE;
            var mount=fitted && site.drive() instanceof Sieve s ? SieveDrive.find(master,s) : null;
            geometry(mesh,site,frame,load,light,detail,mount);
            if (near && stock!=null && !stock.vessel().empty() && site.drive() instanceof Sieve s && s.rack()!=null)
                SieveRig.bracket(new BodyMesh(mesh,site.metals(),light,detail),s.rack());
            if(!site.glass().isEmpty()) {
                // The body transform rotates about the centre of the controller.
                var view=inset ? new Vec3(0,1,-6)
                        :mc.gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(master.getBlockPos()))
                            .yRot(master.rotation()*(float)(PI/2)).add(.5,.5,.5);
                windows(mesh,site,frame,load,light,detail,view);
            }
            mesh.emit(pose.last(),buffers);
            return travel;
        } finally {
            mesh.reset();
            drawing=false;
        }
    }

    static void geometry(SurfaceMesh parts,Site site,Frame frame,Load load,int light,boolean detail) {
        geometry(parts,site,frame,load,light,detail,null);
    }

    private static void geometry(SurfaceMesh parts,Site site,Frame frame,Load load,int light,boolean detail,
                                 @Nullable SieveDrive mount) {
        var work=new BodyMesh(parts,site.metals(),light,detail);
        if (site.drive() instanceof Sieve s) {
            SieveRig.draw(work,s,frame.pose(),mount);
            SieveRig.insert(work,s,frame.pose(),load.wire());
            SieveRig.contents(work,s,frame.pose(),load,frame.fraction(),frame.recovering());
        } else if (site.drive() instanceof Press press) {
            double heat=frame.moving()?site.stroke().heat(frame.fraction()):0;
            var timing=site.stroke();
            double formed=timing.progress(frame.fraction(),timing.bottom(),timing.lift());
            double compressed=PressRig.thickness(press,DrivenPose.of(site,.5));
            PressRig.draw(work,press,frame.pose(),load,heat,frame.elapsed(),formed,compressed);
        }
    }

    private static Seat seat(Site site,Frame frame,Goods material,boolean near) {
        if (site.drive() instanceof Sieve s) {
            return new Screen(frame.pose().tray(s.weave().centre()),s.drawer(),material,frame.fraction(),
                    s.weave().release()+s.weave().spread(),frame.recovering(),near,site.chute(),s.rack());
        }
        var p=(Press)site.drive();
        var timing=site.stroke();
        double at=frame.fraction();
        return new Platen(p.bed().add(0,p.pad(),0),PressRig.thickness(p,frame.pose()),
                timing.progress(at,0,timing.approach()),timing.transfer(at),frame.moving()?timing.heat(at):0,
                at>=timing.approach() && at<=timing.clear(),near,site.chute(),new PressTransfer(site.metals(),p));
    }

    static void windows(SurfaceMesh target,Site site,Frame frame,Load load,int light,boolean detail,Vec3 eye) {
        var work=new BodyMesh(target,site.metals(),light,detail);
        double heat=frame.moving() && (load.count()>0 || load.outCount()>0) && site.drive() instanceof Press p
                ?p.heat()*site.stroke().heat(frame.fraction()):0;
        for(var pane:site.glass()) pane.draw(work,eye,heat);
    }
}
