package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_commons.client.FolkRenderer;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.cannon.VigilDead;
import com.cybersicilian.exile_frontier.boss.cannon.VigilDeadEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The Vigil's dead (#1961) are drawn by the shared look kit, as the people they were: an acolyte in a cleric's
 * clothes, a revenant in a guard's, with the skin and eyes of the dead, and on their knees at dusk. No art of their
 * own yet.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VigilClient {
    private VigilClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VigilDead.ACOLYTE.get(), DeadRenderer::new);
        event.registerEntityRenderer(VigilDead.REVENANT.get(), DeadRenderer::new);
    }

    /** The folk renderer with the dead's skin and the kneeling body. */
    private static final class DeadRenderer<T extends VigilDeadEntity> extends FolkRenderer<T> {
        /** The dead's skin and eyes, from the look kit (the zombie townsfolk's). */
        private static final String TONE = "moss", EYES = "amber";

        DeadRenderer(EntityRendererProvider.Context context) {
            super(context, e -> e, Kneeling::new);
        }

        @Override
        protected Looks.Look look(Looks.Look cast) {
            return new Looks.Look(cast.body().withTone(TONE).withEyes(EYES), cast.wears());
        }
    }

    /** A person's body that goes down on its knees: shins along the ground behind, head bowed, hands together. */
    private static final class Kneeling<T extends VigilDeadEntity> extends PlayerModel<T> {
        /** How far the body comes down, in model pixels: the shin's length less the thigh's thickness. */
        private static final float DROP = 10.0F;

        Kneeling(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(T e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            if (!e.kneeling()) {
                return;
            }
            head.y += DROP;
            body.y += DROP;
            rightArm.y += DROP;
            leftArm.y += DROP;
            rightLeg.y += DROP;
            leftLeg.y += DROP;
            rightLeg.xRot = Mth.HALF_PI;
            leftLeg.xRot = Mth.HALF_PI;
            rightLeg.yRot = 0.0F;
            leftLeg.yRot = 0.0F;
            head.xRot = 0.45F;
            head.yRot = 0.0F;
            rightArm.xRot = -0.9F;
            leftArm.xRot = -0.9F;
            rightArm.yRot = -0.35F;
            leftArm.yRot = 0.35F;
            rightArm.zRot = 0.0F;
            leftArm.zRot = 0.0F;
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }
    }
}
