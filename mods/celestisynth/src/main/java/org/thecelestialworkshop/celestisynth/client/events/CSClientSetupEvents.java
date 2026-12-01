package org.thecelestialworkshop.celestisynth.client.events;

import org.thecelestialworkshop.celestisynth.Celestisynth;
import org.thecelestialworkshop.celestisynth.api.item.CSGeoItemClient;
import org.thecelestialworkshop.celestisynth.client.models.entity.projectile.FrostboundShardModel;
import org.thecelestialworkshop.celestisynth.client.models.entity.projectile.RainfallLaserModel;
import org.thecelestialworkshop.celestisynth.client.models.entity.projectile.SolarisBombModel;
import org.thecelestialworkshop.celestisynth.client.particles.*;
import org.thecelestialworkshop.celestisynth.client.renderers.entity.mob.StarMonolithRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.entity.mob.TraverserRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.entity.mob.VeilguardRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.entity.projectile.*;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.CSEffectEntityRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.NullRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.tooltips.AbilityComponent;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.tooltips.CSTooltipRenderer;
import org.thecelestialworkshop.celestisynth.client.renderers.misc.tooltips.PassiveComponent;
import org.thecelestialworkshop.celestisynth.common.registry.*;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.bus.api.SubscribeEvent;

public class CSClientSetupEvents {

    @SubscribeEvent
    public static void onRegisterRenderersEvent(final EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CSEntityTypes.TRAVERSER.get(), TraverserRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.VEILGUARD.get(), VeilguardRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.CS_EFFECT.get(), CSEffectEntityRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.CRESCENTIA_RANGED.get(), NullRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.BREEZEBREAKER_TORNADO.get(), NullRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.POLTERGEIST_WARD.get(), NullRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.RAINFALL_RAIN.get(), NullRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.FROSTBOUND_ICE_CAST.get(), NullRenderer::new);
        //event.registerEntityRenderer(CSEntityTypes.RAINFALL_LASER_MARKER.get(), RainfallLaserRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.KERES_SMASH.get(), NullRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.RAINFALL_ARROW.get(), RainfallLaserRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.FROSTBOUND_SHARD.get(), FrostboundShardRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.SOLARIS_BOMB.get(), SolarisBombRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.CRESCENTIA_DRAGON.get(), CrescentiaDragonRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.KERES_SHADOW.get(), KeresShadowRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.KERES_REND.get(), KeresRendRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.RAINFALL_TURRET.get(), RainfallTurretRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.STAR_MONOLITH.get(), StarMonolithRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.KERES_SLASH.get(), KeresSlashRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.KERES_SLASH_WAVE.get(), NullRenderer::new);
        event.registerEntityRenderer(CSEntityTypes.AQUAFLORA_CAMERA.get(), NullRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitionsEvent(final EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FrostboundShardModel.LAYER_LOCATION, FrostboundShardModel::createBodyLayer);
        event.registerLayerDefinition(RainfallLaserModel.LAYER_LOCATION, RainfallLaserModel::createBodyLayer);
        event.registerLayerDefinition(SolarisBombModel.LAYER_LOCATION, SolarisBombModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterTooltipComponent(final RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(CSTooltipRenderer.BorderData.class, (component) -> new CSTooltipRenderer.BorderRenderer());
        event.register(CSTooltipRenderer.MenuData.class, (component) -> new CSTooltipRenderer.MenuRenderer(component.tab()));
        event.register(AbilityComponent.Data.class, AbilityComponent.Renderer::new);
        event.register(PassiveComponent.Data.class, PassiveComponent.Renderer::new);
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(final RegisterClientExtensionsEvent event) {
        CSGeoItemClient.registerClientExtensions(event);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayersEvent(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Celestisynth.prefix("keres_carnage_incarnate"), CSGuiOverlays.KERES_CARNAGE_INCARNATE_OVERLAY);
    }

    @SubscribeEvent
    public static void onRegisterParticleProvidersEvent(final RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(CSParticleTypes.BREEZEBROKEN.get(), BreezebrokenParticle.Provider::new);
        event.registerSpriteSet(CSParticleTypes.RAINFALL_BEAM.get(), RainfallBeamParticle.Provider::new);
        event.registerSpriteSet(CSParticleTypes.RAINFALL_BEAM_QUASAR.get(), RainfallBeamParticle.Quasar.Provider::new);
        event.registerSpriteSet(CSParticleTypes.RAINFALL_ENERGY.get(), RainfallEnergyParticle.Provider::new);
        event.registerSpriteSet(CSParticleTypes.RAINFALL_ENERGY_SMALL.get(), RainfallEnergyParticle.Small.Provider::new);
        event.registerSpriteSet(CSParticleTypes.WATER_DROP.get(), WaterDropParticle.Provider::new);
        event.registerSpriteSet(CSParticleTypes.KERES_OMEN.get(), KeresOmenParticle.Provider::new);
        event.registerSpriteSet(CSParticleTypes.KERES_ASH.get(), SlowFallParticle.Ash.Provider::new);
        event.registerSpriteSet(CSParticleTypes.SOLARIS_FLAME.get(), SlowFallParticle.Provider::new);
        event.registerSpriteSet(CSParticleTypes.CRESCENTIA_FIREWORK_PURPLE.get(), CrescentiaFireworkParticle.Purple::new);
        event.registerSpriteSet(CSParticleTypes.CRESCENTIA_FIREWORK_PINK.get(), CrescentiaFireworkParticle.Pink::new);
        event.registerSpriteSet(CSParticleTypes.CRESCENTIA_FIREWORK_BLUE.get(), CrescentiaFireworkParticle.Blue::new);
    }

}
