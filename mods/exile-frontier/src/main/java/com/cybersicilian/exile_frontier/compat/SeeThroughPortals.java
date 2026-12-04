package com.cybersicilian.exile_frontier.compat;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * See-through portals, when a portal mod is installed (today Immersive Portals). Callers ask {@link #get()} and fall
 * back to a plain teleport when it is empty, so no portal mod is ever required. Only the implementation class
 * touches the portal mod's types, and it is loaded only when that mod is.
 */
public interface SeeThroughPortals {
    /** Immersive Portals' core mod id (its jar also declares {@code imm_ptl} and {@code q_misc_util}). */
    String IMMERSIVE_PORTALS = "immersive_portals_core";

    /**
     * A one-way rectangular portal. Its front faces {@code axisW x axisH}; whatever crosses the front lands at the
     * same offset from {@code destination} in {@code to}, unrotated, keeping its velocity. Looking into it shows
     * what lies behind the destination, as if the two places were one.
     *
     * @param interactable whether blocks on the far side can be used or broken through the portal
     */
    record Spec(ServerLevel from, Vec3 center, Vec3 axisW, Vec3 axisH, double width, double height,
                ResourceKey<Level> to, Vec3 destination, boolean interactable) {
        /** A hole in the floor: cross it going down and come out going down at {@code destination}. */
        public static Spec floor(ServerLevel from, Vec3 center, double width, double depth, ResourceKey<Level> to,
                                 Vec3 destination) {
            // W x H = (1,0,0) x (0,0,-1) = (0,1,0): the front faces up, so you enter it from above.
            return new Spec(from, center, new Vec3(1, 0, 0), new Vec3(0, 0, -1), width, depth, to, destination, false);
        }
    }

    /** Opens the portal and returns its id. */
    UUID open(Spec spec);

    /** The installed portal mod's bridge, or empty when none is installed. */
    static Optional<SeeThroughPortals> get() {
        return Optional.ofNullable(Holder.INSTANCE);
    }

    /** Lazy holder, so the implementation class (and the portal mod's classes) load only when the mod is present. */
    final class Holder {
        private static final SeeThroughPortals INSTANCE = ModList.get().isLoaded(IMMERSIVE_PORTALS)
                ? new ImmersivePortalsBridge() : null;

        private Holder() {
        }
    }
}
