package com.cybersicilian.exile_core.world;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Runs a structure built in code on a live level without littering it with drops. Even with
 * {@code Block.UPDATE_CLIENTS}, {@code Level.setBlock} still updates its neighbours' shapes and strips the
 * suppress-drops flag before doing so, so every plant, flower or snow layer that loses its footing as a builder
 * carves pops off as an item. While {@link #run} is on the stack no fresh item entity joins that level; items
 * loaded from disk still join, and other levels are untouched. Main (server) thread only.
 */
public final class DropFreeBuild {
    private static final Set<ServerLevel> BUILDING = Collections.newSetFromMap(new IdentityHashMap<>());

    private DropFreeBuild() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(DropFreeBuild::onJoin);
    }

    /** Runs {@code build} with item drops into {@code level} refused, and returns what it returns. */
    public static <T> T run(ServerLevel level, Supplier<T> build) {
        boolean outer = BUILDING.add(level);
        try {
            return build.get();
        } finally {
            if (outer) BUILDING.remove(level);
        }
    }

    /** Runs {@code build} with item drops into {@code level} refused. */
    public static void run(ServerLevel level, Runnable build) {
        run(level, () -> {
            build.run();
            return null;
        });
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity && !e.loadedFromDisk() && e.getLevel() instanceof ServerLevel level
                && BUILDING.contains(level)) {
            e.setCanceled(true);
        }
    }
}
