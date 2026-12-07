package com.cybersicilian.exile_core.vehicle;

import java.util.Optional;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.phys.Vec3;

/**
 * Drawn vehicles (wheelbarrows and carts, {@link VehicleKind}) for any caller, with no dependency on the mod that draws
 * them: towns park them in their yards and townsfolk wheel them to work (Exile Commons), and other mods can do the
 * same. A backend does the work; AstikorCarts' drawn-vehicle physics is the one we have (compat/astikor), registered
 * when that mod loads. Without one every call is a no-op that answers empty or false.
 *
 * <p>Server side only. "Hitched" means drawn: pulled behind for a cart, pushed ahead for a wheelbarrow.
 */
public final class Vehicles {
    /** What a vehicle mod provides. */
    public interface Backend {
        /**
         * Spawns a parked vehicle of this kind and wood at {@code pos}, facing {@code yaw}; empty when it can't stand
         * there. {@code level} is a live level or a world-generation region (wayside carts, {@link WaysideVehicleFeature}).
         */
        Optional<Entity> park(ServerLevelAccessor level, VehicleKind kind, WoodType wood, Vec3 pos, float yaw);

        /** Hitches {@code vehicle} to {@code drawer}; false when this drawer may not draw it or it is already drawn. */
        boolean hitch(Entity vehicle, Entity drawer);

        /** The vehicle {@code drawer} is drawing. */
        Optional<Entity> drawing(Entity drawer);

        /** Lets go of whatever {@code drawer} is drawing, where it stands. */
        void unhitch(Entity drawer);

        /** Whether {@code vehicle} stands parked, drawn by nobody. */
        boolean parked(Entity vehicle);

        /**
         * Makes {@code mob} at home among vehicles: it keeps walking while it draws one (rather than standing for a
         * rider to steer) and does not shy from parked carts. For townsfolk, who live beside their town's yard.
         */
        void accustom(Mob mob);
    }

    private static volatile Backend backend;

    private Vehicles() {}

    /** Called once by the vehicle mod's compat module, at mod construction. */
    public static void setBackend(Backend b) {
        backend = b;
    }

    /** Whether any vehicle mod is loaded. */
    public static boolean available() {
        return backend != null;
    }

    public static Optional<Entity> park(ServerLevelAccessor level, VehicleKind kind, WoodType wood, Vec3 pos, float yaw) {
        Backend b = backend;
        return b == null ? Optional.empty() : b.park(level, kind, wood, pos, yaw);
    }

    public static boolean hitch(Entity vehicle, Entity drawer) {
        Backend b = backend;
        return b != null && b.hitch(vehicle, drawer);
    }

    public static Optional<Entity> drawing(Entity drawer) {
        Backend b = backend;
        return b == null ? Optional.empty() : b.drawing(drawer);
    }

    public static void unhitch(Entity drawer) {
        Backend b = backend;
        if (b != null) b.unhitch(drawer);
    }

    public static boolean parked(Entity vehicle) {
        Backend b = backend;
        return b != null && b.parked(vehicle);
    }

    public static void accustom(Mob mob) {
        Backend b = backend;
        if (b != null) b.accustom(mob);
    }
}
