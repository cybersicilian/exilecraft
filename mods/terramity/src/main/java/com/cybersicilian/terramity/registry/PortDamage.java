package com.cybersicilian.terramity.registry;

import com.cybersicilian.terramity.Terramity;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Terramity's damage types, data in {@code data/terramity/damage_type/}: the guardian's and the sniffers' beams, stygian blood, spikes. */
public final class PortDamage {
    public static final ResourceKey<DamageType> ENERGY = key("energy");
    public static final ResourceKey<DamageType> BLOOD_BOILING = key("blood_boiling");
    public static final ResourceKey<DamageType> ELECTRIC_SHOCK = key("electric_shock");

    private PortDamage() {}

    private static ResourceKey<DamageType> key(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Terramity.id(id));
    }

    public static DamageSource of(Level level, ResourceKey<DamageType> type, @Nullable Entity attacker) {
        return of(level, type, attacker, attacker);
    }

    /** A hit dealt by {@code direct} (a beam) on behalf of {@code causing} (the boss that fired it). */
    public static DamageSource of(Level level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity causing) {
        var holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type);
        return direct == null ? new DamageSource(holder) : new DamageSource(holder, direct, causing);
    }
}
