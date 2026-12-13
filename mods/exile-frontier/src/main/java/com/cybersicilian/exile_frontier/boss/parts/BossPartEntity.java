package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartHost;

/**
 * One hitbox of a parted mob ({@link PartedBoss}, {@link PartedMob}): Monster Expansion's part hitbox, following one
 * bone of its owner's model. Hits on it go to {@link BossParts#hurt}; nothing draws it and nothing saves it (the owner
 * makes its parts afresh on load).
 */
public class BossPartEntity<T extends Mob & MonsterPartHost> extends MonsterPartEntity<T> {
    /** The bone it follows; set on the server only (clients need nothing but the box). */
    private String bone = "";

    public BossPartEntity(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    private BossPartEntity(EntityType<? extends LivingEntity> type, T owner, String bone, float width, float height) {
        super(type, owner, width, height, true);
        this.bone = bone;
    }

    /** A new hitbox on {@code owner}'s {@code bone}, {@code width} by {@code height} blocks. */
    static <T extends Mob & MonsterPartHost> BossPartEntity<T> on(T owner, String bone, float width, float height) {
        return new BossPartEntity<>(FrontierRegistries.BOSS_PART.get(), owner, bone, width, height);
    }

    public String bone() {
        return bone;
    }

    /**
     * Solid underfoot while its owner's body can be stood on ({@link WalkableBody}: the Crucible Wyrm's back while it
     * is boardable or ridden, #3145), as a boat's hull is. Never otherwise: nothing else's hitboxes block the way.
     */
    @Override
    public boolean canBeCollidedWith() {
        return parent instanceof WalkableBody body && body.walkable();
    }

    /** Named as its owner, so whatever names what's under the crosshair names the mob. */
    @Override
    public Component getName() {
        return parent != null ? parent.getName() : super.getName();
    }
}
