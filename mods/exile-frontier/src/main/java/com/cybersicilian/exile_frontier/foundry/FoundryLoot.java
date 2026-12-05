package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Theme;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Foundry's loot tables, one per kind of place, written by {@code tools/progression/site_loot.py} from
 * {@code tools/progression/site_loot/foundry.json}: the whole pack up to each place's act, as the progression ledger
 * keeps it. The Archive is reached before the Keeper (Act 1); the labyrinth is behind it (Act 4, and 5 in the deep and
 * the vaults).
 */
final class FoundryLoot {
    /** The archive stacks' chest: the order's books, scrolls and instruments. */
    static final ResourceKey<LootTable> STACKS = key("foundry_stacks");
    /** What the crew were buried with. */
    static final ResourceKey<LootTable> GRAVE = key("foundry_grave");
    /** A pot or urn: something small. */
    static final ResourceKey<LootTable> POT = key("foundry_pot");
    /** Barrels and cupboards in the Archive and on its stair. */
    static final ResourceKey<LootTable> ARCHIVE_STORE = key("foundry_store_archive");

    private FoundryLoot() {
    }

    private static ResourceKey<LootTable> key(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("chests/" + name));
    }

    /** A layer's treasure chests. */
    static ResourceKey<LootTable> chest(Theme theme) {
        return switch (theme) {
            case PRISON -> PRISON;
            case FORGE -> FoundryBuilder.LOWER_LOOT;
            case DEEP -> DEEP;
        };
    }

    /** A layer's barrels, crates and cupboards. */
    static ResourceKey<LootTable> store(Theme theme) {
        return switch (theme) {
            case PRISON -> PRISON_STORE;
            case FORGE -> FORGE_STORE;
            case DEEP -> DEEP_STORE;
        };
    }

    private static final ResourceKey<LootTable> PRISON = key("foundry_prison");
    private static final ResourceKey<LootTable> DEEP = key("foundry_deep");
    private static final ResourceKey<LootTable> PRISON_STORE = key("foundry_store_prison");
    private static final ResourceKey<LootTable> FORGE_STORE = key("foundry_store_forge");
    private static final ResourceKey<LootTable> DEEP_STORE = key("foundry_store_deep");
}
