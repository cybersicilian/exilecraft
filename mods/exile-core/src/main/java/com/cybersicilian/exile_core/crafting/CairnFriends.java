package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.skills.Servants;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Cairn is communal. Recognize command units even when their commander is away. */
final class CairnFriends {
    // Exile Command's Roles.unit contract, without requiring the optional module.
    private static final TagKey<EntityType<?>> UNITS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.parse("exile_command:commandable"));

    private CairnFriends() {}

    static boolean allied(Mob mob) {
        if (Servants.isServant(mob) || mob instanceof TamableAnimal pet && pet.isTame()
                || mob instanceof IronGolem golem && golem.isPlayerCreated()
                || mob.getPersistentData().getBoolean("exile_command.enlisted") || mob.getType().is(UNITS)) return true;
        return mob.getTeam()!=null && mob.level().players().stream().anyMatch(mob::isAlliedTo);
    }

    static List<LivingEntity> targets(ServerLevel level, Vec3 center, int radius) {
        return level.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(radius),
                e -> e.isAlive() && !e.isSpectator() && e.distanceToSqr(center)<=radius*radius
                        && (e instanceof ServerPlayer || e instanceof Mob mob
                        && !(mob.getTarget() instanceof Player) && allied(mob)));
    }
}
