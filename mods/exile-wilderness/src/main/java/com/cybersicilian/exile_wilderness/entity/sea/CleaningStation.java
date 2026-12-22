package com.cybersicilian.exile_wilderness.entity.sea;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** A small, transient queue of injured native swimmers at a shrimp's home station. */
final class CleaningStation {
    private static final double REACH = 16;
    private CleaningStation() {}

    private static boolean customer(SeaCreature fish) {
        return fish.isAlive() && fish.isInWater() && fish.kind.move == SeaCreature.Move.SWIM
                && fish.getBbWidth() >= 0.9F && fish.getHealth() < fish.getMaxHealth();
    }

    private static List<SeaCreature> queue(SeaCreature shrimp, ServerLevel level) {
        return level.getEntitiesOfClass(SeaCreature.class, shrimp.getBoundingBox().inflate(REACH),
                fish -> customer(fish) && nearestStation(fish, level) == shrimp).stream()
                .sorted(Comparator.comparingInt(SeaCreature::getId)).toList();
    }

    @Nullable
    private static SeaCreature nearestStation(SeaCreature fish, ServerLevel level) {
        return level.getEntitiesOfClass(SeaCreature.class, fish.getBoundingBox().inflate(REACH),
                shrimp -> shrimp.kind == SeaCreature.Kind.CLEANER_SHRIMP && shrimp.isAlive() && shrimp.isInWater())
                .stream().min(Comparator.comparingDouble(fish::distanceToSqr)).orElse(null);
    }

    /** Customers hold at the station or nearby; their own steering gives this precedence over wandering. */
    @Nullable
    static BlockPos destination(SeaCreature fish, ServerLevel level) {
        if (!customer(fish)) return null;
        SeaCreature shrimp = nearestStation(fish, level);
        if (shrimp == null) return null;
        int place = queue(shrimp, level).indexOf(fish);
        if (place < 0) return null;
        BlockPos station = shrimp.home == null ? shrimp.blockPosition() : shrimp.home;
        if (place == 0) return station.above();
        // One place per customer, spreading outwards instead of piling onto the shrimp.
        int ring = 3 + (place - 1) / 4 * 2;
        return switch ((place - 1) % 4) {
            case 0 -> station.offset(ring, 1, 0);
            case 1 -> station.offset(0, 1, ring);
            case 2 -> station.offset(-ring, 1, 0);
            default -> station.offset(0, 1, -ring);
        };
    }

    static void tick(SeaCreature shrimp, ServerLevel level) {
        if (!shrimp.isInWater() || (shrimp.tickCount + shrimp.getId()) % 100 != 0) return;
        List<SeaCreature> customers = queue(shrimp, level);
        if (customers.isEmpty()) return;
        SeaCreature first = customers.get(0);
        if (first.distanceToSqr(shrimp) >= 9) return;
        first.heal(2);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, first.getX(), first.getY() + 0.5, first.getZ(), 4, 0.4, 0.3, 0.4, 0);
    }
}
