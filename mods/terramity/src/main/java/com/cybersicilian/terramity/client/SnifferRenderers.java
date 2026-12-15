package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.entity.sniffer.SnifferBeamEntity;
import com.cybersicilian.terramity.entity.sniffer.SpiritBombEntity;
import com.cybersicilian.terramity.entity.sniffer.SuperSnifferEntity;
import com.cybersicilian.terramity.entity.sniffer.UltraSnifferEntity;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * The sniffers' renderers (specs/sniffers.md §4.2, §5, §9): the bosses turn their heads toward what they look at;
 * the beams stretch their {@code whole} bone to the beam's length and aim their {@code center} bone like a head; the
 * beams and the spirit bomb are drawn translucent with the same texture again full-bright, so they glow.
 */
final class SnifferRenderers {
    private SnifferRenderers() {}

    static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PortEntities.SUPER_SNIFFER.get(), ctx -> boss(ctx, "super_sniffer",
                SuperSnifferEntity::texture, SuperSnifferEntity.MODEL_SCALE));
        event.registerEntityRenderer(PortEntities.ULTRA_SNIFFER.get(), ctx -> boss(ctx, "ultra_sniffer",
                UltraSnifferEntity::texture, UltraSnifferEntity.MODEL_SCALE));
        PortEntities.BEAMS.forEach(type -> event.registerEntityRenderer(type.get(), ctx -> glowing(ctx,
                new BeamModel(), b -> b.kind().texture)));
        event.registerEntityRenderer(PortEntities.SPIRIT_BOMB.get(), ctx -> glowing(ctx,
                new PortGeoModel<>("spirit_bomb", "spirit_bomb", (SpiritBombEntity b) -> "spirit_bomb"), b -> "spirit_bomb"));
    }

    private static <T extends LivingEntity & GeoAnimatable> GeoEntityRenderer<T> boss(EntityRendererProvider.Context ctx,
            String model, Function<T, String> texture, float scale) {
        GeoEntityRenderer<T> renderer = new GeoEntityRenderer<>(ctx, new LookingModel<>(model, texture)) {
            {
                shadowRadius = 1F;
            }

            @Override
            public RenderType getRenderType(T entity, ResourceLocation tex, MultiBufferSource buffers, float partialTick) {
                return RenderType.entityTranslucent(tex);
            }

            @Override
            protected float getDeathMaxRotation(T entity) {
                return 0F;
            }
        };
        return renderer.withScale(scale);
    }

    private static <T extends Entity & GeoAnimatable> GeoEntityRenderer<T> glowing(EntityRendererProvider.Context ctx,
            PortGeoModel<T> model, Function<T, String> texture) {
        GeoEntityRenderer<T> renderer = new GeoEntityRenderer<>(ctx, model) {
            {
                shadowRadius = 0F;
            }

            @Override
            public RenderType getRenderType(T entity, ResourceLocation tex, MultiBufferSource buffers, float partialTick) {
                return RenderType.entityTranslucent(tex);
            }
        };
        renderer.addRenderLayer(new GlowLayer<>(renderer, texture));
        return renderer;
    }

    /** A boss model whose {@code head} bone follows the head's pitch and yaw, as upstream's model did. */
    static final class LookingModel<T extends LivingEntity & GeoAnimatable> extends PortGeoModel<T> {
        LookingModel(String model, Function<T, String> texture) {
            super(model, model, texture);
        }

        @Override
        public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
            if (data == null) return;
            getBone("head").ifPresent(head -> {
                head.setRotX(data.headPitch() * Mth.DEG_TO_RAD);
                head.setRotY(data.netHeadYaw() * Mth.DEG_TO_RAD);
            });
        }
    }

    /**
     * The beam: {@code whole} is the beam's width across and its length along; {@code center} takes its aim. A beam
     * is not a living thing, so GeckoLib sets no body yaw and the aim goes on the bone, as a head's would. GeckoLib
     * hands head code its pitch and yaw negated, so the raw synced angles are negated here the same way.
     */
    static final class BeamModel extends PortGeoModel<SnifferBeamEntity> {
        BeamModel() {
            super("sniffer_kamehameha", "sniffer_kamehameha", b -> b.kind().texture);
        }

        @Override
        public void setCustomAnimations(SnifferBeamEntity beam, long instanceId, AnimationState<SnifferBeamEntity> state) {
            super.setCustomAnimations(beam, instanceId, state);
            float width = beam.tickCount <= 1 ? 0F : beam.kind().width;
            getBone("whole").ifPresent(whole -> {
                whole.setScaleX(width);
                whole.setScaleY(width);
                whole.setScaleZ(beam.tickCount <= 1 ? 0F : beam.length());
            });
            getBone("center").ifPresent(center -> {
                center.setRotX(-beam.pitch() * Mth.DEG_TO_RAD);
                center.setRotY(-Mth.wrapDegrees(beam.yaw()) * Mth.DEG_TO_RAD);
            });
        }
    }
}
