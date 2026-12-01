package com.cybersicilian.exile_wilderness.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * A cave glowworm (Arachnocampa): a larva in a silk hammock on a cave ceiling, lowering beaded, glowing threads to
 * catch what flies. It never moves; if its ceiling goes it drops to the floor. Killed, it gives a glowworm (bait and
 * an Alchemy road); caught alive in a Supplementaries jar it is a terrarium critter that glows (collecting-and-critters).
 * Spawns only under a solid ceiling below sea level, in the Foxfire Hollows.
 */
public class Glowworm extends AmbientCreature {
    public Glowworm(EntityType<? extends Glowworm> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0);
    }

    /** Under a ceiling that can hold its hammock, in open air, below sea level. */
    public static boolean checkSpawnRules(EntityType<Glowworm> type, ServerLevelAccessor level, MobSpawnType reason,
                                          BlockPos pos, RandomSource random) {
        return pos.getY() < level.getSeaLevel() && hangsFrom(level, pos) && level.getBlockState(pos).isAir();
    }

    static boolean hangsFrom(LevelAccessor level, BlockPos pos) {
        BlockPos up = pos.above();
        return level.getBlockState(up).isFaceSturdy(level, up, Direction.DOWN);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 20 == 0) {
            setNoGravity(hangsFrom(level(), blockPosition()));
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }
}
