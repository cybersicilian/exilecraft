package net.saksolm.monsterexpansion.entity.custom;

import net.minecraft.world.damagesource.DamageSource;

/**
 * A mob whose body is split into {@link MonsterPartEntity} hitboxes: a hit on one of its parts comes here. Added for
 * the pack so mobs outside this mod (Exile Frontier's bosses) can own part hitboxes too; {@link AbstractLargeMonster}
 * answers with its hitzones and part breaks ({@code FORK.md}, "Added for the pack: part hitboxes for any mob").
 */
public interface MonsterPartHost {
   /** A hit landed on {@code part}, one of this mob's own. True when it did damage. */
   boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount);
}
