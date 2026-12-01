package net.saksolm.monsterexpansion;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.saksolm.monsterexpansion.block.ModBlockEntities;
import net.saksolm.monsterexpansion.block.ModBlocks;
import net.saksolm.monsterexpansion.block.ModPaintings;
import net.saksolm.monsterexpansion.compat.EpicFightCompat;
import net.saksolm.monsterexpansion.config.ModConfig;
import net.saksolm.monsterexpansion.config.RollConfig;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.client.ArborixRenderer;
import net.saksolm.monsterexpansion.entity.client.DistortionOrbRenderer;
import net.saksolm.monsterexpansion.entity.client.EmptyRenderer;
import net.saksolm.monsterexpansion.entity.client.FlashArrowRenderer;
import net.saksolm.monsterexpansion.entity.client.HeavingGroundRenderer;
import net.saksolm.monsterexpansion.entity.client.IceSpikeMarkerRenderer;
import net.saksolm.monsterexpansion.entity.client.IgnathosRenderer;
import net.saksolm.monsterexpansion.entity.client.IgnathosTailRenderer;
import net.saksolm.monsterexpansion.entity.client.KobekoRenderer;
import net.saksolm.monsterexpansion.entity.client.LeivekilthRenderer;
import net.saksolm.monsterexpansion.entity.client.LeivekilthTailRenderer;
import net.saksolm.monsterexpansion.entity.client.RakothRenderer;
import net.saksolm.monsterexpansion.entity.client.RakothTailRenderer;
import net.saksolm.monsterexpansion.entity.client.RhyzaRenderer;
import net.saksolm.monsterexpansion.entity.client.RhyzaTailRenderer;
import net.saksolm.monsterexpansion.entity.client.ShockwaveRenderer;
import net.saksolm.monsterexpansion.entity.client.SkrytheRenderer;
import net.saksolm.monsterexpansion.entity.client.SkrytheTailRenderer;
import net.saksolm.monsterexpansion.entity.client.SmashedGroundRenderer;
import net.saksolm.monsterexpansion.entity.client.SoundMineRenderer;
import net.saksolm.monsterexpansion.entity.client.SoundSphereRenderer;
import net.saksolm.monsterexpansion.entity.client.SupercooledOrbRenderer;
import net.saksolm.monsterexpansion.entity.client.TarSlugMarkerRenderer;
import net.saksolm.monsterexpansion.entity.client.YellowLightningMarkerRenderer;
import net.saksolm.monsterexpansion.event.KillEventHandler;
import net.saksolm.monsterexpansion.item.ModCreativeModTabs;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.item.armor.ModAttributes;
import net.saksolm.monsterexpansion.mixin.RangedAttributeAccessor;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.recipe.FoundryTriggers;
import net.saksolm.monsterexpansion.screen.ArborixScreen;
import net.saksolm.monsterexpansion.screen.FoundryScreen;
import net.saksolm.monsterexpansion.screen.KobekoScreen;
import net.saksolm.monsterexpansion.screen.ModMenuTypes;
import net.saksolm.monsterexpansion.screen.MonsterScreen;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import net.saksolm.monsterexpansion.util.ModItemProperties;
import net.saksolm.monsterexpansion.worldgen.ModStructureProcessors;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod("monsterexpansion")
public class MonsterExpansion {
   public static final String MOD_ID = "monsterexpansion";
   public static final Logger LOGGER = LogManager.getLogger("monsterexpansion");
   public static final boolean DEBUG_MODE = false;
   public static final ResourceLocation ROTATED_PROPERTY = new ResourceLocation("monsterexpansion", "is_rotated");

   public MonsterExpansion() {
      IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
      modEventBus.addListener(this::commonSetup);
      ModLoadingContext.get().registerConfig(Type.SERVER, ModConfig.SERVER_SPEC);
      ModLoadingContext.get().registerConfig(Type.COMMON, RollConfig.SPEC, "monsterexpansion-rolls.toml");
      ModLoadingContext.get().registerConfig(Type.CLIENT, ModConfig.CLIENT_SPEC);
      ModNetwork.register();
      ModAttributes.register(modEventBus);
      ModItems.register(modEventBus);
      ModCreativeModTabs.register(modEventBus);
      ModParticles.register(modEventBus);
      ModSounds.register(modEventBus);
      ModEntities.register(modEventBus);
      ModBlocks.register(modEventBus);
      ModBlockEntities.register(modEventBus);
      ModMenuTypes.register(modEventBus);
      ModEffects.register(modEventBus);
      ModPaintings.register(modEventBus);
      ModStructureProcessors.register(modEventBus);
      FoundryTriggers.register();
      modEventBus.addListener(this::addCreative);
   }

   private void commonSetup(FMLCommonSetupEvent event) {
      ((RangedAttributeAccessor)Attributes.MAX_HEALTH).setMaxValue(Double.MAX_VALUE);
      MinecraftForge.EVENT_BUS.register(this);
      MinecraftForge.EVENT_BUS.register(new KillEventHandler());
      if (ModList.get().isLoaded("epicfight")) {
         EpicFightCompat.registerCompat();
         MinecraftForge.EVENT_BUS.register(EpicFightCompat.class);
      }
   }

   private void addCreative(BuildCreativeModeTabContentsEvent event) {
   }

   @SubscribeEvent
   public void onServerStarting(ServerStartingEvent event) {
   }

   @EventBusSubscriber(
      modid = "monsterexpansion",
      bus = Bus.MOD,
      value = {Dist.CLIENT}
   )
   public static class ClientModEvents {
      @SubscribeEvent
      public static void onClientSetup(FMLClientSetupEvent event) {
         event.enqueueWork(
            () -> {
               ModItemProperties.addCustomItemProperties();
               EntityRenderers.register((EntityType)ModEntities.KOBEKO.get(), KobekoRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.ARBORIX.get(), ArborixRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SKRYTHE.get(), SkrytheRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SKRYTHE_TAIL.get(), SkrytheTailRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.RHYZA.get(), RhyzaRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.RHYZA_TAIL.get(), RhyzaTailRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.LEIVEKILTH.get(), LeivekilthRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.LEIVEKILTH_TAIL.get(), LeivekilthTailRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.RAKOTH.get(), RakothRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.RAKOTH_TAIL.get(), RakothTailRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.IGNATHOS.get(), IgnathosRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.IGNATHOS_TAIL.get(), IgnathosTailRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SUPERCOOLED_ORB.get(), SupercooledOrbRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.VOLATILE_GLOB.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.FLAME_GLOB.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.BIG_FLAME_GLOB.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.ICE_SPIKE_MARKER.get(), IceSpikeMarkerRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.TAR_SLUG_MARKER.get(), TarSlugMarkerRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.DISTORTION_ORB.get(), DistortionOrbRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SOUND_MINE.get(), SoundMineRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SHOCKWAVE.get(), ShockwaveRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SOUND_SPHERE.get(), SoundSphereRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.FLASH_ARROW.get(), FlashArrowRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.HEAVING_GROUND_EFFECT.get(), HeavingGroundRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SMASHED_GROUND_EFFECT.get(), SmashedGroundRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.YELLOW_LIGHTNING_MARKER.get(), YellowLightningMarkerRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.SKRYTHE_PART.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.RHYZA_PART.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.LEIVEKILTH_PART.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.RAKOTH_PART.get(), EmptyRenderer::new);
               EntityRenderers.register((EntityType)ModEntities.IGNATHOS_PART.get(), EmptyRenderer::new);
               MenuScreens.register((MenuType)ModMenuTypes.SKRYTHE_MENU.get(), MonsterScreen::new);
               MenuScreens.register((MenuType)ModBlocks.FOUNDRY_MENU.get(), FoundryScreen::new);
               MenuScreens.register((MenuType)ModMenuTypes.KOBEKO_MENU.get(), KobekoScreen::new);
               MenuScreens.register((MenuType)ModMenuTypes.ARBORIX_MENU.get(), ArborixScreen::new);
               ItemProperties.register(
                  (Item)ModItems.HORN_OF_THE_SHATTERCRY.get(), new ResourceLocation("monsterexpansion", "is_rotated"), (stack, level, livingEntity, seed) -> {
                     CompoundTag nbt = stack.getTag();
                     if (nbt != null && nbt.contains("is_rotated")) {
                        return nbt.getBoolean("is_rotated") ? 1.0F : 0.0F;
                     } else {
                        return 0.0F;
                     }
                  }
               );
            }
         );
      }
   }
}
