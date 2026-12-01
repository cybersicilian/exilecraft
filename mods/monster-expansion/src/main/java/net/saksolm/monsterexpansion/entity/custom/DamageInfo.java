package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.damagesource.DamageSource;

public record DamageInfo(DamageSource source, float amount) {
}
