package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_commons.world.TownVehicles;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/**
 * Command's view of Commons' town yards and inter-town road links for cart work goals (#1859). Loaded only when
 * {@code exile_commons} is present.
 */
public final class CommonsVehicles {
    private CommonsVehicles() {}

    public static Optional<Entity> findYardVehicle(ServerLevel level, Entity near, VehicleKind kind, double range) {
        return TownVehicles.findYardVehicle(level, near, kind, range);
    }

    public static Optional<BlockPos> yardOf(Entity vehicle) {
        return TownVehicles.yardOf(vehicle);
    }

    public static Optional<AbstractHorse> findDraftAnimal(ServerLevel level, Entity near, double range) {
        return TownVehicles.findDraftAnimal(level, near, range);
    }

    public static Optional<BlockPos> linkedTownCenter(ServerLevel level, BlockPos from) {
        return TownVehicles.linkedTownCenter(level, from);
    }
}
