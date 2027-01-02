package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One invocation per settled body. The same pose drives the native signature
 * and its attached transmission in the world and on the inspection surface. */
public final class ActivityMotion {
    private static final SurfaceMesh SURFACES=new SurfaceMesh();
    private static boolean drawing;
    private ActivityMotion() {}

    public static void reset() {
        ActivityState.reset();
    }

    public static AABB bounds(FormedMasterBlockEntity m,AABB original) {
        var view=ActivityState.of(m);
        return view==null?original:original.minmax(view.bounds);
    }

    public static boolean replaces(FormedMasterBlockEntity m,String model) {
        if (ProductionMotion.replaces(m,model)) return true;
        var a=ActivityState.of(m);
        if (a==null) return false;
        if (a.route.kind()==PhysicalRoute.Kind.OBSERVATORY && !a.sample.isEmpty())
            return model.equals("exile_core:formed/observatory_eye");
        if (a.route.kind()==PhysicalRoute.Kind.FUSION_REACTOR)
            return model.equals("exile_core:formed/fusion_reactor_plasma")
                    || model.equals("exile_core:formed/fusion_reactor_active");
        if (a.sample.isEmpty()) return false;
        return switch(a.route.kind()) {
            case TELEPORTER_PAD -> model.equals("exile_core:formed/teleporter_pad_key")
                    || model.equals("exile_core:formed/teleporter_pad_pulse");
            case RIFT_STABILIZER -> model.equals("exile_frontier:formed/rift_stabilizer_live")
                    && !a.status.equals("ready");
            default -> false;
        };
    }

    /** A fixed flat mark at zero when the optional port supplied no control reading. */
    public static float indicator(FormedMasterBlockEntity m,String model) {
        if (!model.endsWith("_indicator")) return Float.NaN;
        var a=ActivityState.of(m);
        if (a==null || a.route.kind()!=PhysicalRoute.Kind.RBMK) return Float.NaN;
        return a.columns==null?0:(float)unit(a.columns.setting);
    }

    static Vec3 eye(FormedMasterBlockEntity master,boolean inset) {
        if (inset) return new Vec3(8,16,-96);
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(Vec3.atCenterOf(master.getBlockPos())).yRot(master.rotation()*(float)(PI/2))
                .add(.5,.5,.5).scale(16);
    }

    @Nullable public static CarrierPose draw(FormedMasterBlockEntity m,float partial,PoseStack poses,
                                             MultiBufferSource buffers,int light,boolean inset) {
        if (drawing || m.getLevel()==null) return null;
        var a=ActivityState.of(m);
        if (a==null || a.route.kind().process()) return null;
        var world=InstrumentAssets.current().world();
        long now=m.getLevel().getGameTime();
        double range=inset?0:sqrt(a.bounds.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()));
        if (range>world.mechanisms()+5 && a.route.kind()!=PhysicalRoute.Kind.WINDMILL)
            return pose(null,a,now,partial);
        var metal=switch(a.route.kind()) {
            case WINDMILL -> WOOD;
            case TELEPORTER_PAD,RIFT_STABILIZER,FUSION_REACTOR -> ALLOY;
            default -> IRON;
        };
        var scene=new DriveScene(m,SURFACES,metal,poses,buffers,light,eye(m,inset),range<=world.detail(),inset);
        drawing=true;
        poses.pushPose();
        try {
            poses.scale(1/16f,1/16f,1/16f);
            var motion=pose(scene,a,now,partial);
            SURFACES.emit(poses.last(),buffers);
            return motion;
        } finally {
            poses.popPose();
            SURFACES.reset();
            drawing=false;
        }
    }

    @Nullable private static CarrierPose pose(@Nullable DriveScene scene,ActivityState state,long now,float partial) {
        return switch(state.route.kind()) {
            case WINDMILL -> WindTransmission.draw(scene,state,now,partial);
            case TRIP_HAMMER_FORGE -> ForgeStroke.draw(scene,state,now,partial);
            case FUSION_REACTOR -> FusionField.draw(scene,state,now,partial);
            case OBSERVATORY -> SkyOptics.draw(scene,state,now,partial);
            case RBMK -> {
                if (scene!=null && state.columns!=null) new ColumnRig(scene,state,now,partial).draw();
                yield CarrierPose.PARKED;
            }
            case TELEPORTER_PAD -> GateMotion.pad(scene,state,now,partial);
            case RIFT_STABILIZER -> state.sample.isEmpty()?null:GateMotion.rift(scene,state,now,partial);
            default -> null;
        };
    }
}
