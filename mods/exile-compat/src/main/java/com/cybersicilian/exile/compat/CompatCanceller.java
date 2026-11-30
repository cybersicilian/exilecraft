package com.cybersicilian.exile.compat;

import com.bawnorton.mixinsquared.api.MixinCanceller;
import java.util.Arrays;
import java.util.List;

/**
 * Cancels each third-party mixin that a {@link CompatPatch} replaces, while that patch is active. The cases so far:
 *
 * <ul>
 *   <li>Immersive Portals {@code @Overwrite}s {@code ChunkMap.TrackedEntity.updatePlayer} with an empty body and tracks
 *       entities in its own {@code ip_updateEntityTrackingStatus}, so Sable's {@code TrackedEntityMixin} (a redirect
 *       inside {@code updatePlayer}) cannot apply and the server crashes the first time an entity is tracked.
 *   <li>Immersive Portals {@code @Overwrite}s {@code Player.canPlayerFitWithinBlocksAndEntitiesWhen} at priority 1000,
 *       and Mixin refuses Sable's same-priority {@code player_standup.PlayerMixin} wrap inside it, so the client
 *       crashes at start-up.
 *   <li>Gears n' Kinetics' remapping mixins, a callback on every {@code getBlock} and {@code getItem} for a swap the
 *       pack's cuts make moot ({@link CompatPatch#GNKINETICS_REMAPPING}, #1047).
 *   <li>Iris's resource-path injects, a callback per character of every path; ours does the same job without one
 *       ({@link CompatPatch#IRIS_RESOURCE_PATHS}, #1047).
 * </ul>
 *
 * In the portal cases our replacement mixin does the same job at a priority above Immersive Portals'; for Iris, ours
 * does its job without allocating.
 */
public final class CompatCanceller implements MixinCanceller {
    @Override
    public boolean shouldCancel(List<String> targetClassNames, String mixinClassName) {
        String name = mixinClassName.replace('/', '.');
        return Arrays.stream(CompatPatch.values())
                .anyMatch(p -> p.replaces().contains(name) && p.active());
    }
}
