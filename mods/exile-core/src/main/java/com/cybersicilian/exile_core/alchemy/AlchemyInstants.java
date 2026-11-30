package com.cybersicilian.exile_core.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;

/**
 * The second wave's instant draughts that need no other system (alchemy_more.py). Each acts around the drinker, so a
 * splash that lands on a player works too. Instants that belong to another system (turnabout, ruddle, molt, coral
 * bloom, mirage and the rest) are left to that system and still cue a refusal from {@link AlchemyEffects#instant}.
 */
final class AlchemyInstants {
    private static final int RAINMAKER_TICKS = 20 * 180;

    private AlchemyInstants() {}

    /** Runs {@code action}; false when this build doesn't know it. */
    static boolean run(ServerPlayer player, String action, int grade) {
        ServerLevel level = player.serverLevel();
        double r = 4 + 2 * grade;
        switch (action) {
            case "purge" -> {
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.WITHER);
            }
            case "quench" -> {
                player.clearFire();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r))) e.clearFire();
                int n = (int) Math.ceil(r);
                BlockPos at = player.blockPosition();
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-n, -n, -n), at.offset(n, n, n))) {
                    if (level.getBlockState(p).getBlock() instanceof BaseFireBlock) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                }
            }
            case "rainmaker" -> level.setWeatherParameters(0, RAINMAKER_TICKS, true, false);
            case "grow_up" -> {
                for (Animal a : level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(r))) if (a.isBaby()) a.setAge(0);
            }
            case "placid" -> {
                for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(r))) {
                    if (!(m instanceof Animal) && !(m instanceof NeutralMob)) continue;
                    if (m instanceof NeutralMob n) n.stopBeingAngry();
                    if (m.getTarget() == player) m.setTarget(null);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }
}
