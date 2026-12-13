package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.archon.SpentIterationEntity;
import net.minecraft.client.model.AbstractZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * A Spent Iteration's stand-in look (docs/bosses/22-archon.md § Adds; #3112): a stray's frost-bitten frame with its
 * arms held out, lifted high while they rise for the hug. Its own model (hunched, 2.1 blocks, a pod collar, the left
 * arm frozen to its side, the legs fused at the knee by an ice cuff) and its 64×64 skin are art to come.
 */
public class SpentIterationRenderer extends HumanoidMobRenderer<SpentIterationEntity, SpentIterationRenderer.Model> {
    private static final ResourceLocation SKIN = ResourceLocation.withDefaultNamespace("textures/entity/skeleton/stray.png");

    public SpentIterationRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.STRAY)), 0.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(SpentIterationEntity spent) {
        return SKIN;
    }

    /** A zombie's reach on a stray's bones: the arms go up while it is about to close them. */
    public static final class Model extends AbstractZombieModel<SpentIterationEntity> {
        Model(ModelPart root) {
            super(root);
        }

        @Override
        public boolean isAggressive(SpentIterationEntity spent) {
            return spent.raising();
        }
    }
}
