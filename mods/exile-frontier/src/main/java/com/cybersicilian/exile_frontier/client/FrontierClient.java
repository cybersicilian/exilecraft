package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.CaretakerModel;
import com.cybersicilian.exile_frontier.client.model.FoundryKeeperGeoModel;
import com.cybersicilian.exile_frontier.client.model.KaplanGeoModel;
import com.cybersicilian.exile_frontier.client.model.LooseStormGeoModel;
import com.cybersicilian.exile_frontier.client.model.OrreryPlanetGeoModel;
import com.cybersicilian.exile_frontier.client.model.SlagRegentGeoModel;
import com.cybersicilian.exile_frontier.client.model.SplinterMatriarchGeoModel;
import com.cybersicilian.exile_frontier.client.model.SplinterlingGeoModel;
import com.cybersicilian.exile_frontier.client.model.TollingBellGeoModel;
import com.cybersicilian.exile_frontier.client.model.TollingRingGeoModel;
import com.cybersicilian.exile_frontier.client.model.MossbackEngineGeoModel;
import com.cybersicilian.exile_frontier.client.model.OozeRegentGeoModel;
import com.cybersicilian.exile_frontier.client.model.GuardDroneGeoModel;
import com.cybersicilian.exile_frontier.client.model.ThrummotherGeoModel;
import com.cybersicilian.exile_frontier.client.model.SelenarchGeoModel;
import com.cybersicilian.exile_frontier.client.model.AnuGeoModel;
import com.cybersicilian.exile_frontier.client.model.DreadLichGeoModel;
import com.cybersicilian.exile_frontier.client.model.VohrYmTeratGeoModel;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FrontierClient {
    private FrontierClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FrontierRegistries.TOLLING_RING.get(), c -> new BossGeoRenderer<>(c, new TollingRingGeoModel(), 1.6F));
        event.registerEntityRenderer(FrontierRegistries.TOLLING_BELL.get(), c -> new BossGeoRenderer<>(c, new TollingBellGeoModel(), 0.35F));
        event.registerEntityRenderer(com.cybersicilian.exile_frontier.boss.StarStreak.TYPE.get(), NoopRenderer::new); // drawn as its particles
        event.registerEntityRenderer(FrontierRegistries.ARCHON_PATTERN.get(), NoopRenderer::new); // rime particles until its frost model (#3112)
        event.registerEntityRenderer(FrontierRegistries.CHORD_NOTE.get(), c -> new BossGeoRenderer<>(c,
                new software.bernie.geckolib.model.DefaultedEntityGeoModel<com.cybersicilian.exile_frontier.boss.echoes.ChordNoteEntity>(
                        ExileFrontier.id("chord_note")), 0.0F));
        event.registerEntityRenderer(FrontierRegistries.VOICE_ANSWER.get(), c -> new BossGeoRenderer<>(c,
                new software.bernie.geckolib.model.DefaultedEntityGeoModel<com.cybersicilian.exile_frontier.boss.echoes.VoiceAnswerEntity>(
                        ExileFrontier.id("first_voice")), 0.0F)); // the Voice's own figure
        event.registerEntityRenderer(FrontierRegistries.FALL_GHOST.get(), FallGhostRenderer::new); // see-through, blue-white
        event.registerEntityRenderer(FrontierRegistries.FOUNDRY_KEEPER.get(), c -> new BossGeoRenderer<>(c, new FoundryKeeperGeoModel(), 1.3F));
        event.registerEntityRenderer(FrontierRegistries.CAST_COPY.get(), CastCopyRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.SLAG_REGENT.get(), c -> new BossGeoRenderer<>(c, new SlagRegentGeoModel(), 1.2F));
        event.registerEntityRenderer(FrontierRegistries.MOLTEN_GLOB.get(), c -> new BossShotRenderer<>(c, "molten_glob"));
        event.registerEntityRenderer(FrontierRegistries.FLUE_JET.get(), c -> new BossShotRenderer<>(c, "flue_jet"));
        event.registerEntityRenderer(FrontierRegistries.GALE_ORRERY.get(), GaleOrreryRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.ORRERY_PLANET.get(), c -> new BossGeoRenderer<>(c, new OrreryPlanetGeoModel(), 0.3F));
        event.registerEntityRenderer(FrontierRegistries.LOOSE_STORM.get(), c -> new BossGeoRenderer<>(c, new LooseStormGeoModel(), 0.0F));
        event.registerEntityRenderer(FrontierRegistries.SPLINTER_MATRIARCH.get(), c -> new BossGeoRenderer<>(c, new SplinterMatriarchGeoModel(), 1.4F));
        event.registerEntityRenderer(FrontierRegistries.STRAND_PEG.get(), StrandPegRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.VOHR_YM_TERAT.get(), c -> new BossGeoRenderer<>(c, new VohrYmTeratGeoModel(), 1.1F));
        event.registerEntityRenderer(FrontierRegistries.VOHR_SPIKE.get(), c -> new BossShotRenderer<>(c, "vohr_spike"));
        event.registerEntityRenderer(FrontierRegistries.THRUMMOTHER.get(), c -> new BossGeoRenderer<>(c, new ThrummotherGeoModel(), 1.6F));
        event.registerEntityRenderer(FrontierRegistries.GUARD_DRONE.get(), c -> new BossGeoRenderer<>(c, new GuardDroneGeoModel(), 0.4F));
        event.registerEntityRenderer(com.cybersicilian.exile_frontier.boss.thrummother.ThrumRegistry.CURTAIN.get(), ThrumCurtainRenderer::new); // its wall of bees (#2652)
        event.registerEntityRenderer(com.cybersicilian.exile_frontier.boss.thrummother.ThrumRegistry.HEAT_BALL.get(), NoopRenderer::new); // drawn as its bees
        event.registerEntityRenderer(com.cybersicilian.exile_frontier.boss.thrummother.ThrumRegistry.HEAT_BALL.get(), ThrumHeatBallRenderer::new); // its pulsing shell (#2652)
        event.registerEntityRenderer(FrontierRegistries.OOZE_REGENT.get(), c -> new BossGeoRenderer<>(c, new OozeRegentGeoModel(), 1.8F));
        event.registerEntityRenderer(FrontierRegistries.MOSSBACK_ENGINE.get(), c -> new BossGeoRenderer<>(c, new MossbackEngineGeoModel(), 2.0F));
        event.registerEntityRenderer(FrontierRegistries.SELENARCH.get(), c -> new BossGeoRenderer<>(c, new SelenarchGeoModel(), 3.0F));
        event.registerEntityRenderer(FrontierRegistries.SELENARCH_SLAB.get(), c -> new BossShotRenderer<>(c, "selenarch_slab"));
        event.registerEntityRenderer(FrontierRegistries.ANU.get(), c -> new BossGeoRenderer<>(c, new AnuGeoModel(), 1.5F));
        event.registerEntityRenderer(FrontierRegistries.DREAD_LICH.get(), c -> new BossGeoRenderer<>(c, new DreadLichGeoModel(), 1.2F));
        event.registerEntityRenderer(FrontierRegistries.COLD_SKULL.get(), c -> new BossShotRenderer<>(c, "cold_skull"));
        event.registerEntityRenderer(FrontierRegistries.DREAD_QUEEN.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.DreadQueenGeoModel(), 1.6F));
        event.registerEntityRenderer(FrontierRegistries.DREAD_RIDER.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.DreadRiderGeoModel(), 1.0F));
        event.registerEntityRenderer(FrontierRegistries.CROWN_BOLT.get(), c -> new BossShotRenderer<>(c, "crown_bolt"));
        event.registerEntityRenderer(FrontierRegistries.PRISM_CHOIR.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.PrismChoirGeoModel(), 3.0F));
        event.registerEntityRenderer(FrontierRegistries.ECHO_BELL.get(), EchoBellRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.HOLLOW_STAR.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.HollowStarGeoModel(), 0.0F)
                .withScale(2.0F)); // built at 12 blocks, drawn at its 24
        event.registerEntityRenderer(FrontierRegistries.HOARD_STAR.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.HoardStarGeoModel(), 0.0F));
        event.registerEntityRenderer(com.cybersicilian.exile_frontier.boss.mossback.MossbackRegistry.MOSSBACK_PLATE.get(),
                c -> new BossGeoRenderer<>(c, new com.cybersicilian.exile_frontier.client.model.MossbackPlateGeoModel(), 0.6F));
        for (var echo : com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo.values()) {
            var type = switch (echo) {
                case FALL -> FrontierRegistries.REMEMBERED_FALL.get();
                case CHORD -> FrontierRegistries.BROKEN_CHORD.get();
                case VOICE -> FrontierRegistries.FIRST_VOICE.get();
            };
            event.registerEntityRenderer(type, c -> new BossGeoRenderer<>(c,
                    new com.cybersicilian.exile_frontier.client.model.EchoGeoModel(echo), echo.width * 0.6F));
        }
        event.registerEntityRenderer(FrontierRegistries.ARCHON.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.ArchonGeoModel(), 0.8F));
        event.registerEntityRenderer(FrontierRegistries.GLEAM_CONSORT.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.GleamConsortGeoModel(), 2.6F));
        event.registerEntityRenderer(FrontierRegistries.GLEAM_SHARD.get(), c -> new BossShotRenderer<>(c, "gleam_shard"));
        event.registerEntityRenderer(FrontierRegistries.GLEAMLET.get(), c -> new BossGeoRenderer<>(c,
                new software.bernie.geckolib.model.DefaultedEntityGeoModel<com.cybersicilian.exile_frontier.boss.consort.GleamletEntity>(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "gleamlet")), 0.4F)); // (#3147)
        event.registerEntityRenderer(FrontierRegistries.ESCAPEMENT.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.EscapementGeoModel(), 2.0F));
        event.registerEntityRenderer(FrontierRegistries.ESCAPEMENT_TOOTH.get(), c -> new BossShotRenderer<>(c, "escapement_tooth"));
        event.registerEntityRenderer(FrontierRegistries.CRUCIBLE_WYRM.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.CrucibleWyrmGeoModel(), 3.0F));
        event.registerEntityRenderer(FrontierRegistries.KILN_GLOB.get(), c -> new BossShotRenderer<>(c, "kiln_glob"));
        event.registerEntityRenderer(FrontierRegistries.WYRM_BUBBLE.get(), NoopRenderer::new); // embers until its glass model (#3145)
        event.registerEntityRenderer(FrontierRegistries.ARC_MOTE.get(), NoopRenderer::new); // sparks until its glow model (#3146)
        event.registerEntityRenderer(FrontierRegistries.ARC_TYRANT.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.ArcTyrantGeoModel(), 1.6F));
        event.registerEntityRenderer(FrontierRegistries.ANU.get(), c -> new BossGeoRenderer<>(c, new AnuGeoModel(), 1.5F));
        event.registerEntityRenderer(FrontierRegistries.DREAD_LICH.get(), c -> new BossGeoRenderer<>(c, new DreadLichGeoModel(), 1.2F));
        event.registerEntityRenderer(FrontierRegistries.COLD_SKULL.get(), c -> new BossShotRenderer<>(c, "cold_skull"));
        event.registerEntityRenderer(FrontierRegistries.DREAD_QUEEN.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.DreadQueenGeoModel(), 1.6F));
        event.registerEntityRenderer(FrontierRegistries.DREAD_RIDER.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.DreadRiderGeoModel(), 1.0F));
        event.registerEntityRenderer(FrontierRegistries.CROWN_BOLT.get(), c -> new BossShotRenderer<>(c, "crown_bolt"));
        event.registerEntityRenderer(com.cybersicilian.exile_frontier.boss.mossback.MossbackRegistry.MOSSBACK_COG.get(),
                c -> new BossShotRenderer<>(c, "mossback_cog"));
        event.registerEntityRenderer(FrontierRegistries.MATRIARCH_SHARD.get(), c -> new BossShotRenderer<>(c, "matriarch_shard"));
        event.registerEntityRenderer(FrontierRegistries.MATRIARCH_GLOB.get(), c -> new BossShotRenderer<>(c, "matriarch_glob"));
        event.registerEntityRenderer(FrontierRegistries.EGG_SAC.get(), c -> new BossGeoRenderer<>(c,
                new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "egg_sac")), 0.2F));
        event.registerEntityRenderer(FrontierRegistries.SPLINTERLING.get(), c -> new BossGeoRenderer<>(c, new SplinterlingGeoModel(), 0.4F));
        event.registerEntityRenderer(FrontierRegistries.SPLINTER.get(), c -> new BossGeoRenderer<>(c,
                new com.cybersicilian.exile_frontier.client.model.SplinterGeoModel(), 0.25F));
        event.registerEntityRenderer(FrontierRegistries.KAPLAN.get(), c -> new BossGeoRenderer<>(c, new KaplanGeoModel(), 0.0F)
                .withScale(2.0F)); // built at 19 blocks, drawn at his 38 (docs/bosses/README.md § Building a boss's look)
        event.registerEntityRenderer(FrontierRegistries.SPAN_KEY.get(), SpanKeyRenderer::new);
        // A boss's part hitboxes are seen through the boss's own model; they draw nothing themselves.
        event.registerEntityRenderer(FrontierRegistries.BOSS_PART.get(), NoopRenderer::new);
        event.registerEntityRenderer(FrontierRegistries.CARETAKER.get(), CaretakerRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.CRYOPOD_ENTITY.get(), CryopodRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.SPECIMEN_GLASS_ENTITY.get(), SpecimenGlassRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.RECKONING_BOARD_ENTITY.get(), ReckoningBoardRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.WORKS_ENTITY.get(), FoundryWorksClient::renderer);
        event.registerBlockEntityRenderer(FrontierRegistries.BOSS_OMEN_ENTITY.get(), BossOmenRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.LOOTED_CORPSE_ENTITY.get(), CorpseRenderer::new);
        event.registerBlockEntityRenderer(FrontierRegistries.CARVED_STONE_ENTITY.get(), CarvedStoneRenderer::new);
    }

    @SubscribeEvent
    public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        com.cybersicilian.exile_frontier.wake.ReckoningBoardBlock.openScreen =
                board -> net.minecraft.client.Minecraft.getInstance().setScreen(new ReckoningBoardScreen(board));
        com.cybersicilian.exile_core.sky.client.ClientSky.hold(SandsTwilight.HOLD);
        com.cybersicilian.exile_frontier.boss.omen.BossOmenBlockEntity.displays = BossOmenDisplay::new;
    }

    /** A boss omen's item draws its boss. */
    @SubscribeEvent
    public static void registerItemExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private @Nullable BossOmenItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new BossOmenItemRenderer();
                return renderer;
            }
        }, FrontierRegistries.BOSS_OMEN_ITEM.get());
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CaretakerModel.LAYER, CaretakerModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(com.cybersicilian.exile_frontier.ziggurat.ZigguratRegistry.GLINT.get(), GlintParticle.Provider::new);
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(CryopodRenderer.DOOR);
        FoundryWorksClient.models(event::register);
    }
}
