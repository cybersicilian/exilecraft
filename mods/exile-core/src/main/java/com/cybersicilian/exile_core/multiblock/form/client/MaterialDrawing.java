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
                       it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap samples) implements ProcessDisplay.Sink {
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

    @Override public void parcel(ProcessDisplay.Stage stage,net.neoforged.neoforge.fluids.FluidStack fluid,
                                 Vec3 p,float w,float h,float d) {
        ProcessFluids.draw(fluid,p,w,h,d,pose,buffers,sample(p));
    }

    @Override public void put(ProcessDisplay.Stage stage,Goods goods,Vec3 at,float dx,float dy,float dz,
                              float turn,float roll,boolean glow) {
        if (goods.empty() || dx<=0 || dy<=0 || dz<=0) return;
        var mc=Minecraft.getInstance();
        var stack=goods.sample();
        var lit=glow?LightTexture.FULL_BRIGHT:sample(at);
        pose.pushPose();
        try {
            pose.translate(at.x,at.y,at.z);
            if (turn!=0) pose.mulPose(Axis.YP.rotationDegrees(turn));
            if (roll!=0) pose.mulPose(Axis.XP.rotationDegrees(roll));
            if (stack.getItem() instanceof BlockItem block && stack.getComponentsPatch().isEmpty()) {
                var state=block.getBlock().defaultBlockState();
                if (state.getRenderShape()==RenderShape.MODEL) {
                    if (dx>dy && state.hasProperty(RotatedPillarBlock.AXIS))
                        state=state.setValue(RotatedPillarBlock.AXIS,net.minecraft.core.Direction.Axis.X);
                    pose.scale(dx,dy,dz);
                    pose.translate(-.5,-.5,-.5);
                    mc.getBlockRenderer().renderSingleBlock(state,pose,buffers,lit,OverlayTexture.NO_OVERLAY);
                    return;
                }
            }
            // Orient flat goods towards the operator with a slight tilt for the top view.
            pose.mulPose(Axis.XP.rotationDegrees(-28));
            pose.scale(dx*1.35f,dy*1.35f,dz*1.35f);
            mc.getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,lit,OverlayTexture.NO_OVERLAY,
                    pose,buffers,master.getLevel(),0);
        } finally {
            pose.popPose();
        }
    }
}
