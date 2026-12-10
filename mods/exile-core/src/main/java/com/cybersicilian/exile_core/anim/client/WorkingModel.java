package com.cybersicilian.exile_core.anim.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/**
 * The player-shaped body townsfolk are drawn with ({@code FolkRenderer}'s default). It plays its work beats
 * ({@link WorkPose}) as every {@link PlayerModel} does, through {@code mixin/anim/WorkPoseMixin}, so folk and players
 * work alike; the class stays as the folk renderers' named model.
 */
public class WorkingModel<T extends LivingEntity> extends PlayerModel<T> {
    public WorkingModel(ModelPart root, boolean slim) {
        super(root, slim);
    }
}
