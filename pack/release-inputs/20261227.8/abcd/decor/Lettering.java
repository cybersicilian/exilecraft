package decor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="dndecor",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public class Lettering implements BlockEntityRenderer<Plates.Label>{
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(Plates.LABEL.get(),ctx->new Lettering());
    }
    public void render(Plates.Label label,float tick,PoseStack pose,MultiBufferSource buffer,int light,int overlay){
        var state=label.getBlockState();var face=Plates.outward(state);
        Font font=Minecraft.getInstance().font;
        pose.pushPose();pose.translate(.5,.5,.5);
        if(face.getAxis().isHorizontal())pose.mulPose(Axis.YP.rotationDegrees(-face.toYRot()));
        else{
            pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(-90*face.getStepY()));
        }
        pose.translate(0,0,-.37);
        float scale=Math.min(.085f,.88f/Math.max(1,font.width(label.text)));
        pose.scale(scale,-scale,scale);
        int color=DyeColor.byName(label.ink,DyeColor.WHITE).getTextColor();
        int base=DyeColor.byName(label.base,DyeColor.GRAY).getTextColor();
        font.drawInBatch(label.text,-font.width(label.text)/2f,-4,color,false,pose.last().pose(),buffer,
            Font.DisplayMode.NORMAL,0xff000000|base,label.glow?LightTexture.FULL_BRIGHT:light);
        pose.popPose();
    }
}
