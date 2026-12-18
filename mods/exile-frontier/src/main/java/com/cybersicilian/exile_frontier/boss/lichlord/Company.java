package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;

/**
 * Who keeps a player company (docs/bosses/33-lich-lord.md § Lever): a condition, never a key. A player is <b>Kept</b>
 * while a living creature on their side stands within reach of them: another player, anything that has an owner (a
 * tamed beast, a summoned servant), a townsperson, a creature on their team, one of the Pale Court's freed prisoners,
 * or a creature of a type in {@code #exile_frontier:company} (how a mod's squad members and soldiers are named in data).
 * A player with none of these is <b>Alone</b>. A shared primitive: any fight may ask it.
 */
public final class Company {
    /** Creature types that keep a player company whatever else is true of them. */
    public static final TagKey<EntityType<?>> COMPANY = TagKey.create(Registries.ENTITY_TYPE, ExileFrontier.id("company"));
    /** How near company must stand. */
    public static final double REACH = 5.0;

    private Company() {
    }

    public static boolean kept(Player player) {
        return kept(player, REACH, false);
    }

    /** {@code peopleOnly}: only players and freed prisoners count (the Lich Lord's No Company But Mine). */
    public static boolean kept(Player player, double reach, boolean peopleOnly) {
        return !player.level().getEntities(player, player.getBoundingBox().inflate(reach),
                e -> e.distanceToSqr(player) <= reach * reach && keeps(e, player, peopleOnly)).isEmpty();
    }

    /** Whether {@code other} is company for {@code player}. */
    public static boolean keeps(Entity other, Player player, boolean peopleOnly) {
        if (other == player || !(other instanceof LivingEntity living) || !living.isAlive()) return false;
        if (other instanceof Player p) return !p.isSpectator();
        if (other instanceof CourtPrisoner) return true;
        if (peopleOnly) return false;
        if (other instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return true;
        return other instanceof AbstractVillager || other.getType().is(COMPANY) || other.isAlliedTo(player);
    }
}
