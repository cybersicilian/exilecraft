package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.defense.DefenseRegistry;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.defense.Fortification;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Small moving assemblies in addition to the real, independently breakable blocks.
 * The whole structure is still rendered and culled by the normal chunk mesh. */
final class FortRenderer extends PartRenderer<TurretBlockEntity> {
    private FortRenderer(Function<BlockState,List<Moving>> by) { super(by); }

    static void registerTurrets(IEventBus bus, Function<BlockState,List<Moving>> by,List<Moving> all) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(DefenseRegistry.TURRET_BE.get(),ctx -> new FortRenderer(by)));
        load(bus,all);
    }

    @Override public AABB getRenderBoundingBox(TurretBlockEntity be) {
        var view=be.fort().display();
        return view==null?super.getRenderBoundingBox(be):new AABB(be.getBlockPos())
                .minmax(new AABB(be.getBlockPos().offset(view.drive()))).inflate(view.motion()==com.cybersicilian.exile_core.defense.FortPlan.Motion.CRYSTAL?9:4);
    }

    private static BlockState source(TurretBlockEntity be, Fortification.Display view, String key) {
        var offset=view.surfaces().get(key);
        if (offset==null) return null;
        var pos=be.getBlockPos().offset(offset);
        var level=be.getLevel();
        if (level==null || !level.hasChunkAt(pos)) return null;
        var state=level.getBlockState(pos);
        return state.getRenderShape()==RenderShape.MODEL ? state : null;
    }

    @Override public void render(TurretBlockEntity be,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        super.render(be,partial,pose,buffers,light,overlay);
        var view=be.fort().display();
        var level=be.getLevel();
        if (view==null || level==null) return;
        double t=level.getGameTime()+partial;
        float kick=view.running()?be.parts().pulse(TurretBlockEntity.KICK,2,1,9,t):0;
        float cycle=view.running()?(float)(t%120)/120:0;
        float wave=(float)Math.sin(cycle*2*Math.PI);
        BlockPos at=be.getBlockPos().offset(view.drive());
        if (!level.hasChunkAt(at) || level.getBlockState(at).isAir()) return;
        var wood=source(be,view,"wood");
        var wood2=source(be,view,"wood2");
        var iron=source(be,view,"iron");
        var iron2=source(be,view,"iron2");
        var brass=source(be,view,"brass");
        var dark=source(be,view,"dark");
        var glow=source(be,view,"glow");
        var pieces=new Parts(pose,buffers,net.minecraft.client.renderer.LevelRenderer.getLightColor(level,at.above()),overlay);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        switch (view.motion()) {
            case BOW, SLIDE, TORSION -> {
                float yaw=com.cybersicilian.exile_core.part.Turned.facing(be.getBlockState()).toYRot()
                        - be.parts().target(TurretBlockEntity.YAW)*360;
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.translate(0,.57,-kick*.33);
                if (view.motion()==com.cybersicilian.exile_core.defense.FortPlan.Motion.SLIDE) {
                    pieces.box(iron,0,0,.2,.33,.27,1.4);
                    pieces.box(dark,0,0,.91,.23,.23,.12);
                } else {
                    double span=view.motion()==com.cybersicilian.exile_core.defense.FortPlan.Motion.BOW?.72:2.15;
                    pieces.box(wood,0,0,0,.21,.23,span);
                    for (int side:new int[]{-1,1}) {
                        pose.pushPose();
                        pose.mulPose(Axis.YP.rotationDegrees(side*(18+kick*22)));
                        pieces.box(side<0?wood:wood2,side*span*.5,0,.2,span,.17,.18);
                        pieces.box(iron,side*span,0,.2,.2,.26,.24);
                        pose.popPose();
                    }
                }
            }
            default -> {
                var d=view.drive();
                pose.translate(d.getX(),d.getY(),d.getZ());
                pose.mulPose(Axis.YP.rotationDegrees(-90*view.turn()));
                switch (view.motion()) {
                    case WINCH -> {
                        pose.translate(0,-.68,0);
                        pose.mulPose(Axis.XP.rotationDegrees(kick*135));
                        pieces.box(wood,-.55,0,0,1.1,.32,.32);
                        pieces.box(wood2,.55,0,0,1.1,.32,.32);
                        for (int i:new int[]{-1,1}) pieces.box(iron,i*.83,0,0,.16,.58,.15);
                    }
                    case SCOPE, NEEDLE -> {
                        boolean scope=view.motion()==com.cybersicilian.exile_core.defense.FortPlan.Motion.SCOPE;
                        pose.translate(0,scope?1.8:.66,0);
                        pose.mulPose(Axis.YP.rotationDegrees(scope?wave*95:360*cycle+kick*37));
                        pieces.box(brass,0,0,.32,.19,.19,scope?1.9:1.15);
                        pieces.box(scope?glow:dark,0,0,scope?1.3:.85,.32,.32,.13);
                    }
                    case LIFT -> {
                        pieces.box(dark,0,1,0,.17,2,.17);
                        pieces.box(brass,0,.7+kick*1.3,-.36,.5,.65,.52);
                    }
                    case CRYSTAL -> {
                        pose.translate(0,7.1+wave*.23,0);
                        pose.mulPose(Axis.YP.rotationDegrees(360*cycle));
                        pose.mulPose(Axis.ZP.rotationDegrees(45));
                        pieces.box(source(be,view,"ice"),0,0,0,.77,.77,.77);
                    }
                    case BELL -> {
                        pose.mulPose(Axis.ZP.rotationDegrees(38*kick));
                        pieces.box(brass,0,-.85,0,.21,1.32,.21);
                        pieces.box(dark,0,-1.53,0,.54,.54,.54);
                    }
                    case COIL, HALO -> {
                        boolean halo=view.motion()==com.cybersicilian.exile_core.defense.FortPlan.Motion.HALO;
                        pose.mulPose(Axis.YP.rotationDegrees(360*cycle));
                        for (int i=0;i<8;i++) {
                            pose.mulPose(Axis.YP.rotationDegrees(45));
                            pieces.box(halo?glow:brass,halo?2.7:1.2,Math.sin(i*Math.PI/4)*.6+kick,0,.24,.24,halo?1.45:.55);
                        }
                    }
                    case RADAR, DISH -> {
                        boolean dish=view.motion()==com.cybersicilian.exile_core.defense.FortPlan.Motion.DISH;
                        pose.translate(0,dish?1.7:2.85,0);
                        pose.mulPose(Axis.YP.rotationDegrees(360*cycle));
                        double r=dish?3.0:1.6;
                        pieces.box(iron,-r/2,0,0,r,.15,.24);
                        pieces.box(iron2,r/2,0,0,r,.15,.24);
                        for (int side:new int[]{-1,1}) {
                            pieces.box(dark,r*side,.18,0,.25,.58,.38);
                            pieces.box(glow,r*side,.55,0,.21,.21,.21);
                        }
                    }
                    default -> { }
                }
            }
        }
        pose.popPose();
    }

    private record Parts(PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        void box(BlockState material,double x,double y,double z,double w,double h,double depth) {
            if (material==null) return;
            pose.pushPose();
            pose.translate(x,y,z);
            pose.scale((float)w,(float)h,(float)depth);
            pose.translate(-.5,-.5,-.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(material,pose,buffers,light,overlay);
            pose.popPose();
        }
    }
}
