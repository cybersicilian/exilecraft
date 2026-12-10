package com.cybersicilian.exile_frontier.boss;

import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Quarry by height (docs/bosses/15-iron-harrier.md § Build plan, "Should become shared"): a boss that picks the highest
 * of what it hunts in a column, whoever or whatever put it up there. It never asks how the quarry got there: a player
 * who climbed, flew or glided, a player's servant or tamed flyer, or a firework rocket in flight (a bright moving lure).
 * The Iron Harrier climbs after it ({@code boss/harrier}); the Prism Choir's Solo wants the same read.
 */
public final class HeightQuarry {
    private HeightQuarry() {
    }

    /** What it picked: the entity, where it was, and whether it is a lure (a rocket) rather than a body. */
    public record Pick(Entity entity, Vec3 at, boolean lure) {}

    /** The default hunt: living players in the fight, a player's servants and tamed animals, rockets in flight. */
    public static final Predicate<Entity> HUNTS = HeightQuarry::hunted;

    public static boolean hunted(Entity e) {
        if (!e.isAlive()) return false;
        if (e instanceof Player p) return !p.isSpectator() && !p.isCreative();
        if (e instanceof FireworkRocketEntity) return true;
        return e instanceof LivingEntity && e instanceof OwnableEntity owned && owned.getOwnerUUID() != null;
    }

    /**
     * The highest of what {@code hunts} admits within {@code radius} blocks of {@code centre} across, from {@code below}
     * under it to {@code above} over it; null when there is nothing.
     */
    public static @Nullable Pick highest(ServerLevel level, Vec3 centre, double radius, double below, double above,
            Predicate<Entity> hunts) {
        AABB column = new AABB(centre.x - radius, centre.y - below, centre.z - radius,
                centre.x + radius, centre.y + above, centre.z + radius);
        Pick best = null;
        for (Entity e : level.getEntities((Entity) null, column, hunts)) {
            double dx = e.getX() - centre.x, dz = e.getZ() - centre.z;
            if (dx * dx + dz * dz > radius * radius) continue;
            if (best == null || e.getY() > best.at().y) best = new Pick(e, e.position(), e instanceof FireworkRocketEntity);
        }
        return best;
    }

    /** {@link #highest} with the default hunt. */
    public static @Nullable Pick highest(ServerLevel level, Vec3 centre, double radius, double below, double above) {
        return highest(level, centre, radius, below, above, HUNTS);
    }
}
