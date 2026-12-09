package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import com.jusipat.astikorcartsredux.entity.ai.goal.AvoidCartGoal;
import com.jusipat.astikorcartsredux.entity.ai.goal.PullCartGoal;
import com.jusipat.astikorcartsredux.util.NiftyWorld;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.Vec3;

/** {@link Vehicles} on AstikorCarts' drawn vehicles: its carts and our wheelbarrow. */
final class AstikorVehicles implements Vehicles.Backend {
    @Override
    public Optional<Entity> park(ServerLevelAccessor level, VehicleKind kind, WoodType wood, Vec3 pos, float yaw) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(kind.entity).orElse(null);
        Entity made = type == null ? null : type.create(level.getLevel());
        if (!(made instanceof AbstractDrawnEntity vehicle)) return Optional.empty();
        vehicle.setWoodType(wood);
        vehicle.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        if (!level.noCollision(vehicle, vehicle.getBoundingBox().inflate(0.1, -0.1, 0.1))) return Optional.empty();
        level.addFreshEntity(vehicle);
        return Optional.of(vehicle);
    }

    @Override
    public boolean hitch(Entity vehicle, Entity drawer) {
        if (!(vehicle instanceof AbstractDrawnEntity drawn) || drawn.level().isClientSide()) return false;
        if (drawn.getPulling() != null || NiftyWorld.get(drawn.level()).isPulling(drawer)) return false;
        drawn.setPulling(drawer);
        return drawn.getPulling() == drawer;
    }

    @Override
    public Optional<Entity> drawing(Entity drawer) {
        return NiftyWorld.get(drawer.level()).getDrawn(drawer).filter(Entity::isAlive).map(Entity.class::cast);
    }

    @Override
    public void unhitch(Entity drawer) {
        drawing(drawer).ifPresent(v -> ((AbstractDrawnEntity) v).setPulling(null));
    }

    @Override
    public boolean parked(Entity vehicle) {
        return vehicle instanceof AbstractDrawnEntity drawn && drawn.isAlive() && drawn.getPulling() == null;
    }

    /** Astikor gives every mob a goal that holds it still while it pulls (for a ridden horse) and one that shies from carts. */
    @Override
    public void accustom(Mob mob) {
        mob.goalSelector.removeAllGoals(g -> g instanceof PullCartGoal || g instanceof AvoidCartGoal<?>);
    }
}
