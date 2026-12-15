package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 1 Artefacts' verbs (the Tolling Ring and the Ooze Regent, #2585): bells and gel. */
final class Act1Verbs {
    /** Toll Hammer: which hit rings, how far, and how long the daze lasts. */
    static final int TOLL_EVERY = 3, DAZE_TICKS = 20;
    static final double TOLL_RANGE = 4.0;
    /** Clapper Sword: how long an airborne blow stuns. */
    static final int CLAPPER_TICKS = 20;
    /** Carillon Crossbow: how far the ring turns hostile mobs. */
    static final double CARILLON_RANGE = 8.0;
    /** Ringcast Chakram: the circle's radius and how long one round takes. */
    static final double ORBIT_RADIUS = 3.0;
    static final int ORBIT_TICKS = 30;
    /** Shotbell Sling: how long a clockwork or iron foe stops. */
    static final int SHOTBELL_TICKS = 40;
    /** Tuning-Fork Wand: the damage its spells do to slimes, times the usual. */
    static final float NUCLEUS = 2.0F;
    /** Hushing Staff: the ring's reach and how long it hushes, and how far a hushed foe's cry would carry. */
    static final double HUSH_RANGE = 6.0, CRY_RANGE = 16.0;
    static final int HUSH_TICKS = 100;
    /** Gong Staff: how far its dome reaches round the player drawing it. */
    static final double DOME_RANGE = 4.0;
    /** Bell-Rope Lash: how long the mark lasts, and how far it calls summons. */
    static final int MARK_TICKS = 600;
    static final double MARK_RANGE = 48.0;
    /** Tower Horn: how far it sends summons, and at what. */
    static final double CHARGE_RANGE = 32.0;
    /** Bellwether's Lute: summons this near the player go unnoticed. */
    static final double FLOCK_RANGE = 16.0;
    static final String GELCUT_TAG = "exile_tinkers:gelcut";

    static final ModifierId THIRD_TOLL = ArtefactVerbs.verb("third_toll", ThirdToll::new);
    static final ModifierId GELCUT = ArtefactVerbs.marker("gelcut");
    static final ModifierId CLAPPER = ArtefactVerbs.verb("clapper", Clapper::new);
    static final ModifierId CARILLON = ArtefactVerbs.marker("carillon");
    static final ModifierId ORBIT = ArtefactVerbs.marker("orbit");
    static final ModifierId SHOTBELL = ArtefactVerbs.marker("shotbell");
    static final ModifierId NUCLEUS_STRIKE = ArtefactVerbs.marker("nucleus_strike");
    static final ModifierId HUSH = ArtefactVerbs.marker("hushcall");   // not "hush": Gravewax's trait has that id (#3201)
    static final ModifierId GONG_DOME = ArtefactVerbs.marker("gong_dome");
    static final ModifierId BELL_ROPE = ArtefactVerbs.verb("bell_rope", BellRope::new);
    static final ModifierId CHARGE_CALL = ArtefactVerbs.marker("charge_call");
    static final ModifierId BELLWETHER = ArtefactVerbs.marker("bellwether");

    private static final Map<LivingEntity, Integer> TOLLS = new WeakHashMap<>();
    private static final Map<ThrownTool, Orbit> ORBITS = new WeakHashMap<>();
    private static final Map<Mob, Long> HUSHED = new WeakHashMap<>();
    private static final Map<Player, Long> DOME_SPENT = new WeakHashMap<>();
    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();

    private record Orbit(Player thrower, long start, double from, float damage, Set<Entity> cut) {}

    private record Mark(LivingEntity owner, long until) {}

    private Act1Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onDeath);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onSplit);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onIncoming);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onTarget);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act1Verbs::onUse);
    }

    /** Toll Hammer: every third blow rings, and foes round the target are dazed. */
    static final class ThirdToll extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!toll(attacker)) return;
            for (LivingEntity l : target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(TOLL_RANGE),
                    l -> ArtefactVerbs.foe(l, attacker))) {
                ArtefactVerbs.stun(l, attacker, DAZE_TICKS);
            }
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.2F, 0.7F);
        }
    }

    /** Counts {@code attacker}'s blow; whether this one is the {@link #TOLL_EVERY}th. */
    static boolean toll(LivingEntity attacker) {
        int n = TOLLS.getOrDefault(attacker, 0) + 1;
        TOLLS.put(attacker, n % TOLL_EVERY);
        return n % TOLL_EVERY == 0;
    }

    /** Clapper Sword: a blow struck while off the ground stuns. */
    static final class Clapper extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!airborne(attacker)) return;
            ArtefactVerbs.stun(target, attacker, CLAPPER_TICKS);
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6F, 1.6F);
        }
    }

    /** Whether {@code who} is off the ground: not standing, swimming, climbing or riding. */
    static boolean airborne(LivingEntity who) {
        return !who.onGround() && !who.isInWater() && !who.onClimbable() && !who.isPassenger();
    }

    /** Bell-Rope Lash: the struck foe is marked, and your summons keep returning to it. */
    static final class BellRope extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            MARKS.put(target, new Mark(attacker, target.level().getGameTime() + MARK_TICKS));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false), attacker);
            for (Mob m : ArtefactVerbs.summons(attacker, MARK_RANGE)) m.setTarget(target);
        }
    }

    /** Gelcutter: a slime it kills is marked so it doesn't split. */
    private static void onDeath(LivingDeathEvent e) {
        DamageSource src = e.getSource();
        if (e.getEntity() instanceof Slime slime && src.getEntity() instanceof LivingEntity killer && src.getDirectEntity() == killer
                && ArtefactVerbs.has(killer.getMainHandItem(), GELCUT)) {
            slime.getPersistentData().putBoolean(GELCUT_TAG, true);
        }
    }

    private static void onSplit(MobSplitEvent e) {
        if (e.getParent().getPersistentData().getBoolean(GELCUT_TAG)) e.setCanceled(true);
    }

    /** Carillon Crossbow turns hostile mobs on the struck foe; Shotbell Sling stops clockwork. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        Entity direct = e.getSource().getDirectEntity();
        LivingEntity target = e.getEntity();
        if (direct == null || direct.level().isClientSide || e.getNewDamage() <= 0) return;
        LivingEntity by = e.getSource().getEntity() instanceof LivingEntity l ? l : null;
        if (ArtefactVerbs.stamped(direct, CARILLON)) carillon(target);
        if (ArtefactVerbs.stamped(direct, SHOTBELL) && target.getType().is(ArtefactVerbs.CLOCKWORK)) {
            ArtefactVerbs.stun(target, by, SHOTBELL_TICKS);
        }
    }

    /** Every hostile mob near {@code rung} turns on it; how many. */
    static int carillon(LivingEntity rung) {
        int n = 0;
        for (Mob m : rung.level().getEntitiesOfClass(Mob.class, rung.getBoundingBox().inflate(CARILLON_RANGE),
                m -> m != rung && ArtefactVerbs.hostile(m))) {
            m.setTarget(rung);
            n++;
        }
        rung.level().playSound(null, rung.getX(), rung.getY(), rung.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
        return n;
    }

    /** Tuning-Fork Wand: its spells strike a slime's nucleus. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof Slime && e.getSource().getEntity() instanceof Player p
                && ArtefactVerbs.spellHit(e.getSource(), p, NUCLEUS_STRIKE)) {
            e.setAmount(e.getAmount() * NUCLEUS);
        }
    }

    /** Ringcast Chakram: a throw becomes a round about the thrower. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof ThrownTool thrown)
                || !ArtefactVerbs.has(thrown.getDisplayTool(), ORBIT) || !(thrown.getOwner() instanceof Player p)) return;
        float damage = ToolStack.from(thrown.getDisplayTool()).getStats().get(ToolStats.ATTACK_DAMAGE);
        double from = Math.atan2(thrown.getZ() - p.getZ(), thrown.getX() - p.getX());
        thrown.setNoGravity(true);
        ORBITS.put(thrown, new Orbit(p, e.getLevel().getGameTime(), from, damage, new HashSet<>()));
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        orbit(level, now);
        if (now % 20 != 0 || MARKS.isEmpty()) return;
        Iterator<Map.Entry<LivingEntity, Mark>> it = MARKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Mark> m = it.next();
            LivingEntity foe = m.getKey();
            if (foe.level() != level) continue;
            if (!foe.isAlive() || m.getValue().until() <= now || !m.getValue().owner().isAlive()) {
                it.remove();
                continue;
            }
            for (Mob s : ArtefactVerbs.summons(m.getValue().owner(), MARK_RANGE)) {
                if (s.getTarget() != foe) s.setTarget(foe);
            }
        }
    }

    /** Ringcast Chakram: each orbiting chakram moves round its thrower, cutting what it meets, then comes home. */
    private static void orbit(ServerLevel level, long now) {
        if (ORBITS.isEmpty()) return;
        Iterator<Map.Entry<ThrownTool, Orbit>> it = ORBITS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ThrownTool, Orbit> o = it.next();
            ThrownTool ring = o.getKey();
            Orbit at = o.getValue();
            if (ring.level() != level) continue;
            Player p = at.thrower();
            long t = now - at.start();
            if (ring.isRemoved() || !p.isAlive() || p.level() != level || t >= ORBIT_TICKS) {
                it.remove();
                if (!ring.isRemoved() && p.isAlive() && p.getInventory().add(ring.getPickupItemStackOrigin().copy())) ring.discard();
                else ring.setNoGravity(false);
                continue;
            }
            double a = at.from() + Math.PI * 2 * t / ORBIT_TICKS;
            Vec3 pos = new Vec3(p.getX() + Math.cos(a) * ORBIT_RADIUS, p.getY(0.5), p.getZ() + Math.sin(a) * ORBIT_RADIUS);
            ring.setPos(pos);
            ring.setDeltaMovement(Vec3.ZERO);
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, ring.getBoundingBox().inflate(0.75),
                    l -> ArtefactVerbs.foe(l, p) && !at.cut().contains(l))) {
                at.cut().add(l);
                l.hurt(p.damageSources().playerAttack(p), at.damage());
            }
        }
    }

    /** Hushing Staff: a cast hushes the foes round the caster. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ArtefactVerbs.has(e.getItem(), HUSH)) return;
        hush(p);
    }

    /** Hushes every hostile mob within {@link #HUSH_RANGE} of {@code caster}; how many. */
    static int hush(LivingEntity caster) {
        long until = caster.level().getGameTime() + HUSH_TICKS;
        int n = 0;
        for (Mob m : caster.level().getEntitiesOfClass(Mob.class, caster.getBoundingBox().inflate(HUSH_RANGE), ArtefactVerbs::hostile)) {
            HUSHED.put(m, until);
            n++;
        }
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 1.0F, 0.5F);
        return n;
    }

    /**
     * Hushing Staff: a hushed foe's cry for help goes unheard, so a mob of its kind that wasn't hurt itself doesn't take
     * up its fight. Bellwether's Lute: hostile mobs don't pick on the summons of a player playing it.
     */
    private static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity next = e.getNewAboutToBeSetTarget();
        if (next == null || !(e.getEntity() instanceof Mob m) || m.level().isClientSide) return;
        if (heardHushed(m, next)) {
            e.setCanceled(true);
            return;
        }
        if (ArtefactVerbs.hostile(m) && ArtefactVerbs.ownerOf(next) instanceof Player owner
                && ArtefactVerbs.using(owner, BELLWETHER) && owner.distanceToSqr(next) <= FLOCK_RANGE * FLOCK_RANGE) {
            e.setCanceled(true);
        }
    }

    /** Whether {@code m} is answering the cry of a hushed mob of its kind against {@code next}. */
    static boolean heardHushed(Mob m, LivingEntity next) {
        if (HUSHED.isEmpty() || m.getTarget() != null || m.getLastHurtByMob() == next) return false;
        long now = m.level().getGameTime();
        for (Map.Entry<Mob, Long> h : HUSHED.entrySet()) {
            Mob crier = h.getKey();
            if (crier != m && h.getValue() > now && crier.level() == m.level() && crier.getClass() == m.getClass()
                    && crier.getLastHurtByMob() == next && crier.distanceToSqr(m) <= CRY_RANGE * CRY_RANGE) {
                return true;
            }
        }
        return false;
    }

    /** Gong Staff: while drawn, the first arrow at you or anyone near turns aside. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow arrow) || arrow.level().isClientSide
                || !(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity struck)) return;
        Player guard = guard(struck, arrow.getOwner());
        if (guard == null) return;
        DOME_SPENT.put(guard, arrow.level().getGameTime());
        arrow.setDeltaMovement(arrow.getDeltaMovement().scale(-0.25));
        arrow.level().playSound(null, struck.getX(), struck.getY(), struck.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0F, 1.2F);
        e.setCanceled(true);
    }

    /** The player whose unspent Gong dome covers {@code struck} from {@code shooter}'s arrow, or null. */
    static Player guard(LivingEntity struck, Entity shooter) {
        long now = struck.level().getGameTime();
        for (Player p : struck.level().getEntitiesOfClass(Player.class, struck.getBoundingBox().inflate(DOME_RANGE),
                p -> ArtefactVerbs.using(p, GONG_DOME))) {
            boolean ward = struck == p || struck instanceof Player || struck.isAlliedTo(p) || ArtefactVerbs.ownerOf(struck) == p;
            Long spent = DOME_SPENT.get(p);
            boolean fresh = spent == null || now - spent > p.getTicksUsingItem();
            if (ward && fresh && shooter != p && shooter != struck) return p;
        }
        return null;
    }

    /** Tower Horn: before its call, every summon goes for the foe you face. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        Player p = e.getEntity();
        ItemStack horn = e.getItemStack();
        if (p.level().isClientSide || !ArtefactVerbs.has(horn, CHARGE_CALL) || p.getCooldowns().isOnCooldown(horn.getItem())) return;
        LivingEntity foe = ArtefactVerbs.faced(p, CHARGE_RANGE);
        if (foe == null) return;
        for (Mob m : ArtefactVerbs.summons(p, CHARGE_RANGE)) m.setTarget(foe);
    }
}
