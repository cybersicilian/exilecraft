package com.cybersicilian.exile_scp;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

/** Exile: SCP's tags. */
public final class ScpTags {
    private ScpTags() {}

    /** Every specimen (Exile: SCP's own creatures). */
    public static final TagKey<EntityType<?>> SPECIMENS = entity("specimens");
    /** What a carbuncle's tentacle passes over: rats, and the other specimens too big or too strange to eat. */
    public static final TagKey<EntityType<?>> CARBUNCLE_IGNORES = entity("carbuncle_ignores");

    private static TagKey<EntityType<?>> entity(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, path));
    }
}
