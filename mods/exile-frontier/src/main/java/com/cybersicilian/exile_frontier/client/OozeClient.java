package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.ooze.GelCorkEntity;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRegentEntity;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Ooze Regent's slice-2 renderers (#2579), kept beside {@link FrontierClient} rather than in it: its glob on the
 * shared {@link BossShotRenderer} ({@code gel_glob}), and its gel corks on {@link BossGeoRenderer}, wearing the sky or
 * earth skin of the Regent that popped them ({@code gel_cork} / {@code gel_cork_earth}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class OozeClient {
    private OozeClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(OozeRegistry.GEL_GLOB.get(), c -> new BossShotRenderer<>(c, "gel_glob"));
        event.registerEntityRenderer(OozeRegistry.GEL_CORK.get(), c -> new BossGeoRenderer<>(c, new CorkModel(), 0.4F));
    }

    /** The cork's model, its texture by its Regent's variant. */
    private static final class CorkModel extends DefaultedEntityGeoModel<GelCorkEntity> {
        private static final ResourceLocation EARTH =
                ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "textures/entity/gel_cork_earth.png");

        CorkModel() {
            super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "gel_cork"));
        }

        @Override
        public ResourceLocation getTextureResource(GelCorkEntity cork) {
            return cork.variant() == OozeRegentEntity.Variant.EARTH ? EARTH : super.getTextureResource(cork);
        }
    }
}
