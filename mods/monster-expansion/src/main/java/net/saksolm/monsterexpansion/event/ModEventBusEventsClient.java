package net.saksolm.monsterexpansion.event;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.saksolm.monsterexpansion.item.ClientExtensionsProvider;
import net.saksolm.monsterexpansion.item.ModItems;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.client.DistortionShader;
import net.saksolm.monsterexpansion.client.GreatswordChargeGlintLayer;
import net.saksolm.monsterexpansion.client.ModRenderProperties;
import net.saksolm.monsterexpansion.client.QuestCompletedShader;
import net.saksolm.monsterexpansion.client.QuestHudOverlay;
import net.saksolm.monsterexpansion.client.QuestRippleShader;
import net.saksolm.monsterexpansion.client.SplitTextShader;
import net.saksolm.monsterexpansion.data.ArmorDataManager;
import net.saksolm.monsterexpansion.data.WeaponDataManager;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.client.BigDustParticle;
import net.saksolm.monsterexpansion.particles.client.BigFlameBallParticle;
import net.saksolm.monsterexpansion.particles.client.BreathParticle;
import net.saksolm.monsterexpansion.particles.client.CoreMistParticle;
import net.saksolm.monsterexpansion.particles.client.DebrisParticle;
import net.saksolm.monsterexpansion.particles.client.DrivingWindParticle;
import net.saksolm.monsterexpansion.particles.client.DustParticle;
import net.saksolm.monsterexpansion.particles.client.FlameBallParticle;
import net.saksolm.monsterexpansion.particles.client.FlameGlobParticle;
import net.saksolm.monsterexpansion.particles.client.FlashParticle;
import net.saksolm.monsterexpansion.particles.client.FrostMoteParticle;
import net.saksolm.monsterexpansion.particles.client.IceShardParticle;
import net.saksolm.monsterexpansion.particles.client.ShockwaveParticle;
import net.saksolm.monsterexpansion.particles.client.SmokeParticle;
import net.saksolm.monsterexpansion.particles.client.SoundMineSphereParticle;
import net.saksolm.monsterexpansion.particles.client.SoundRippleParticle;
import net.saksolm.monsterexpansion.particles.client.StunStarParticle;
import net.saksolm.monsterexpansion.particles.client.TrackflyGoldParticle;
import net.saksolm.monsterexpansion.particles.client.TrackflyParticle;
import net.saksolm.monsterexpansion.particles.client.VolatileGlobParticle;

@EventBusSubscriber(
   modid = "monsterexpansion",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public class ModEventBusEventsClient {
   private static final IClientItemExtensions ARMOR_RENDER_PROPERTIES = new ModRenderProperties();

   public static IClientItemExtensions getArmorRenderProperties() {
      return ARMOR_RENDER_PROPERTIES;
   }

   @SubscribeEvent
   public static void registerParticles(RegisterParticleProvidersEvent event) {
      event.registerSpriteSet((ParticleType)ModParticles.SHOCKWAVE.get(), ShockwaveParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.SOUND_RIPPLE.get(), SoundRippleParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.SOUND_MINE_SPHERE.get(), SoundMineSphereParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.DEBRIS.get(), DebrisParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.DUST.get(), DustParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.BIG_DUST.get(), BigDustParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.FLASH.get(), FlashParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.CORE_MIST.get(), CoreMistParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.DRIVING_WIND.get(), DrivingWindParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.ICE_SHARD.get(), IceShardParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.FROST_MOTE.get(), FrostMoteParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.VOLATILE_GLOB.get(), VolatileGlobParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.STUN_STAR.get(), StunStarParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.BREATH.get(), BreathParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.FLAME_GLOB.get(), FlameGlobParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.FLAME_BALL.get(), FlameBallParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.BIG_FLAME_BALL.get(), BigFlameBallParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.SMOKE.get(), SmokeParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.TRACKFLY.get(), TrackflyParticle.Provider::new);
      event.registerSpriteSet((ParticleType)ModParticles.TRACKFLY_GOLD.get(), TrackflyGoldParticle.Provider::new);
   }

   @SubscribeEvent
   public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
      event.registerReloadListener(WeaponDataManager.INSTANCE);
      event.registerReloadListener(ArmorDataManager.INSTANCE);
   }

   @SubscribeEvent
   public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
      event.registerShader(
         new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rendertype_split_text_bevel"), DefaultVertexFormat.POSITION_TEX),
         shader -> SplitTextShader.BEVEL_INSTANCE = shader
      );
      event.registerShader(
         new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rendertype_distortion_entity"), DefaultVertexFormat.NEW_ENTITY),
         shader -> DistortionShader.ENTITY_INSTANCE = shader
      );
      event.registerShader(
         new ShaderInstance(
            event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rendertype_distortion_particle"), DefaultVertexFormat.PARTICLE
         ),
         shader -> DistortionShader.PARTICLE_INSTANCE = shader
      );
      event.registerShader(
         new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rendertype_entity_refraction"), DefaultVertexFormat.NEW_ENTITY),
         shader -> DistortionShader.ENTITY_REFRACTION_INSTANCE = shader
      );
      event.registerShader(
         new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "particle_refraction"), DefaultVertexFormat.PARTICLE),
         shader -> DistortionShader.PARTICLE_REFRACTION_INSTANCE = shader
      );
      event.registerShader(
         new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rendertype_quest_ripple"), DefaultVertexFormat.POSITION_TEX),
         shader -> QuestRippleShader.RIPPLE_INSTANCE = shader
      );
      event.registerShader(
         new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rendertype_quest_completed"), DefaultVertexFormat.POSITION_TEX),
         shader -> QuestCompletedShader.COMPLETED_INSTANCE = shader
      );
   }

   @SubscribeEvent
   public static void onRegisterGuiOverlays(RegisterGuiLayersEvent event) {
      event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "quest_hud"), QuestHudOverlay.INSTANCE);
   }

   /** Forge's Item#initializeClient, registered the NeoForge 1.21.1 way. */
   @SubscribeEvent
   public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
      for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
         Item item = entry.get();
         if (item instanceof ClientExtensionsProvider provider) {
            provider.initializeClient(extensions -> event.registerItem(extensions, item));
         }
      }
   }

   @SubscribeEvent
   public static void addRenderLayers(AddLayers event) {
      event.getSkins().forEach(skin -> {
         PlayerRenderer renderer = (PlayerRenderer)event.getSkin(skin);
         if (renderer != null) {
            renderer.addLayer(new GreatswordChargeGlintLayer(renderer));
         }
      });
   }
}
