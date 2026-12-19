package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The Mourner's Mask ({@link Pieces}): a foe its wearer kills rises where it fell and fights for them for twenty
 * seconds. One mask raises one at a time, and only a soldier: nothing in {@code #c:bosses} or
 * {@code #exile_core:trinket/never_rises}, nothing with more than {@link Trinkets#MOURN_MOST_HEALTH} health, and never
 * one already risen. The risen is a fresh body of the same kind with the dead one's arms. It can't turn on a player,
 * drops nothing, and goes when its time is up, its raiser is gone, or the world loads it back from disk.
 */
public final class Mourned {
    public static final TagKey<EntityType<?>> NEVER = TagKey.create(Registries.ENTITY_TYPE, Pieces.id("trinket/never_rises"));
    private static final TagKey<EntityType<?>> BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
    /** On a risen body, so one saved with its chunk is known for what it was. */
    static final String MARK = "exile_mourned";
    private static final double SEEK = 16;
    private static final int THINK_EVERY = 10;

    /** A risen body: whose it is, and the game time it falls again. */
    private record Risen(UUID raiser, long until) {}

    private static final Map<Mob, Risen> RISEN = new WeakHashMap<>();

    private Mourned() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Mourned::onDeath);
        NeoForge.EVENT_BUS.addListener(Mourned::onTick);
        NeoForge.EVENT_BUS.addListener(Mourned::onTarget);
        NeoForge.EVENT_BUS.addListener(Mourned::onHarm);
        NeoForge.EVENT_BUS.addListener((LivingDropsEvent e) -> { if (isRisen(e.getEntity())) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((LivingExperienceDropEvent e) -> { if (isRisen(e.getEntity())) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (e.loadedFromDisk() && e.getEntity().getPersistentData().getBoolean(MARK)) e.setCanceled(true);
        });
    }

    public static boolean isRisen(Entity e) { return e instanceof Mob m && RISEN.containsKey(m); }

    /** The risen body {@code p} has standing now, or null. */
    public static Mob risenOf(ServerPlayer p) {
        for (Map.Entry<Mob, Risen> e : RISEN.entrySet()) {
            if (e.getValue().raiser().equals(p.getUUID()) && e.getKey().isAlive()) return e.getKey();
        }
        return null;
    }

    private static void onDeath(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p) raise(p, e.getEntity());
    }

    /** Raises {@code fallen} for {@code p} if their mask will have it. The risen body, or null. */
    public static Mob raise(ServerPlayer p, LivingEntity fallen) {
        if (!(fallen instanceof Mob dead) || !(fallen instanceof Enemy) || isRisen(fallen) || !Pieces.wears(p, Verb.MOURN)) return null;
        if (dead.getType().is(BOSSES) || dead.getType().is(NEVER) || dead.getMaxHealth() > Trinkets.MOURN_MOST_HEALTH
                || risenOf(p) != null || !(dead.level() instanceof ServerLevel level)) return null;
        if (!(dead.getType().create(level) instanceof Mob risen)) return null;
        risen.moveTo(dead.getX(), dead.getY(), dead.getZ(), dead.getYRot(), 0);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            risen.setItemSlot(slot, dead.getItemBySlot(slot).copy());
            risen.setDropChance(slot, 0);
        }
        risen.getPersistentData().putBoolean(MARK, true);
        risen.setGlowingTag(true);
        RISEN.put(risen, new Risen(p.getUUID(), level.getGameTime() + Trinkets.MOURN_TICKS));
        if (!level.addFreshEntity(risen)) {
            RISEN.remove(risen);
            return null;
        }
        level.sendParticles(ParticleTypes.SOUL, risen.getX(), risen.getY() + 0.5, risen.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, risen.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0f, 0.7f);
        return risen;
    }

    private static void onTick(EntityTickEvent.Post e) {
        if (RISEN.isEmpty() || !(e.getEntity() instanceof Mob risen) || !(risen.level() instanceof ServerLevel level)) return;
        Risen r = RISEN.get(risen);
        if (r == null || risen.tickCount % THINK_EVERY != 0) return;
        think(risen, r, level);
    }

    /** One thought of a risen body: fall when its time is up or its raiser is gone, else find someone to fight. */
    static void think(Mob risen, Risen r, ServerLevel level) {
        Player raiser = level.getPlayerByUUID(r.raiser());
        if (level.getGameTime() >= r.until() || raiser == null || !raiser.isAlive()) {
            fall(risen, level);
            return;
        }
        LivingEntity target = risen.getTarget();
        if (target != null && target.isAlive() && !(target instanceof Player) && !isRisen(target)) return;
        List<Mob> foes = level.getEntitiesOfClass(Mob.class, risen.getBoundingBox().inflate(SEEK),
                m -> m != risen && m.isAlive() && m instanceof Enemy && !isRisen(m));
        Mob nearest = null;
        for (Mob m : foes) if (nearest == null || m.distanceToSqr(risen) < nearest.distanceToSqr(risen)) nearest = m;
        risen.setTarget(nearest);
    }

    /** Runs a risen body's thought now (a test's clock). */
    static void thinkNow(Mob risen) {
        Risen r = RISEN.get(risen);
        if (r != null && risen.level() instanceof ServerLevel level) think(risen, r, level);
    }

    /** Ends a risen body's time now (a test's clock). */
    static void expire(Mob risen) {
        Risen r = RISEN.get(risen);
        if (r != null) RISEN.put(risen, new Risen(r.raiser(), 0));
    }

    private static void fall(Mob risen, ServerLevel level) {
        RISEN.remove(risen);
        level.sendParticles(ParticleTypes.SOUL, risen.getX(), risen.getY() + 0.5, risen.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        risen.discard();
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        if (RISEN.isEmpty() || !isRisen(e.getEntity())) return;
        LivingEntity next = e.getNewAboutToBeSetTarget();
        if (next instanceof Player || isRisen(next)) e.setCanceled(true);
    }

    private static void onHarm(LivingIncomingDamageEvent e) {
        if (RISEN.isEmpty()) return;
        if (e.getEntity() instanceof Player && isRisen(e.getSource().getEntity())) e.setCanceled(true);
    }
}
