package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.FairyEntity;
import com.cybersicilian.terramity.entity.GnomeEntity;
import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.entity.boss.GobEntity;
import com.cybersicilian.terramity.entity.spire.DungeonEffigyEntity;
import com.cybersicilian.terramity.entity.spire.DungeonSentryEntity;
import com.cybersicilian.terramity.entity.spire.StygianSoulEntity;
import com.cybersicilian.terramity.entity.spire.TrialGuardianEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Client wiring: entity renderers and particles (the screen shake is {@link Shake}). */
@EventBusSubscriber(modid = Terramity.MOD_ID, value = Dist.CLIENT)
public final class PortClient {
    private PortClient() {
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        PortEntities.FAIRIES.forEach(type -> event.registerEntityRenderer(type.get(), FairyRenderer::new));
        event.registerEntityRenderer(PortEntities.CAVE_GNOME.get(), ctx -> translucent(ctx, "gnome", (GnomeEntity g) -> g.texture(), 1F, 0.3F));
        event.registerEntityRenderer(PortEntities.ROYAL_GNOME.get(), ctx -> translucent(ctx, "gnome", (GnomeEntity g) -> g.texture(), 1F, 0.3F));
        event.registerEntityRenderer(PortEntities.GOB.get(), ctx -> translucent(ctx, "gob", (GobEntity g) -> "gob", GobEntity.SCALE, 0.5F));
        event.registerEntityRenderer(PortEntities.SOULSHOT.get(), NoopRenderer::new);
        event.registerEntityRenderer(PortEntities.TRIAL_GUARDIAN.get(), ctx -> glowing(translucent(ctx, "trial_guardian",
                (TrialGuardianEntity g) -> g.phase2() ? "trial_guardian_2" : "trial_guardian", TrialGuardianEntity.SCALE, 1F),
                g -> g.phase2() ? "trial_guardian_2_e" : "trial_guardian_e"));
        event.registerEntityRenderer(PortEntities.DUNGEON_EFFIGY.get(), ctx -> glowing(translucent(ctx, "dungeon_effigy",
                (DungeonEffigyEntity e) -> "dungeon_effigy", 0.8F, 0.5F), e -> "dungeon_effigy_e"));
        event.registerEntityRenderer(PortEntities.DUNGEON_SENTRY.get(), ctx -> glowing(translucent(ctx, "dungeon_sentry",
                (DungeonSentryEntity e) -> "dungeon_sentry", 1F, 0F), e -> "dungeon_sentry_e"));
        event.registerEntityRenderer(PortEntities.STYGIAN_SOUL.get(), ctx -> translucent(ctx, "stygian_soul",
                (StygianSoulEntity e) -> "stygian_soul", 1F, 0F));
        event.registerEntityRenderer(PortEntities.SOUL_LASER.get(), NoopRenderer::new);
        SnifferRenderers.register(event);
    }

    static <T extends net.minecraft.world.entity.LivingEntity & GeoAnimatable> GeoEntityRenderer<T> glowing(
            GeoEntityRenderer<T> renderer, java.util.function.Function<T, String> glow) {
        renderer.addRenderLayer(new GlowLayer<>(renderer, glow));
        return renderer;
    }

    @SubscribeEvent
    static void particles(RegisterParticleProvidersEvent event) {
        PortParticle.register(event);
    }

    /**
     * Terramity's usual mob renderer: one geo and animation file by name, the texture chosen per entity, drawn
     * translucent; bosses stand through their death clip instead of tipping over.
     */
    static <T extends net.minecraft.world.entity.LivingEntity & GeoAnimatable> GeoEntityRenderer<T> translucent(
            EntityRendererProvider.Context ctx, String model, java.util.function.Function<T, String> texture, float scale, float shadow) {
        GeoEntityRenderer<T> renderer = new GeoEntityRenderer<>(ctx, new PortGeoModel<>(model, model, texture)) {
            {
                shadowRadius = shadow;
            }

            @Override
            public RenderType getRenderType(T entity, ResourceLocation tex, MultiBufferSource buffers, float partialTick) {
                return RenderType.entityTranslucent(tex);
            }

            @Override
            protected float getDeathMaxRotation(T entity) {
                return entity instanceof com.cybersicilian.terramity.entity.boss.PortBoss ? 0F : super.getDeathMaxRotation(entity);
            }
        };
        return renderer.withScale(scale);
    }

    /** Terramity draws fairies translucent, with a full-bright glow texture over them. */
    static final class FairyRenderer extends GeoEntityRenderer<FairyEntity> {
        FairyRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context) {
            super(context, new PortGeoModel<>("bluefairy", "bluefairy", f -> "fairy" + f.colour().name()));
            addRenderLayer(new GlowLayer<>(this, f -> "fairy" + f.colour().name() + "glow"));
            shadowRadius = 0.2F;
        }

        @Override
        public RenderType getRenderType(FairyEntity fairy, ResourceLocation texture,
                                        net.minecraft.client.renderer.MultiBufferSource buffers, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }
    }
}
