package com.cybersicilian.exile_core.remodel.client;

import java.util.HashMap;
import java.util.Map;

import com.cybersicilian.exile_core.remodel.ClipStates;
import com.cybersicilian.exile_core.remodel.Remodel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The GeckoLib side of one {@link Remodel}: a single controller that plays whichever clip the mob's state calls for
 * ({@link ClipStates}), looping it, playing it once or holding its last frame as the row says, and easing into it over
 * {@link #BLEND_TICKS}. GeckoLib keeps each mob's clip clock apart by its entity id.
 */
public final class RemodelAnimatable implements GeoReplacedEntity {
    private static final int BLEND_TICKS = 4;
    private final EntityType<?> type;
    private final Remodel remodel;
    private final Map<String, RawAnimation> loops = new HashMap<>();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private GeoModel<RemodelAnimatable> model;

    public RemodelAnimatable(EntityType<?> type, Remodel remodel) {
        this.type = type;
        this.remodel = remodel;
        for (String clip : remodel.clips()) {
            String name = name(clip);
            RawAnimation raw = RawAnimation.begin();
            loops.put(clip, remodel.once().contains(clip) ? raw.thenPlay(name)
                    : remodel.hold().contains(clip) ? raw.thenPlayAndHold(name) : raw.thenLoop(name));
        }
    }

    /** The model whose clips this plays, for their lengths. */
    void attach(GeoModel<RemodelAnimatable> model) {
        this.model = model;
    }

    /** A clip's length in ticks, 0 when the model lacks it. */
    double ticks(String clip) {
        Animation animation = model == null ? null : model.getAnimation(this, name(clip));
        return animation == null ? 0 : animation.length();
    }

    private String name(String clip) {
        return "animation." + remodel.model() + "." + clip;
    }

    public Remodel remodel() {
        return remodel;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return type;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", BLEND_TICKS, state -> {
            Entity entity = state.getData(DataTickets.ENTITY);
            if (entity == null) return PlayState.STOP;
            return state.setAndContinue(loops.get(ClipStates.pick(entity, remodel, this::ticks)));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
