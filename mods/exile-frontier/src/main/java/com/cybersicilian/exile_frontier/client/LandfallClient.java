package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.client.model.BossWear;
import com.cybersicilian.exile_frontier.wilds.GleanerEntity;
import com.cybersicilian.exile_frontier.wilds.GloamhoundEntity;
import com.cybersicilian.exile_frontier.wilds.KnockerEntity;
import com.cybersicilian.exile_frontier.wilds.LandfallFauna;
import com.cybersicilian.exile_frontier.wilds.LandfallParts;
import com.cybersicilian.exile_frontier.wilds.MothEntity;
import com.cybersicilian.exile_frontier.wilds.RingBeast;
import com.cybersicilian.exile_frontier.wilds.RingFauna;
import com.cybersicilian.exile_frontier.wilds.RingParts;
import com.cybersicilian.exile_frontier.wilds.ScuttlerEntity;
import com.cybersicilian.exile_frontier.wilds.WightEntity;
import com.cybersicilian.exile_frontier.wilds.FlitterfangEntity;
import com.cybersicilian.exile_frontier.wilds.WildBeast;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Landfall fauna's renderers (docs/plans/mob-rosters.md), as {@link WildClient} draws the wild fauna's: each
 * family shares one model and its clips ({@code tide_scuttler}, {@code ember_moth}, {@code knocker},
 * {@code gleaner}, {@code gloamhound}), each form wears its own skin ({@code textures/entity/<form>.png}) at its own
 * scale ({@link LandfallParts}), and a broken zone hides by {@link BossWear}. A buried Mudback's model sinks until
 * only its shell top shows. The models and skins are stand-ins ({@code tools/textures/landfall_fauna.py}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class LandfallClient {
    /** How far a buried Mudback's model sinks, in model units before its scale. */
    private static final float SUNK = 6.0F;
    /** How far a sleeping Warden's model sits into the ground, and how far up a roosting Flitterfang's turns over, in model units. */
    private static final float SIT = 8.0F, HANG = 10.0F;

    private LandfallClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LandfallFauna.SHELLPICKER.get(), c -> new BossGeoRenderer<>(c, new Model<ScuttlerEntity>("tide_scuttler"), 0.2F)
                .withScale(LandfallParts.SHELLPICKER_SCALE));
        event.registerEntityRenderer(LandfallFauna.MUDBACK.get(), c -> new BossGeoRenderer<>(c, new Model<ScuttlerEntity>("tide_scuttler"), 0.7F)
                .withScale(LandfallParts.MUDBACK_SCALE));
        event.registerEntityRenderer(LandfallFauna.CINDERMOTH.get(), c -> new BossGeoRenderer<>(c, new Model<MothEntity>("ember_moth"), 0.15F)
                .withScale(LandfallParts.CINDERMOTH_SCALE));
        event.registerEntityRenderer(LandfallFauna.DUSKWING.get(), c -> new BossGeoRenderer<>(c, new Model<MothEntity>("ember_moth"), 0.35F));
        event.registerEntityRenderer(LandfallFauna.KNOCKER.get(), c -> new BossGeoRenderer<>(c, new Model<KnockerEntity>("knocker"), 0.3F));
        event.registerEntityRenderer(LandfallFauna.GLEANER.get(), c -> new BossGeoRenderer<>(c, new Model<GleanerEntity>("gleaner"), 0.2F));
        event.registerEntityRenderer(LandfallFauna.GLOAMHOUND.get(), c -> new BossGeoRenderer<>(c, new Model<GloamhoundEntity>("gloamhound"), 0.6F));
        // Wave 2 (RingFauna): the same models where a form is a Knocker or a Gleaner grown, and six of their own.
        ring(event, RingFauna.PITFILLER.get(), "knocker", 0.5F, RingParts.PITFILLER_SCALE);
        ring(event, RingFauna.GALLOWS_BIRD.get(), "gleaner", 0.3F, RingParts.GALLOWS_BIRD_SCALE);
        ring(event, RingFauna.STRIX.get(), "gleaner", 0.3F, RingParts.STRIX_SCALE);
        ring(event, RingFauna.TADSHOAL.get(), "mirejaw", 0.1F, RingParts.TADSHOAL_SCALE);
        ring(event, RingFauna.GULPJAW.get(), "mirejaw", 0.4F, 1.0F);
        ring(event, RingFauna.SUMP_MATRON.get(), "mirejaw", 0.9F, RingParts.SUMP_MATRON_SCALE);
        ring(event, RingFauna.REEDMARE.get(), "reedmare", 0.7F, 1.0F);
        ring(event, RingFauna.HOOKBURR.get(), "hookburr", 0.15F, 1.0F);
        ring(event, RingFauna.BARROW_THRALL.get(), "wight", 0.4F, 1.0F);
        ring(event, RingFauna.CAIRN_WARDEN.get(), "wight", 0.5F, RingParts.CAIRN_WARDEN_SCALE);
        ring(event, RingFauna.FLITTERFANG.get(), "flitterfang", 0.15F, 1.0F);
        ring(event, RingFauna.DRONEHORN.get(), "dronehorn", 0.6F, 1.0F);
    }

    private static <T extends RingBeast> void ring(EntityRenderersEvent.RegisterRenderers event,
            net.minecraft.world.entity.EntityType<T> type, String family, float shadow, float scale) {
        event.registerEntityRenderer(type, c -> new BossGeoRenderer<>(c, new Model<T>(family), shadow).withScale(scale));
    }

    /** A family's model and clips, the form's own skin. */
    private static final class Model<T extends WildBeast> extends DefaultedEntityGeoModel<T> {
        /** A wave 2 form's pose on the model: a fallen Thrall lies flat, a sleeping Warden sits low, a roosting Flitterfang hangs head down. */
        private void pose(RingBeast beast) {
            getBone("root").ifPresent(root -> {
                if (beast instanceof FlitterfangEntity) {
                    root.setRotZ((float) Math.PI);
                    root.setPosY(HANG);
                } else if (beast instanceof WightEntity wight) {
                    if (wight.warden()) root.setPosY(-SIT);
                    else root.setRotX((float) -Math.PI / 2.0F);
                }
            });
        }

        Model(String family) {
            super(ExileFrontier.id(family));
        }

        @Override
        public ResourceLocation getTextureResource(T beast) {
            ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(beast.getType());
            return type.withPath(p -> "textures/entity/" + p + ".png");
        }

        @Override
        public void setCustomAnimations(T beast, long instanceId, AnimationState<T> state) {
            super.setCustomAnimations(beast, instanceId, state);
            BossWear.apply(this, beast.parts());
            if (beast instanceof ScuttlerEntity scuttler && scuttler.buried()) {
                getBone("root").ifPresent(root -> root.setPosY(-SUNK));
            }
            if (beast instanceof RingBeast ring && ring.posed()) pose(ring);
        }
    }
}
