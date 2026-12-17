package com.cybersicilian.exile.compat.mixin.goals;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Choosing what to do next (every goal's {@code canUse}) was 9% of the server thread, most of it for herds nobody was
 * near (17 Dec 2026). An animal more than {@link #NEAR} blocks from every player now chooses every eighth tick, not
 * every second; what it is already doing still ticks as vanilla's own off tick does. One that is hunting, hurt lately,
 * ridden or led chooses as before, and so do all of them in a level with no players (GameTests).
 */
@Mixin(Mob.class)
public abstract class FarAnimalBeatMixin extends LivingEntity {
    @Unique private static final double NEAR = 48;

    protected FarAnimalBeatMixin(EntityType<? extends LivingEntity> type, Level level) { super(type, level); }

    @WrapOperation(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
    private void exile_compat$farBeat(GoalSelector goals, Operation<Void> choose) {
        if (((tickCount + getId()) & 7) != 0 && tickCount > 20 && exile_compat$unwatched()) goals.tickRunningGoals(false);
        else choose.call(goals);
    }

    @Unique
    private boolean exile_compat$unwatched() {
        Mob self = (Mob) (Object) this;
        if (!(self instanceof Animal || self instanceof WaterAnimal || self instanceof AmbientCreature)) return false;
        if (self.getTarget() != null || getLastHurtByMob() != null || isVehicle() || self.isLeashed()) return false;
        return !level().players().isEmpty() && level().getNearestPlayer(this, NEAR) == null;
    }
}
