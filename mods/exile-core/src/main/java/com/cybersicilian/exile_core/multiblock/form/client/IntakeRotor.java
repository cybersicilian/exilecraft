package com.cybersicilian.exile_core.multiblock.form.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** TomaAireBE synchronizes trabaja in its update tag. Its existing tick owns pumping and sound.
 * Only visible rotors advance. A data reload or a missing optional provider must not stop the client. */
final class IntakeRotor<T extends BlockEntity> implements BlockEntityRenderer<T> {
    private static final ResourceLocation KEY=ResourceLocation.parse("celestech:air_intake");
    private static final class Axle {
        double last=Double.NaN;
        boolean powered;
        float degrees;
        float sample(double time,boolean next) {
            double delta=time-last;
            if (next && powered && delta>0 && delta<=2)
                degrees=(float)((degrees+delta*13.5)%360.0);
            last=time;
            powered=next;
            return degrees;
        }
    }

    private final Map<BlockEntity,Axle> visible=new WeakHashMap<>();
    private final BlockRenderDispatcher blocks;
    private static final ClassValue<Method> RUN=new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            if (!type.getName().equals("com.crist.celestech.aire.TomaAireBE")) return null;
            try {
                return type.getMethod("trabaja");
            } catch (ReflectiveOperationException | SecurityException missing) {
                return null;
            }
        }
    };

    private IntakeRotor(BlockRenderDispatcher blocks) { this.blocks=blocks; }

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(KEY).ifPresent(type->bind(event,type));
    }

    private static <E extends BlockEntity> void bind(EntityRenderersEvent.RegisterRenderers event,BlockEntityType<E> type) {
        event.registerBlockEntityRenderer(type,context->new IntakeRotor<>(context.getBlockRenderDispatcher()));
    }

    @Override public void render(T part,float partial,PoseStack pose,MultiBufferSource out,int light,int overlay) {
        if (part.isRemoved() || part.getLevel()==null || !KEY.equals(BuiltInRegistries.BLOCK.getKey(part.getBlockState().getBlock()))) return;
        var fan=FormedMasterRenderer.model("exile_core:formed/intake_fan");
        if (fan==null) return;
        boolean on=false;
        try {
            Method flag=RUN.get(part.getClass());
            on=flag!=null && Boolean.TRUE.equals(flag.invoke(part));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Unknown revisions show a stationary impeller.
        }
        var axle=visible.computeIfAbsent(part,key->new Axle());
        float angle=axle.sample((double)part.getLevel().getGameTime()+partial,on);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-.5,-.5,-.5);
        blocks.getModelRenderer().renderModel(pose.last(),out.getBuffer(Sheets.cutoutBlockSheet()),null,
                fan,1,1,1,light,overlay);
        pose.popPose();
    }
}
