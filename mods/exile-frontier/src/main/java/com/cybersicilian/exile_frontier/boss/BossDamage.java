package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A boss's named blows (#1483): every signature attack deals its own damage type,
 * {@code data/exile_frontier/damage_type/<name>.json}, with its death line
 * {@code death.attack.exile_frontier.<name>} in the lang, so the death screen, the fight log and FirstAid all say what
 * hit. Types that stand in for a vanilla mob attack or throw keep its scaling ({@code when_caused_by_living_non_player}),
 * so a fight's balance does not move; tags give them their kind ({@code minecraft:is_projectile},
 * {@code exile_core:resists/fire} and so on).
 */
public final class BossDamage {
    private BossDamage() {
    }

    /** The key of the frontier damage type {@code name}. */
    public static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id(name));
    }

    /** A blow of {@code name} dealt by {@code by} itself (a mob attack's shape: direct and credited are the same). */
    public static DamageSource blow(Entity by, String name) {
        return new DamageSource(type(by.level(), name), by);
    }

    /** A shot of {@code name}: {@code shot} hits, {@code owner} (its boss, if any) is credited (a throw's shape). */
    public static DamageSource shot(Entity shot, @Nullable Entity owner, String name) {
        return new DamageSource(type(shot.level(), name), shot, owner);
    }

    private static Holder<DamageType> type(Level level, String name) {
        return level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key(name));
    }
}
