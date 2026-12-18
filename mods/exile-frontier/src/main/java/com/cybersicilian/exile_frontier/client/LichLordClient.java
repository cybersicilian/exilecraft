package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.lichlord.CourtPrisoner;
import com.cybersicilian.exile_frontier.boss.lichlord.LichLordEntity;
import com.cybersicilian.exile_frontier.boss.lichlord.LichLordRegistry;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Lich Lord's renderers, kept beside {@link FrontierClient} rather than in it. Stand-ins, both: he is drawn with
 * the Dread Lich's geometry, clips and skin ({@code textures/entity/dread_lich.png}, its {@code _cracks} beside it) at
 * seven blocks tall until his own model is made (docs/bosses/33-lich-lord.md § Model); a prisoner of his court is a
 * plain humanoid in the default skin until the pack's folk renderer dresses them.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LichLordClient {
    private LichLordClient() {
    }

    private static final String MODEL = "dread_lich";
    private static final float SCALE = 1.4F;
    private static final ResourceLocation PRISONER = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LichLordRegistry.LICH_LORD.get(),
                c -> new BossGeoRenderer<>(c, new Model(), 1.6F).withScale(SCALE));
        event.registerEntityRenderer(LichLordRegistry.COURT_PRISONER.get(), PrisonerRenderer::new);
    }

    private static final class Model extends DefaultedEntityGeoModel<LichLordEntity> {
        Model() {
            super(ExileFrontier.id(MODEL), true);
        }

        @Override
        public void setCustomAnimations(LichLordEntity lord, long instanceId, AnimationState<LichLordEntity> state) {
            super.setCustomAnimations(lord, instanceId, state);
            BossWear.apply(this, lord.parts());
        }
    }

    private static final class PrisonerRenderer extends HumanoidMobRenderer<CourtPrisoner, HumanoidModel<CourtPrisoner>> {
        PrisonerRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(CourtPrisoner prisoner) {
            return PRISONER;
        }
    }
}
