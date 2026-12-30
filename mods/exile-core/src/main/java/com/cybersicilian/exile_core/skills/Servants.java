package com.cybersicilian.exile_core.skills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Creatures bound to a player for a while (#2421): the lich's raised dead, the vampire's thralls. A general mechanism;
 * the perks that bind, order and spend servants live with their skills ({@link LichPerks}, {@link VampirePerks}).
 * <ul>
 *   <li>A servant never takes its master, the master's allies ({@link SentinelPerks#ally}), its fellow servants, or any
 *       player as its mark, unless its master ordered it.</li>
 *   <li>A servant that obeys goes for whatever its master strikes and whatever strikes its master.</li>
 *   <li>With nothing to fight it follows its master: it walks back past 6 blocks and is drawn to them past 24.</li>
 *   <li>Neither master nor servant harms the other; a servant drops nothing and no experience.</li>
 *   <li>At expiry raised servants crumble and living thralls are released; {@link #FOREVER} servants stay until they fall.</li>
 *   <li>A guard ({@link #guard}: the Archlich's standing dead) never follows: it keeps to its post, goes for any hostile
 *       within 12 blocks of it, and walks back when the fight is done.</li>
 * </ul>
 * The binding is kept on the creature (its persistent data), so it outlasts a reload.
 */
public final class Servants {
    public static final long FOREVER = Long.MAX_VALUE;
    public static final String LICH = "lich", THRALL = "thrall", GUARD = "guard";
    static final double ORDERS = 32, HEEL = 6, DRAW = 24, WATCH = 12;
    static final int MOST = 8;
    private static final String OWNER = "exile_servant_of", UNTIL = "exile_servant_until", KIND = "exile_servant_kind",
            POST = "exile_servant_post", DAWN = "exile_thrall_dawn";

    private static final Set<Mob> ALL = Collections.newSetFromMap(new WeakHashMap<>());
    private static final List<BiConsumer<ServerPlayer, Mob>> ON_FALL = new ArrayList<>();
    /** Set while a master's order is being given, so the mark takes. */
    private static boolean ordering;

    private Servants() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Servants::onJoin);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.MobDespawnEvent e) -> {
            if (ALL.contains(e.getEntity()) && THRALL.equals(kind(e.getEntity())))
                e.setResult(net.neoforged.neoforge.event.entity.living.MobDespawnEvent.Result.DENY);
        });
        NeoForge.EVENT_BUS.addListener(Servants::onServerTick);
        NeoForge.EVENT_BUS.addListener(Servants::onTarget);
        NeoForge.EVENT_BUS.addListener(Servants::onIncoming);
        NeoForge.EVENT_BUS.addListener(Servants::onHit);
        NeoForge.EVENT_BUS.addListener(Servants::onDeath);
        NeoForge.EVENT_BUS.addListener(Servants::onDrops);
        NeoForge.EVENT_BUS.addListener(Servants::onXp);
    }

    /** Called with the master and the servant when a servant falls in a fight (not when it crumbles). */
    public static void onFall(BiConsumer<ServerPlayer, Mob> hook) { ON_FALL.add(hook); }

    /** Binds {@code m} to {@code owner} until game time {@code until}; false when the master already has {@link #MOST}. */
    public static boolean bind(Mob m, ServerPlayer owner, String kind, long until) {
        if (!isServant(m) && count(owner) >= MOST) return false;
        CompoundTag d = m.getPersistentData();
        d.putUUID(OWNER, owner.getUUID());
        d.putLong(UNTIL, until);
        d.putString(KIND, kind);
        if (!THRALL.equals(kind)) m.setPersistenceRequired();
        m.setTarget(null);
        ALL.add(m);
        return true;
    }

    /** Binds {@code m} to {@code owner} for good as a {@link #GUARD} keeping to {@code post}; false as {@link #bind}. */
    public static boolean guard(Mob m, ServerPlayer owner, BlockPos post) {
        if (!bind(m, owner, GUARD, FOREVER)) return false;
        m.getPersistentData().putLong(POST, post.asLong());
        return true;
    }

    /** Posting a living thrall never makes it permanent. */
    static boolean watch(Mob m, BlockPos post) {
        if (!isServant(m) || !THRALL.equals(kind(m))) return false;
        m.getPersistentData().putLong(POST, post.asLong());
        return true;
    }

    private static final String FORMATION = "exile_formation_post";

    static void formation(Mob m, BlockPos post) {
        m.getPersistentData().putLong(FORMATION, post.asLong());
        m.setTarget(null);
        keep(m, post);
    }

    static void follow(Mob m) {
        m.getPersistentData().remove(FORMATION);
    }

    /** Explicit formation overrides a servant's usual post without altering its lifespan or kind. */
    public static Optional<BlockPos> post(Entity e) {
        if (isServant(e) && e.getPersistentData().contains(FORMATION))
            return Optional.of(BlockPos.of(e.getPersistentData().getLong(FORMATION)));
        return isServant(e) && (GUARD.equals(kind(e)) || THRALL.equals(kind(e))) && e.getPersistentData().contains(POST)
                ? Optional.of(BlockPos.of(e.getPersistentData().getLong(POST))) : Optional.empty();
    }

    /** Moves a servant's time to {@code until}, never earlier. */
    static void wind(Mob m) {
        long end = m.getPersistentData().getLong(UNTIL);
        if (end > 0 && end < FOREVER - 1200) extend(m, end + 1200);
        else m.heal(4);
    }

    public static void extend(Mob m, long until) {
        if (isServant(m)) m.getPersistentData().putLong(UNTIL, Math.max(until, m.getPersistentData().getLong(UNTIL)));
    }

    public static boolean isServant(Entity e) { return e instanceof Mob && e.getPersistentData().hasUUID(OWNER); }

    public static UUID ownerOf(Entity e) { return isServant(e) ? e.getPersistentData().getUUID(OWNER) : null; }

    public static boolean servantOf(Entity e, Player p) { return p != null && p.getUUID().equals(ownerOf(e)); }

    public static String kind(Entity e) { return e.getPersistentData().getString(KIND); }

    public static int count(ServerPlayer owner) {
        int n = 0;
        for (Mob m : ALL) if (m.isAlive() && servantOf(m, owner)) n++;
        return n;
    }

    /** The master, when online in the servant's level. */
    private static ServerPlayer master(Mob m) {
        UUID id = ownerOf(m);
        return id != null && m.level().getPlayerByUUID(id) instanceof ServerPlayer p ? p : null;
    }

    /** Whether this servant takes its master's orders: the raised dead always; thralls only with Command. */
    private static boolean obeys(Mob m, ServerPlayer owner) {
        return !THRALL.equals(kind(m)) || ExileSkills.has(owner, VampirePerks.COMMAND);
    }

    /** Turns every obedient servant of {@code owner} within reach on {@code foe}. */
    public static void order(ServerPlayer owner, LivingEntity foe) {
        if (foe == owner || servantOf(foe, owner) || SentinelPerks.ally(owner, foe) || !foe.isAlive()) return;
        ordering = true;
        try {
            for (Mob m : ALL) {
                if (m.isAlive() && m != foe && servantOf(m, owner) && m.level() == owner.level()
                        && m.distanceToSqr(owner) < ORDERS * ORDERS && obeys(m, owner)) m.setTarget(foe);
            }
        } finally {
            ordering = false;
        }
    }

    private static void crumble(Mob m) {
        if (m.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY(0.5), m.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        }
        m.discard();
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel && e.getEntity() instanceof Mob m && isServant(m)) ALL.add(m);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (ALL.isEmpty() || e.getServer().getTickCount() % 20 != 0) return;
        for (Mob m : new ArrayList<>(ALL)) {
            if (m.isRemoved() || !m.isAlive()) {
                ALL.remove(m);
                continue;
            }
            CompoundTag data = m.getPersistentData();
            boolean thrall = THRALL.equals(kind(m));
            boolean expired = expired(thrall && data.contains(DAWN), m.level().getDayTime(), data.getLong(DAWN),
                    m.level().getGameTime(), data.getLong(UNTIL));
            if (expired) {
                if (thrall) release(m);
                else {
                    ALL.remove(m);
                    crumble(m);
                }
                continue;
            }
            if (m.getTarget() != null && m.getTarget().isAlive()) {
                if (thrall && !m.getAttributes().hasAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE))
                    assist(m, m.getTarget());
                continue;
            }
            Optional<BlockPos> post = post(m);
            if (post.isPresent()) {
                keep(m, post.get());
                continue;
            }
            ServerPlayer owner = master(m);
            if (owner == null) continue;
            double d = m.distanceToSqr(owner);
            if (d > DRAW * DRAW) m.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            else if (d > HEEL * HEEL) m.getNavigation().moveTo(owner, 1.2);
        }
    }

    /** A living thrall keeps its identity and possessions when daylight ends the bond. */
    static void release(Mob m) {
        ALL.remove(m);
        CompoundTag d = m.getPersistentData();
        d.remove(OWNER);
        d.remove(UNTIL);
        d.remove(KIND);
        d.remove(POST);
        d.remove(FORMATION);
        d.remove(DAWN);
        m.setTarget(null);
        m.getNavigation().stop();
    }

    static boolean expired(boolean solar, long dayTime, long dawn, long gameTime, long until) {
        return solar ? dayTime >= dawn : gameTime >= until;
    }

    static void dawn(Mob m, long dayTime) {
        m.getPersistentData().putLong(DAWN, dayTime);
    }

    /** A passive creature has no attack goal. Give only commanded thralls a basic melee action. */
    private static void assist(Mob m, LivingEntity foe) {
        ServerPlayer owner = master(m);
        if (owner == null || !obeys(m, owner) || SentinelPerks.ally(owner, foe) || servantOf(foe, owner)
                || foe == owner || !m.canAttack(foe) || m.distanceToSqr(owner) > ORDERS * ORDERS) {
            m.setTarget(null);
            return;
        }
        if (!m.isWithinMeleeAttackRange(foe) || !m.hasLineOfSight(foe)) {
            m.getNavigation().moveTo(foe, 1.25);
            return;
        }
        m.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        foe.hurt(m.damageSources().mobAttack(m), 1F);
    }

    /** A guard with nothing to fight: it takes the nearest hostile near its post, or walks back to it. */
    private static void keep(Mob m, BlockPos post) {
        if (!m.level().hasChunkAt(post)) return;
        Mob foe = m.level().getEntitiesOfClass(Mob.class, new AABB(post).inflate(WATCH),
                o -> o.isAlive() && o instanceof Enemy && !isServant(o)).stream()
                .min(Comparator.comparingDouble(o -> o.distanceToSqr(m))).orElse(null);
        if (foe != null) m.setTarget(foe);
        else if (m.distanceToSqr(post.getCenter()) > HEEL * HEEL) m.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        if (ordering || !(e.getEntity() instanceof Mob m) || !isServant(m)) return;
        LivingEntity to = e.getNewAboutToBeSetTarget();
        if (to == null) return;
        ServerPlayer owner = master(m);
        boolean friend = to instanceof Player || (owner != null && servantOf(to, owner)) || ownerOf(to) != null && ownerOf(to).equals(ownerOf(m));
        if (friend) e.setCanceled(true);
    }

    /** No harm between a master and their servants, or among servants of one master. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        Entity by = e.getSource().getEntity();
        LivingEntity hurt = e.getEntity();
        if (by == null) return;
        UUID a = by instanceof Player ? by.getUUID() : ownerOf(by), b = hurt instanceof Player ? hurt.getUUID() : ownerOf(hurt);
        if (a != null && a.equals(b) && (isServant(by) || isServant(hurt))) e.setCanceled(true);
    }

    /** Orders: what the master strikes, and what strikes the master. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (ALL.isEmpty() || e.getNewDamage() <= 0) return;
        Entity by = e.getSource().getEntity();
        if (by instanceof ServerPlayer p && e.getEntity() != p) order(p, e.getEntity());
        if (e.getEntity() instanceof ServerPlayer p && by instanceof LivingEntity foe && foe != p && !servantOf(foe, p)) order(p, foe);
    }

    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Mob m) || !isServant(m)) return;
        ALL.remove(m);
        ServerPlayer owner = master(m);
        if (owner != null) for (BiConsumer<ServerPlayer, Mob> hook : ON_FALL) hook.accept(owner, m);
    }

    private static void onDrops(LivingDropsEvent e) {
        if (isServant(e.getEntity()) && !THRALL.equals(kind(e.getEntity()))) e.setCanceled(true);
    }

    private static void onXp(LivingExperienceDropEvent e) {
        if (isServant(e.getEntity())) e.setCanceled(true);
    }
}
