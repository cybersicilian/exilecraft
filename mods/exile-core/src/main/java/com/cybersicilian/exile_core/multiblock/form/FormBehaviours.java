package com.cybersicilian.exile_core.multiblock.form;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** Behaviours by multiblock definition id; any mod registers its own during setup. */
public final class FormBehaviours {
    private static final Map<ResourceLocation, FormedBehaviour> BY_DEFINITION = new ConcurrentHashMap<>();

    private FormBehaviours() {}

    public static void register(ResourceLocation definition, FormedBehaviour behaviour) {
        BY_DEFINITION.put(definition, behaviour);
    }

    public static Optional<FormedBehaviour> of(ResourceLocation definition) {
        FormedBehaviour registered = BY_DEFINITION.get(definition);
        return registered != null ? Optional.of(registered) : FormTable.INSTANCE.process(definition);
    }
}
