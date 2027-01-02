package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.Vec3;

/** Draw placed goods at physical scale. Preserve component-specific item models for
 * non-block products. No item entities or secondary inventory are created. */
record MaterialDrawing(net.minecraft.world.level.block.entity.BlockEntity master, PoseStack pose, MultiBufferSource buffers, int light,
                       it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap samples) implements ProcessDisplay.Sink,
                       com.cybersicilian.exile_core.ui.client.machine.ProductionMotion.GoodsRenderer {
    MaterialDrawing(net.minecraft.world.level.block.entity.BlockEntity master,PoseStack pose,MultiBufferSource buffers,int light) {
        this(master,pose,buffers,light,new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap(8));
    }
    private int sample(Vec3 at) {
        var level=master.getLevel();
        if (!(master instanceof FormedMasterBlockEntity controller)) return light;
        var cell=BlockPos.containing(ProcessSpace.world(controller,at));
        int cached=samples.getOrDefault(cell.asLong(),-1);
        if (cached!=-1) return cached;
        if (level==null || !level.hasChunkAt(cell)) return light;
        int local=FormedMasterRenderer.surfaceLight(level,cell,LevelRenderer.getLightColor(level,cell));
        samples.put(cell.asLong(),local);
        return local;
    }

    /** The workshop presents controller pixels. Native block and fluid renderers
     * require block units. Keep the actual stack and sample light at its seat. */
    @Override public void piece(Goods g,Vec3 centre,double width,double height,double depth,
                                double yaw,double roll,boolean hot) {
        pose.pushPose();
        try {
            pose.scale(16,16,16);
            pose.translate(centre.x/16,centre.y/16,centre.z/16);
            if (yaw!=0) pose.mulPose(Axis.YP.rotationDegrees((float)yaw));
            if (roll!=0) pose.mulPose(Axis.XP.rotationDegrees((float)roll));
            place(g,new Vec3(0,-height/32,0),(float)(width/16),(float)(height/16),(float)(depth/16),
                    0,0,hot,true,centre.scale(.0625));
        } finally {
            pose.popPose();
        }
    }

    @Override public void liquid(net.neoforged.neoforge.fluids.FluidStack f,Vec3 centre,
                                 double width,double height,double depth) {
        pose.pushPose();
        try {
            pose.scale(16,16,16);
            parcel(ProcessDisplay.Stage.TOOL,f,centre.scale(.0625),(float)(width/16),
                    (float)(height/16),(float)(depth/16));
        } finally {
            pose.popPose();
        }
    }

    @Override public void parcel(ProcessDisplay.Stage stage,net.neoforged.neoforge.fluids.FluidStack fluid,
                                 Vec3 p,float w,float h,float d) {
        ProcessFluids.draw(fluid,p,w,h,d,pose,buffers,sample(p));
    }

    @Override public void support(com.cybersicilian.exile_core.ui.client.machine.PressTransfer shoe,
                                  Vec3 top,double width,double depth,double heat) {
        shoe.draw(top,width,depth,heat,pose,buffers,sample(top));
    }

    @Override public void seated(ProcessDisplay.Stage stage,Goods goods,Vec3 top,float dx,float dy,float dz,boolean glow) {
        // The broad side of an item lies against the shuttle. Preserve the
        // native baked block or component-dependent item instead of its icon.
        place(goods,top,dx,dy,dz,0,0,glow,true);
    }

    @Override public void kerf(ProcessDisplay.Stage stage,Goods goods,Vec3 mid,float w,float h,float d,
                               double split,double back,double front) {
        // One material envelope with a real cut through its leading portion.
        // Only cut solid block meshes. A component-bearing stack keeps its own model.
        double tail=mid.x-w*.5,head=mid.x+w*.5,lo=mid.z-d*.5,hi=mid.z+d*.5;
        if (split>=head || front<=lo || back>=hi || !(goods.sample().getItem() instanceof BlockItem)
                || !goods.sample().getComponentsPatch().isEmpty()) {
            put(stage,goods,mid,w,h,d,0,0,false);
            return;
        }
        split=Math.max(tail,split);
        if (split-tail>.00001) put(stage,goods,new Vec3((tail+split)*.5,mid.y,mid.z),
                (float)(split-tail),h,d,0,0,false);
        double x=(split+head)*.5;
        if (back>lo) put(stage,goods,new Vec3(x,mid.y,(lo+back)*.5),(float)(head-split),h,
                (float)(back-lo),0,0,false);
        if (front<hi) put(stage,goods,new Vec3(x,mid.y,(front+hi)*.5),(float)(head-split),h,
                (float)(hi-front),0,0,false);
    }

    @Override public void put(ProcessDisplay.Stage stage,Goods goods,Vec3 at,float dx,float dy,float dz,
                              float turn,float roll,boolean glow) {
        place(goods,at,dx,dy,dz,turn,roll,glow,false);
    }

    private void place(Goods goods,Vec3 at,float dx,float dy,float dz,float turn,float roll,
                       boolean glow,boolean seated) {
        place(goods,at,dx,dy,dz,turn,roll,glow,seated,at);
    }

    private void place(Goods goods,Vec3 at,float dx,float dy,float dz,float turn,float roll,
                       boolean glow,boolean seated,Vec3 lightAt) {
        if (goods.empty() || dx<=0 || dy<=0 || dz<=0) return;
        var mc=Minecraft.getInstance();
        var stack=goods.sample();
        var lit=glow?LightTexture.FULL_BRIGHT:sample(lightAt);
        pose.pushPose();
        try {
            pose.translate(at.x,at.y,at.z);
            if (turn!=0) pose.mulPose(Axis.YP.rotationDegrees(turn));
            if (roll!=0) pose.mulPose(Axis.XP.rotationDegrees(roll));
            if (stack.getItem() instanceof BlockItem block && stack.getComponentsPatch().isEmpty()) {
                var state=block.getBlock().defaultBlockState();
                if (state.getRenderShape()==RenderShape.MODEL) {
                    if (seated) pose.translate(0,dy*.5,0);
                    if ((dx>dy || splitPillar(stack)) && state.hasProperty(RotatedPillarBlock.AXIS))
                        state=state.setValue(RotatedPillarBlock.AXIS,net.minecraft.core.Direction.Axis.X);
                    pose.scale(dx,dy,dz);
                    pose.translate(-.5,-.5,-.5);
                    mc.getBlockRenderer().renderSingleBlock(state,pose,buffers,lit,OverlayTexture.NO_OVERLAY);
                    return;
                }
            }
            if (seated) {
                // Generated item layers are 1/16 deep. Give the edge a
                // physical thickness while keeping its lower face on the steel.
                var model=mc.getItemRenderer().getModel(stack,master.getLevel(),null,0);
                if (!model.isGui3d() && !model.isCustomRenderer()) {
                    float thick=Math.min(dy,Math.min(dx,dz)*.24f);
                    pose.translate(0,thick*.5,0);
                    pose.mulPose(Axis.XP.rotationDegrees(-90));
                    pose.scale(dx,dz,thick*16);
                } else {
                    pose.translate(0,dy*.5,0);
                    pose.scale(dx,dy,dz);
                }
            } else {
                // Loose stacks retain their ordinary operator-facing tilt.
                pose.mulPose(Axis.XP.rotationDegrees(-28));
                pose.scale(dx*1.35f,dy*1.35f,dz*1.35f);
            }
            mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,lit,OverlayTexture.NO_OVERLAY,
                    pose,buffers,master.getLevel(),0);
        } finally {
            pose.popPose();
        }
    }

    private boolean splitPillar(net.minecraft.world.item.ItemStack stack) {
        return master instanceof FormedMasterBlockEntity controller
                && stack.getItem() instanceof BlockItem block
                && block.getBlock() instanceof RotatedPillarBlock
                && com.cybersicilian.exile_core.ui.client.machine.SawCarriage.installed(controller)!=null;
    }
}
