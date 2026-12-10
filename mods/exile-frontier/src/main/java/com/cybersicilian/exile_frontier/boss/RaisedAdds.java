package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Adds a boss raises (the Lich's Raise the Shallow, the Dread Queen's Command, Anu's Call
 * the Embalmed): ordinary mobs, marked as their boss's by a persistent-data {@link #tag}, capped at {@link #cap} standing,
 * dropping nothing, and sent back all at once. Their blows on their boss count for nothing ({@link #ours}). The mark lives
 * on the mob, so a reload finds them again by a look round the boss rather than a saved list.
 *
 * <p>Reusable by any boss: give it the boss, a tag of its own, a cap, a reach, and the mob type (with
 * {@link #typeOr} for a mob from another mod with a vanilla stand-in).
 */
public final class RaisedAdds {
    private final Mob boss;
    private final String tag;
    private final int cap;
    private final double reach;
    private final Supplier<EntityType<?>> type;

    public RaisedAdds(Mob boss, String tag, int cap, double reach, Supplier<EntityType<?>> type) {
        this.boss = boss;
        this.tag = tag;
        this.cap = cap;
        this.reach = reach;
        this.type = type;
    }

    /** {@code id}'s type if that mod is loaded, else {@code fallback} (a type that makes no mob raises nothing). */
    public static EntityType<?> typeOr(String id, EntityType<?> fallback) {
        Optional<EntityType<?>> found = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(id));
        return found.orElse(fallback);
    }

    /** Whether {@code e} is one of the adds marked {@code tag}. */
    public static boolean ours(@Nullable Entity e, String tag) {
        return e instanceof Mob m && m.getPersistentData().contains(tag);
    }

    public boolean ours(@Nullable Entity e) {
        return ours(e, tag);
    }

    public List<Mob> standing(ServerLevel level) {
        return level.getEntitiesOfClass(Mob.class, boss.getBoundingBox().inflate(reach, 16.0, reach),
                m -> m.isAlive() && ours(m));
    }

    public int room(ServerLevel level) {
        return Math.max(0, cap - standing(level).size());
    }

    /** One add at {@code at}, marked with {@code mark} (a grave, a colour; any small number the boss keys them by). */
    public @Nullable Mob raise(ServerLevel level, Vec3 at, int mark) {
        if (room(level) <= 0) return null;
        if (!(type.get().create(level) instanceof Mob add)) return null;
        add.moveTo(at.x, at.y, at.z, boss.getRandom().nextFloat() * 360.0F, 0.0F);
        add.finalizeSpawn(level, level.getCurrentDifficultyAt(add.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        add.getPersistentData().putInt(tag, mark);
        add.setPersistenceRequired();
        for (EquipmentSlot slot : EquipmentSlot.values()) add.setDropChance(slot, 0.0F);
        Player near = level.getNearestPlayer(add, reach);
        if (near != null && !near.isCreative() && !near.isSpectator()) add.setTarget(near);
        level.addFreshEntity(add);
        return add;
    }

    /** The adds marked {@code mark}. */
    public List<Mob> marked(ServerLevel level, int mark) {
        return standing(level).stream().filter(m -> m.getPersistentData().getInt(tag) == mark).toList();
    }

    /** Every add gone back (the boss fell, a reset, the source broke). */
    public void clear(ServerLevel level) {
        standing(level).forEach(Entity::discard);
    }
}
