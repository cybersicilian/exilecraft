package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.Assault;
import com.cybersicilian.exile.rules.defence.EdgeWalk;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.defence.WallSurvey;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Raider roles on any mob, one list for the nightly bands and the invasions (docs/invasions-and-defense.md, "Roles,
 * shared with the bands"; #1906). A raider's role, its aim (the spot outside its stretch of the side it came from, picked
 * by exile-rules' {@link Assault#aim}) and its target are kept in its persistent data, and its goals are put on it when
 * it is given the role and again whenever it comes back from disk. Every role marches ({@link MarchGoal}); climbers,
 * sappers and breachers work the wall where they stick; thieves rob the stores, fire-throwers throw fire and archers of
 * any kind shoot; shield bearers turn shots from in front; bombards stand off beyond the arrows, behind a shield bearer,
 * and shell the wall (#1913). A flier that can fly flies over; one that can't marches.
 */
public final class RaiderRoles {
    static final String ROLE = "exile_legends.raid_role";
    static final String AIM = "exile_legends.raid_aim";
    static final String GOAL = "exile_legends.raid_goal";
    /** Mobs that shoot their own way: an archer's role adds no volley to them (the biters' spitters). */
    public static final TagKey<EntityType<?>> OWN_RANGED = TagKey.create(Registries.ENTITY_TYPE, rl("own_ranged"));
    /** Stores a thief passes by: the strongbox's hook (docs, "Gleaning"). */
    public static final TagKey<Block> STRONGBOXES = TagKey.create(Registries.BLOCK, rl("strongboxes"));
    /** Told of every block a sapper digs (the listening drum hears them, #1907). */
    public interface DigListener {
        void dug(ServerLevel level, BlockPos at, Mob sapper);
    }

    private static final List<DigListener> DIGS = new CopyOnWriteArrayList<>();
    /** Mobs whose goals are on them; a mob loaded from disk is a new one and gets them again. */
    private static final Set<Mob> ARMED = Collections.newSetFromMap(new WeakHashMap<>());

    private RaiderRoles() {
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath("exile_legends", path);
    }

    /** Makes {@code m} a raider of {@code role} that marches at {@code aim} (none: straight on) and then on {@code goal}. */
    public static void give(Mob m, RaidRole role, @Nullable BlockPos aim, BlockPos goal) {
        CompoundTag t = m.getPersistentData();
        t.putString(ROLE, role.id());
        if (aim != null) t.putLong(AIM, aim.asLong());
        else t.remove(AIM);
        t.putLong(GOAL, goal.asLong());
        arm(m);
    }

    /** Moves a raider's target to {@code goal}, as a moving target does (the stores, the loudest block, a player; #2978). */
    public static void retarget(Mob m, BlockPos goal) {
        if (marching(m)) m.getPersistentData().putLong(GOAL, goal.asLong());
    }

    /** The role a raider was given, if any. */
    public static Optional<RaidRole> role(Entity e) {
        CompoundTag t = e.getPersistentData();
        if (!t.contains(ROLE)) return Optional.empty();
        try {
            return Optional.of(RaidRole.parse(t.getString(ROLE)));
        } catch (IllegalArgumentException x) {
            return Optional.empty();
        }
    }

    /** Whether a thief carries a stolen stack (it can't blink while it does). */
    public static boolean carrying(Mob m) {
        return ThiefGoal.carrying(m);
    }

    /**
     * How far a thief carrying a stolen stack is on its way out: 0 at its target, 1 where it is gone with the stack
     * ({@link ThiefGoal#GONE} out); 0 while it carries nothing. The Gleaning elder's tell reads it (#1166).
     */
    public static double away(Mob m) {
        if (!ThiefGoal.carrying(m)) return 0;
        Vec3 from = goal(m).map(Vec3::atCenterOf).orElse(m.position());
        return Math.min(1, Math.hypot(m.getX() - from.x, m.getZ() - from.z) / ThiefGoal.GONE);
    }

    /** Whether a raider marches by its role's goals, so the managers' own march leaves it be. */
    public static boolean marching(Entity e) {
        return e.getPersistentData().contains(ROLE);
    }

    static Optional<BlockPos> aim(Mob m) {
        CompoundTag t = m.getPersistentData();
        return t.contains(AIM) ? Optional.of(BlockPos.of(t.getLong(AIM))) : Optional.empty();
    }

    /** The raider has reached its aim (or given it up): on to the target. */
    static void reached(Mob m) {
        m.getPersistentData().remove(AIM);
    }

    static Optional<BlockPos> goal(Mob m) {
        CompoundTag t = m.getPersistentData();
        return t.contains(GOAL) ? Optional.of(BlockPos.of(t.getLong(GOAL))) : Optional.empty();
    }

    /** Puts its role's goals on a raider, once per mob. */
    static void arm(Mob m) {
        Optional<RaidRole> role = role(m);
        if (role.isEmpty() || !ARMED.add(m)) return;
        m.goalSelector.addGoal(MarchGoal.PRIORITY, march(m, role.get()));
        switch (role.get()) {
            case THIEF -> m.goalSelector.addGoal(1, new ThiefGoal(m));
            case ARSONIST -> m.goalSelector.addGoal(4, new ArsonGoal(m));
            case BOMBARD -> m.goalSelector.addGoal(MarchGoal.PRIORITY - 1, new BombardGoal(m)); // stands off (#1913)
            case RANGED -> {
                if (!(m instanceof RangedAttackMob) && !m.getType().is(OWN_RANGED)) m.goalSelector.addGoal(1, new VolleyGoal(m));
            }
            default -> {
            }
        }
    }

    /** The march a role makes: climbers, sappers and breachers each work a wall that stops them their own way. */
    static MarchGoal march(Mob m, RaidRole role) {
        return switch (role) {
            case CLIMBER -> new ClimbGoal(m);
            case SAPPER -> new SapGoal(m);
            case BREACHER -> new BreachGoal(m);
            default -> new MarchGoal(m);
        };
    }

    /**
     * Each role's aim on the side at {@code side} (radians, 0 east) of the town at {@code center}: the spot just outside
     * the stretch of the side's fan it pulls hardest toward, or in at the middle down an open bearing. Unloaded spots
     * give no aim.
     */
    public static Map<RaidRole, BlockPos> aims(ServerLevel level, BlockPos center, double side) {
        List<EdgeWalk.Reach> fan = WallSurvey.fan(level, center, side, WallSurvey.armed(level, WallSurvey.turrets(level, center)));
        List<Front> fronts = fan.stream().map(EdgeWalk.Reach::front).toList();
        Map<RaidRole, BlockPos> out = new EnumMap<>(RaidRole.class);
        for (RaidRole r : RaidRole.values()) {
            int i = Assault.aim(r, fronts);
            if (i < 0) continue;
            int at = Assault.aimAt(fan.get(i).at(), WallSurvey.INNER);
            BlockPos p = WallSurvey.out(level, center, Assault.bearing(side, i), at);
            if (level.isLoaded(p)) out.put(r, p);
        }
        return out;
    }

    /** As {@link #aims(ServerLevel, BlockPos, double)}, on the side {@code from} lies on (a band's muster). */
    public static Map<RaidRole, BlockPos> aims(ServerLevel level, BlockPos center, BlockPos from) {
        return aims(level, center, Math.atan2(from.getZ() - center.getZ(), from.getX() - center.getX()));
    }

    /** Adds a listener told of every block a sapper digs, where it dug and who. */
    public static void onDig(DigListener listener) {
        DIGS.add(listener);
    }

    static void dug(ServerLevel level, BlockPos at, Mob sapper) {
        for (DigListener l : DIGS) l.dug(level, at, sapper);
    }

    public static void register(IEventBus game) {
        game.addListener(RaiderRoles::onJoin);
        game.addListener(RaiderRoles::onIncomingDamage);
        game.addListener(RaiderRoles::onEnderTeleport);
    }

    /**
     * A thief carrying a stolen stack can't blink away with it (#555): an enderman thief (the Gleaning's) has to walk
     * out like any other, so it can be caught. It may teleport again once it has dropped or lost the stack.
     */
    static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        if (event.getEntityLiving() instanceof Mob m && !m.level().isClientSide() && ThiefGoal.carrying(m)) {
            event.setCanceled(true);
        }
    }

    /** A raider back from disk gets its role's goals again. */
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob m && marching(m)) arm(m);
    }

    /**
     * Shield bearers turn shots that come at them from in front ({@link Assault#shields}); from the side or behind they
     * hit, so the answer is to flank them. Vanilla mobs never raise a shield, so this is the verb.
     */
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity v = event.getEntity();
        if (v.level().isClientSide() || role(v).orElse(null) != RaidRole.SHIELD) return;
        DamageSource s = event.getSource();
        if (!s.is(DamageTypeTags.IS_PROJECTILE)) return;
        Vec3 from = from(s, v);
        if (from == null || !Assault.shields(v.yBodyRot, from.x, from.z)) return;
        event.setCanceled(true);
        v.level().playSound(null, v.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1F, 1F);
    }

    /** Which way a shot came from, off the one it hit: back along its flight, else from where it was loosed. */
    @Nullable
    private static Vec3 from(DamageSource s, LivingEntity v) {
        Entity shot = s.getDirectEntity();
        if (shot != null && shot.getDeltaMovement().horizontalDistanceSqr() > 1e-6) return shot.getDeltaMovement().scale(-1);
        Vec3 at = s.getSourcePosition();
        return at == null ? null : at.subtract(v.position());
    }
}
