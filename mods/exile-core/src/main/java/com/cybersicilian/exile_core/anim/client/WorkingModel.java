package com.cybersicilian.exile_core.anim.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/**
 * The player-shaped body townsfolk are drawn with, playing its work beats ({@link WorkPose}). A renderer that draws
 * people on {@link PlayerModel} uses this instead ({@code FolkRenderer}'s default), and they work as players do.
 */
public class WorkingModel<T extends LivingEntity> extends PlayerModel<T> {
    public WorkingModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        WorkPose.apply(this, entity, ageInTicks);
    }
}
