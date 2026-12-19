package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.moon.SurveyorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** The survey craft's mast and signal lamp mirror its server-synchronised state. */
public class SurveyorRenderer extends BossGeoRenderer<SurveyorEntity> {
    public SurveyorRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(), 0.6F);
    }

    private static final class Model extends DefaultedEntityGeoModel<SurveyorEntity> implements GlowStrength {
        private boolean sending;

        Model() {
            super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "surveyor"), false);
        }

        @Override
        public void setCustomAnimations(SurveyorEntity craft, long id, AnimationState<SurveyorEntity> state) {
            super.setCustomAnimations(craft, id, state);
            getBone("mast").ifPresent(bone -> bone.setHidden(!craft.mastUp()));
            getBone("mast_broken").ifPresent(bone -> bone.setHidden(craft.mastUp()));
            sending = craft.sending();
        }

        @Override
        public float glow(GeoBone bone) {
            return bone.getName().equals("lamp") ? (sending ? 1.0F : 0.0F) : -1.0F;
        }
    }
}
