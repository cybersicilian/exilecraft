package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import net.neoforged.bus.api.IEventBus;

/**
 * Exile Core as a Dynamic Trees addon (#812): every wood in the pack that Dynamic Trees and its addons don't grow gets a
 * species here, so no tree in any world is static (README rule 1, Dynamic Trees owns trees).
 *
 * <p>Dynamic Trees builds families, species, leaves properties and their branch, leaves, sapling and seed blocks from
 * the {@code trees/exile_core/} pack in this jar, but only registers those blocks for a namespace that has a registry
 * handler. This makes the handler for {@code exile_core}. Everything else is data written by
 * {@code tools/progression/generators/nature/dt_species.py} from {@code dt_woods.json}; each family names the mod it
 * needs with {@code only_if_loaded}, so a missing wood mod drops its species and nothing else.
 *
 * <p>Reached by name like the rest of Core's Dynamic Trees compat, so Core still builds and runs without it.
 */
final class DynamicTreesAddon {
    private DynamicTreesAddon() {}

    /** Called from Core's mod constructor, before the registries fire. */
    static void setup(IEventBus modBus) {
        try {
            Class.forName("com.dtteam.dynamictrees.registry.NeoForgeRegistryHandler")
                    .getMethod("setup", String.class, IEventBus.class)
                    .invoke(null, ExileCore.MODID, modBus);
            Class.forName("com.cybersicilian.exile_core.compat.WindFlaggedLogic")
                    .getMethod("setup", IEventBus.class).invoke(null, modBus);
        } catch (ReflectiveOperationException | LinkageError e) {
            ExileCore.LOGGER.error("Dynamic Trees is loaded but its registry handler is not where 1.7.2 keeps it; "
                    + "Exile Core's tree species will not register", e);
        }
    }
}
