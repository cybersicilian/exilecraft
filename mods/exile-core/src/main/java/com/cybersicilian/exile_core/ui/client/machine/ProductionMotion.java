package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Passage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** The authored bearing and the paid goods share one pose. All registered
 * real-machine actions have an explicit renderer or keep the native path. */
public final class ProductionMotion {
    private static final SurfaceMesh SURFACES=new SurfaceMesh();
    private static boolean drawing;
    private ProductionMotion() {}

    public interface Work {
        CompoundTag data();
        Goods bed();
        List<Goods> bin();
        Job job();
        List<Passage> inlets();
        List<Passage> outlets();
        StrokeStock stock();
    }

    public interface GoodsRenderer {
        void piece(Goods g,Vec3 centre,double width,double height,double depth,double yaw,double roll,boolean hot);
        void liquid(FluidStack fluid,Vec3 centre,double width,double height,double depth);
    }

    private static boolean supports(PhysicalRoute r) {
        return r!=null && r.kind().process()
                && (HandMotion.supports(r) || LineMotion.supports(r) || ThermalMotion.supports(r)
                    || StoreMotion.supports(r) || addressed(r));
    }

    private static boolean addressed(PhysicalRoute r) {
        return switch(r.kind()) {
            case HEARTBLOOD_CIRCLE, GRAND_ASSEMBLY, GREAT_CAULDRON -> true;
            case FIELD_GANTRY, GREENHOUSE, MILKING_PARLOUR, ABATTOIR, BIOGAS_DIGESTER,
                    DEEP_BORE, CLONING_VAT, RECLAIMER, DAYLIGHT_BREEDER,
                    EVAPORATION_TOWER, GAS_WASH_PLANT, CATALYTIC_PLANT, DISSOLVING_PLANT -> true;
            default -> false;
        };
    }

    public static boolean paidTable(com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity bench) {
        return TableMotion.claimed(bench);
    }

    public static boolean circuit(FormedMasterBlockEntity m) {
        var state=ActivityState.of(m);
        return state!=null && state.rig instanceof HeartCircuit;
    }

    /** Use the new physical receiver if present. Unknown mouths retain their
     * native port path. Neither the transfer revision nor its side is guessed. */
    public static Vec3 dock(FormedMasterBlockEntity m,boolean into,Vec3 previous,Goods cargo) {
        var r=PhysicalRoute.get(m);
        if (!supports(r) || addressed(r) && ActivityState.of(m).rig==null) return previous;
        boolean side=!into && r.kind()==PhysicalRoute.Kind.EVAPORATION_TOWER && BrineColumn.lithium(cargo);
        var p=r.at(into?"inlet":side?"side_bin":"bin");
        return p==null?previous:p.scale(.0625);
    }

    public static float level(FormedMasterBlockEntity m,String model,float prior) {
        var r=PhysicalRoute.get(m);
        if (r==null || !addressed(r)) return prior;
        var rig=ActivityState.of(m).rig;
        return rig==null?prior:rig.level(model,prior);
    }

    public static boolean replaces(FormedMasterBlockEntity m,String model) {
        var r=PhysicalRoute.get(m);
        if (!supports(r)) return false;
        if (addressed(r)) {
            var rig=ActivityState.of(m).rig;
            return rig!=null && rig.replaces(model);
        }
        if (StoreMotion.supports(r)) return StoreMotion.replaces(r,model);
        if (ThermalMotion.supports(r)) return false;
        if (r.kind()==PhysicalRoute.Kind.LATEX_WORKS && ActivityState.of(m).sample.getString("sheet").isEmpty()) return false;
        return HandMotion.supports(r)?HandMotion.replaces(r,model):LineMotion.replaces(r,model);
    }

    /** A stopped pose may be raised. The numeric value is a displacement
     * in local pixels. NaN leaves the original secondary component alone. */
    public static float slide(FormedMasterBlockEntity m,String model,float step,long now,float partial,Work view) {
        var r=PhysicalRoute.get(m);
        if (!supports(r)) return Float.NaN;
        if (addressed(r)) {
            var rig=ActivityState.of(m).rig;
            return rig==null?Float.NaN:rig.slide(model,now,partial);
        }
        if (StoreMotion.supports(r)) return StoreMotion.slide(m,r,model,step,now,partial);
        if (ThermalMotion.supports(r)) return Float.NaN;
        return HandMotion.supports(r)?HandMotion.slide(r,model,step,now,partial,view):
                LineMotion.follower(r,model,step,now,partial,view);
    }

    public static double raise(FormedMasterBlockEntity m,String model,long now,float partial,Work view) {
        var r=PhysicalRoute.get(m);
        if (r==null || !LineMotion.supports(r)
                || !(model.endsWith("_toolpost") || model.endsWith("_saw_carriage"))) return 0;
        return LineMotion.raise(r,view,now,partial);
    }

    @Nullable public static CarrierPose draw(FormedMasterBlockEntity m,Work view,GoodsRenderer renderer,
                                              float partial,PoseStack poses,MultiBufferSource buffers,int light,boolean inset) {
        if (drawing || m.getLevel()==null || !supports(PhysicalRoute.get(m))) return null;
        var a=ActivityState.of(m);
        if (a==null || a.data!=view.data() || addressed(a.route) && a.rig==null) return null;
        var kept=ThermalMotion.cell(m,a);
        if (ThermalMotion.supports(a.route) && kept==null) return null;
        if (a.route.kind()==PhysicalRoute.Kind.LATEX_WORKS && a.sample.getString("sheet").isEmpty()) return null;
        var world=InstrumentAssets.current().world();
        long now=m.getLevel().getGameTime();
        double range=inset?0:sqrt(a.bounds.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()));
        if (range>world.mechanisms()+5) return CarrierPose.PARKED;
        var metal=switch(a.route.kind()) {
            case SPRING_HOUSE, GRAIN_SILO, FISH_WEIR, CURING_CHAMBER -> DriveScene.WOOD;
            case PRISM_VEIL,STORM_GROUND,STARFIRE_TEMPER,ESCAPEMENT_MILL,VACUUM_FREEZER,EMBER_CHIMNEY -> DriveScene.ALLOY;
            default -> DriveScene.IRON;
        };
        var scene=new DriveScene(m,SURFACES,metal,poses,buffers,light,ActivityMotion.eye(m,inset),range<=world.detail(),inset);
        drawing=true;
        poses.pushPose();
        try {
            poses.scale(1/16f,1/16f,1/16f);
            var frame=new WorkshopFrame(scene,a,view,renderer,now,partial);
            var motion=a.rig!=null?a.rig.draw(frame):
                    kept!=null?ThermalMotion.draw(frame,kept):
                    StoreMotion.supports(a.route)?StoreMotion.draw(frame):
                    HandMotion.supports(a.route)?HandMotion.draw(frame):LineMotion.draw(frame);
            SURFACES.emit(poses.last(),buffers);
            return motion;
        } finally {
            poses.popPose();
            SURFACES.reset();
            drawing=false;
        }
    }
}
