package com.cybersicilian.exile_core.pottery;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A stationary raid target. It shatters on impact without any creature drops. */
public final class TerracottaGuard extends Mob {
    public TerracottaGuard(EntityType<? extends TerracottaGuard> type, Level level) {
        super(type,level);
        setNoAi(true);
        setPersistenceRequired();
        setSilent(true);
    }

    @Override public boolean isPushable() { return false; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || tickCount % 10 != 1 || !level.isRaided(blockPosition())) return;
        for (var raider : level.getEntitiesOfClass(Raider.class,getBoundingBox().inflate(16),
                r -> r.isAlive() && r.hasActiveRaid() && !(r.getTarget() instanceof TerracottaGuard))) {
            if (raider.hasLineOfSight(this)) raider.setTarget(this);
        }
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        if (amount <= 0 || isInvulnerableTo(source) || !(level() instanceof ServerLevel level)) return false;
        level.levelEvent(2001,blockPosition(),Block.getId(Blocks.TERRACOTTA.defaultBlockState()));
        discard();
        return true;
    }
}
