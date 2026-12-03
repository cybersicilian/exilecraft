package com.cybersicilian.exile_frontier.boss.parts;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * One hitbox of a {@link PartedBoss}: Monster Expansion's part hitbox, following one bone of the boss's model. Hits on
 * it go to {@link BossParts#hurt}; nothing draws it and nothing saves it (the boss makes its parts afresh on load).
 */
public class BossPartEntity extends MonsterPartEntity<PartedBoss> {
    /** The bone it follows; set on the server only (clients need nothing but the box). */
    private String bone = "";

    public BossPartEntity(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    BossPartEntity(EntityType<? extends LivingEntity> type, PartedBoss boss, String bone, float width, float height) {
        super(type, boss, width, height, true);
        this.bone = bone;
    }

    public String bone() {
        return bone;
    }

    /** Named as its boss, so whatever names what's under the crosshair names the boss. */
    @Override
    public Component getName() {
        return parent != null ? parent.getName() : super.getName();
    }
}
