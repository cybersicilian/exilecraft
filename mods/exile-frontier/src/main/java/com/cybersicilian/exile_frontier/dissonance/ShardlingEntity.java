package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.boss.matriarch.SplinterlingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * A shardling (#2182, {@code Vitraranea dissona}): the Dissonance's one native mob, a crystal climber the size of a
 * cat that goes over any face after you. It is the splinterling's kind grown wild, away from the Matriarch, and keeps
 * its body: the glowing crystal on its back pops it at once, and each blow on a flank takes a leg
 * ({@code SplinterlingParts}). A Dissonant splitter dies into two of them ({@code exile_core:mob_variants}).
 * Stand-in: drawn on the splinterling's model and skin, at its size, until it has its own.
 */
public class ShardlingEntity extends SplinterlingEntity {
    public ShardlingEntity(EntityType<? extends ShardlingEntity> type, Level level) {
        super(type, level);
    }

    /** Act 2: about 7% of an on-band player's health a bite; a few blows. */
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 2.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }
}
