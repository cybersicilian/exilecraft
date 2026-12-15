package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 9 Artefacts' verbs (the Moon's six, #2587): ledges, reach, shadow, tides, plates and cranes. */
final class Act9Verbs {
    /** Selenarch's Horn: how far from the foe it looks for an edge, and how deep the drop must be. */
    static final int LEDGE_REACH = 2, LEDGE_DROP = 3;
    /** Overreach Cleaver: how near the end of your reach counts, and how long a foe stays hamstrung. */
    static final double REACH_SLACK = 0.6;
    static final int HAMSTRING_TICKS = 100;
    static final ResourceLocation HAMSTRING_ID = ExileTinkers.id("artefact/hamstring");
    /** Shadow Reap: how far your shadow reaches, and how near it falls when the sun stands high. */
    static final double SHADOW_REACH = 4.0, SHADOW_NOON = 1.5;
    /** Harrier's Repeater: how long a foe it runs down can't move. */
    static final int RUN_DOWN_TICKS = 40;
    /** Hook Chakram: how near a shot must pass to be snatched. */
    static final double SNATCH_REACH = 2.0;
    /** Hanging Bow: how long a missed arrow waits, how near a foe must come, and what it does. */
    static final int WAIT_TICKS = 600;
    static final double WAIT_REACH = 1.2;
    static final float WAIT_DAMAGE = 6.0F;
    /** Regolith Staff: the dome's reach and how long it stands. */
    static final double DOME_RANGE = 6.0;
    static final int DOME_TICKS = 200;
    /** Gleam Wand: what one of its bolts heals an ally. */
    static final float GLEAM_HEAL = 4.0F;
    /** Tidal Staff: how far the undertow reaches, how long it holds, and what it does each second. */
    static final double UNDERTOW_RANGE = 8.0;
    static final int UNDERTOW_TICKS = 80;
    static final float UNDERTOW_DAMAGE = 2.0F;
    /** Ring-Plate Lash: how long a foe's plates stay pried. */
    static final int PRY_TICKS = 200;
    /** Crane Horn: how far it hooks, how far it looks for a foe to swing into, and what the crash does. */
    static final double CRANE_RANGE = 16.0, SWING_RANGE = 8.0;
    static final float SWING_DAMAGE = 6.0F;
    static final int SWING_TICKS = 30;
    /** Moonwake Lute: how far it hears your summons, and the leap's nearest and farthest. */
    static final double MOON_RANGE = 24.0, LEAP_NEAR = 3.0, LEAP_FAR = 8.0;

    static final ModifierId LEDGE_THROW = ArtefactVerbs.verb("ledge_throw", LedgeThrow::new);
    static final ModifierId HAMSTRING = ArtefactVerbs.verb("hamstring", Hamstring::new);
    static final ModifierId SHADOW_REAP = ArtefactVerbs.verb("shadow_reap", ShadowReap::new);
    static final ModifierId RUN_DOWN = ArtefactVerbs.marker("run_down");
    static final ModifierId SNATCH = ArtefactVerbs.marker("snatch");
    static final ModifierId WAITING_ARROW = ArtefactVerbs.marker("waiting_arrow");
    static final ModifierId REGOLITH_DOME = ArtefactVerbs.marker("regolith_dome");
    static final ModifierId GLEAM_MEND = ArtefactVerbs.marker("gleam_mend");
    static final ModifierId UNDERTOW = ArtefactVerbs.marker("drag_under");   // not "undertow": the Tides' material trait has that id
    static final ModifierId PRY = ArtefactVerbs.verb("pry", Pry::new);
    static final ModifierId CRANE_SWING = ArtefactVerbs.marker("crane_swing");
    static final ModifierId MOON_LEAP = ArtefactVerbs.marker("moon_leap");

    private static final Map<LivingEntity, Long> HAMSTRUNG = new WeakHashMap<>();
    private static final Map<ThrownTool, LivingEntity> SNATCHERS = new WeakHashMap<>();
    private static final Map<AbstractArrow, Long> WAITING = new WeakHashMap<>();
    private static final List<Dome> DOMES = new ArrayList<>();
    private static final Map<LivingEntity, Hold> UNDER = new WeakHashMap<>();
    private static final Map<LivingEntity, Hold> PRIED = new WeakHashMap<>();
    private static final Map<LivingEntity, Swing> SWUNG = new WeakHashMap<>();

    private record Dome(ServerLevel level, Vec3 at, LivingEntity owner, long until) {}

    /** Who set a hold on a foe, and until when. */
    private record Hold(LivingEntity by, long until) {}

    private record Swing(LivingEntity into, LivingEntity by, long until) {}

    private Act9Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onIncoming);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Act9Verbs::onLevelTick);
    }

    /** Selenarch's Horn: a blow on a foe near a ledge throws it over. */
    static final class LedgeThrow extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!target.isAlive() || Act8Verbs.boss(target)) return;
            Vec3 over = ledge(target, attacker);
            if (over == null) return;
            double held = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            target.setDeltaMovement(over.scale(0.9 * Math.max(0.2, held)).add(0, 0.35, 0));
            target.hurtMarked = true;
        }
    }

    /**
     * The way over the nearest ledge within {@link #LEDGE_REACH} blocks of {@code foe}, a drop of {@link #LEDGE_DROP} or
     * more, the one most away from {@code by} first; or null.
     */
    static Vec3 ledge(LivingEntity foe, LivingEntity by) {
        Level level = foe.level();
        BlockPos feet = foe.blockPosition();
        Vec3 away = foe.position().subtract(by.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize();
        Vec3 best = null;
        double bestScore = -Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            for (int step = 1; step <= LEDGE_REACH; step++) {
                BlockPos at = BlockPos.containing(feet.getX() + 0.5 + dir.x * step, feet.getY(), feet.getZ() + 0.5 + dir.z * step);
                if (!open(level, at)) break;
                if (!drop(level, at)) continue;
                double score = dir.dot(away) - step;
                if (score > bestScore) {
                    bestScore = score;
                    best = dir;
                }
                break;
            }
        }
        return best;
    }

    private static boolean open(Level level, BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    /** Whether there's nothing to stand on for {@link #LEDGE_DROP} blocks below {@code at}. */
    private static boolean drop(Level level, BlockPos at) {
        for (int d = 1; d <= LEDGE_DROP; d++) {
            if (!open(level, at.below(d))) return false;
        }
        return true;
    }

    /** Overreach Cleaver: a hit at the very end of its reach hamstrings the foe. */
    static final class Hamstring extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            AttributeInstance reachAttr = attacker.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            double reach = reachAttr == null ? 3.0 : reachAttr.getValue();
            double far = Math.sqrt(target.getBoundingBox().distanceToSqr(attacker.getEyePosition()));
            if (target.isAlive() && far >= reach - REACH_SLACK) hamstring(target);
        }
    }

    /** {@code foe} can't jump or step up for {@link #HAMSTRING_TICKS}; whether it could be. */
    static boolean hamstring(LivingEntity foe) {
        boolean any = false;
        for (AttributeInstance a : new AttributeInstance[]{foe.getAttribute(Attributes.JUMP_STRENGTH), foe.getAttribute(Attributes.STEP_HEIGHT)}) {
            if (a == null) continue;
            a.addOrUpdateTransientModifier(new AttributeModifier(HAMSTRING_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            any = true;
        }
        if (any) HAMSTRUNG.put(foe, foe.level().getGameTime() + HAMSTRING_TICKS);
        return any;
    }

    /** Shadow Reap: a hit on a foe in your shadow reaps every foe in your shadow. */
    static final class ShadowReap extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!inShadow(attacker, target)) return;
            DamageSource src = attacker instanceof Player p ? attacker.damageSources().playerAttack(p) : attacker.damageSources().mobAttack(attacker);
            for (LivingEntity l : attacker.level().getEntitiesOfClass(LivingEntity.class, attacker.getBoundingBox().inflate(SHADOW_REACH),
                    l -> l != target && ArtefactVerbs.foe(l, attacker) && inShadow(attacker, l))) {
                l.hurt(src, dealt);
            }
            if (attacker.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY(0.5), target.getZ(), 8, 0.4, 0.3, 0.4, 0.02);
            }
        }
    }

    /** Where the sun over {@code at} stands (#1689), as a unit vector from you to it (by day: east is +x, west -x). */
    static Vec3 sun(Level level, BlockPos at) {
        double a = LocalSky.timeOfDayOver(level, at) * Math.PI * 2;
        return new Vec3(-Math.sin(a), Math.cos(a), 0);
    }

    /**
     * Whether {@code l} stands in {@code caster}'s shadow: by day, under open sky, within {@link #SHADOW_REACH} on the side
     * away from the sun (with the sun high, within {@link #SHADOW_NOON}).
     */
    static boolean inShadow(LivingEntity caster, LivingEntity l) {
        Level level = caster.level();
        if (!LocalSky.dayAt(level, caster.blockPosition()) || !level.canSeeSky(caster.blockPosition().above())) return false;
        Vec3 to = l.position().subtract(caster.position()).multiply(1, 0, 1);
        double d = to.length();
        Vec3 s = sun(level, caster.blockPosition());
        if (Math.abs(s.x) < 0.25) return d <= SHADOW_NOON;
        return d <= SHADOW_REACH && d > 1.0E-3 && to.scale(1 / d).dot(new Vec3(-Math.signum(s.x), 0, 0)) > 0.5;
    }

    /** Ring-Plate Lash: a crack pries the foe's plates open for your summons. */
    static final class Pry extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isAlive()) pry(target, attacker);
        }
    }

    static void pry(LivingEntity foe, LivingEntity by) {
        PRIED.put(foe, new Hold(by, foe.level().getGameTime() + PRY_TICKS));
    }

    /** Whether {@code by}'s summons strike past {@code foe}'s armour now. */
    static boolean pried(LivingEntity foe, LivingEntity by) {
        Hold h = PRIED.get(foe);
        return h != null && h.by() == by && h.until() > foe.level().getGameTime();
    }

    /** Ring-Plate Lash: a summon's blow on a pried foe goes past its armour. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (PRIED.isEmpty() || !(e.getSource().getEntity() instanceof Mob m)) return;
        LivingEntity master = Act8Verbs.master(m);
        if (master != null && pried(e.getEntity(), master)) e.addReductionModifier(DamageContainer.Reduction.ARMOR, (c, r) -> 0.0F);
    }

    /** Harrier's bolt runs down a fleeing foe. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        LivingEntity target = e.getEntity();
        DamageSource src = e.getSource();
        if (target.level().isClientSide || e.getNewDamage() <= 0 || !ArtefactVerbs.stamped(src.getDirectEntity(), RUN_DOWN)
                || !(src.getEntity() instanceof LivingEntity by)) return;
        if (target.isAlive() && fleeing(target, by.position())) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RUN_DOWN_TICKS, ArtefactVerbs.STUN_SLOW), by);
        }
    }

    /** Whether {@code foe} moved away from {@code from} in its last step. */
    static boolean fleeing(LivingEntity foe, Vec3 from) {
        Vec3 step = new Vec3(foe.getX() - foe.xo, 0, foe.getZ() - foe.zo);
        Vec3 away = foe.position().subtract(from).multiply(1, 0, 1);
        return step.lengthSqr() > 1.0E-3 && away.lengthSqr() > 1.0E-4 && step.normalize().dot(away.normalize()) > 0.5;
    }

    /** Hook Chakram's throws start snatching. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() && !e.getLevel().isClientSide() && e.getEntity() instanceof ThrownTool ring
                && ArtefactVerbs.has(ring.getDisplayTool(), SNATCH) && ring.getOwner() instanceof LivingEntity owner) {
            SNATCHERS.put(ring, owner);
        }
    }

    /** Hanging Bow's missed arrows wait; Gleam Wand's bolts mend allies. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level)) return;
        if (pr instanceof AbstractArrow arrow && e.getRayTraceResult() instanceof BlockHitResult && ArtefactVerbs.stamped(arrow, WAITING_ARROW)) {
            WAITING.put(arrow, level.getGameTime() + WAIT_TICKS);
        }
        if (ArtefactVerbs.stamped(pr, GLEAM_MEND) && pr.getOwner() instanceof Player p && e.getRayTraceResult() instanceof EntityHitResult eh
                && eh.getEntity() instanceof LivingEntity ally && ally != p && Act8Verbs.ally(ally, p)) {
            e.setCanceled(true);
            mend(ally);
            pr.discard();
        }
    }

    /** Gleam Wand: heals {@code ally} by {@link #GLEAM_HEAL}. */
    static void mend(LivingEntity ally) {
        ally.heal(GLEAM_HEAL);
        if (ally.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.GLOW, ally.getX(), ally.getY(0.6), ally.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        }
    }

    /** Regolith Staff raises its dome; Tidal Staff's undertow takes foes in water. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = (ServerLevel) p.level();
        if (ArtefactVerbs.has(e.getItem(), REGOLITH_DOME)) {
            DOMES.add(new Dome(level, p.position(), p, level.getGameTime() + DOME_TICKS));
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.6F);
        }
        if (ArtefactVerbs.has(e.getItem(), UNDERTOW)) undertow(p);
    }

    /** Tidal Staff: every foe within reach that stands in water or rain and can't breathe water is dragged under; how many. */
    static int undertow(LivingEntity p) {
        long until = p.level().getGameTime() + UNDERTOW_TICKS;
        int n = 0;
        for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(UNDERTOW_RANGE),
                l -> ArtefactVerbs.foe(l, p) && l.isInWaterOrRain() && !l.canBreatheUnderwater())) {
            UNDER.put(l, new Hold(p, until));
            n++;
        }
        if (n > 0) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.0F, 0.6F);
        return n;
    }

    /** Crane Horn swings a foe. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        if (!ArtefactVerbs.has(stack, CRANE_SWING) || p.getCooldowns().isOnCooldown(stack.getItem())) return;
        LivingEntity foe = ArtefactVerbs.faced(p, CRANE_RANGE);
        if (foe != null) swing(foe, p);
    }

    /** Crane Horn: hooks {@code foe} and flings it at the nearest other foe within {@link #SWING_RANGE}; whom it flung it at. */
    static LivingEntity swing(LivingEntity foe, LivingEntity by) {
        if (Act8Verbs.boss(foe)) return null;
        LivingEntity into = Act2Verbs.nearest(foe, by, SWING_RANGE);
        if (into == null) return null;
        Vec3 to = into.position().subtract(foe.position());
        foe.setDeltaMovement(to.normalize().scale(Math.min(1.6, 0.4 + to.length() * 0.15)).add(0, 0.45, 0));
        foe.hurtMarked = true;
        SWUNG.put(foe, new Swing(into, by, foe.level().getGameTime() + SWING_TICKS));
        foe.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
        return into;
    }

    /** Moonwake Lute: under the night sky, your summons leap at what they fight. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0 || !ArtefactVerbs.using(p, MOON_LEAP)
                || !p.level().isNight() || !p.level().canSeeSky(p.blockPosition().above())) return;
        for (Mob m : ArtefactVerbs.summons(p, MOON_RANGE)) leap(m);
    }

    /** {@code m} leaps at its target if it stands on the ground between {@link #LEAP_NEAR} and {@link #LEAP_FAR} off; whether it did. */
    static boolean leap(Mob m) {
        LivingEntity t = m.getTarget();
        if (t == null || !t.isAlive() || !m.onGround()) return false;
        Vec3 to = t.position().subtract(m.position());
        double d = to.horizontalDistance();
        if (d < LEAP_NEAR || d > LEAP_FAR) return false;
        Vec3 flat = to.multiply(1, 0, 1).normalize();
        m.setDeltaMovement(flat.scale(0.3 + d * 0.09).add(0, 0.55 + Mth.clamp(to.y, 0, 3) * 0.08, 0));
        m.hurtMarked = true;
        return true;
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        snatch(level);
        swings(level, now);
        if (now % 5 == 0) {
            waiting(level, now);
            undertows(level, now);
        }
        if (now % 10 == 0) domes(level, now);
        if (now % 20 != 0) return;
        Iterator<Map.Entry<LivingEntity, Long>> it = HAMSTRUNG.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Long> h = it.next();
            LivingEntity foe = h.getKey();
            if (foe.level() != level || h.getValue() > now && foe.isAlive()) continue;
            it.remove();
            for (AttributeInstance a : new AttributeInstance[]{foe.getAttribute(Attributes.JUMP_STRENGTH), foe.getAttribute(Attributes.STEP_HEIGHT)}) {
                if (a != null) a.removeModifier(HAMSTRING_ID);
            }
        }
    }

    /** Hook Chakram: a thrown ring takes foes' shots out of the air as it passes. */
    private static void snatch(ServerLevel level) {
        if (SNATCHERS.isEmpty()) return;
        Iterator<Map.Entry<ThrownTool, LivingEntity>> it = SNATCHERS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ThrownTool, LivingEntity> s = it.next();
            ThrownTool ring = s.getKey();
            if (ring.isRemoved()) {
                it.remove();
                continue;
            }
            if (ring.level() != level) continue;
            LivingEntity owner = s.getValue();
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, ring.getBoundingBox().inflate(SNATCH_REACH),
                    pr -> pr != ring && snatchable(pr, owner))) {
                level.sendParticles(ParticleTypes.CRIT, shot.getX(), shot.getY(), shot.getZ(), 4, 0.1, 0.1, 0.1, 0.1);
                shot.discard();
            }
        }
    }

    /** Whether the Hook Chakram of {@code owner} takes {@code pr}: a shot in flight that isn't theirs or an ally's. */
    static boolean snatchable(Projectile pr, LivingEntity owner) {
        Entity from = pr.getOwner();
        return pr.getDeltaMovement().lengthSqr() > 0.04 && !(from != null && Act8Verbs.ally(from, owner));
    }

    /** Hanging Bow: a waiting arrow strikes the first foe of its owner's that comes near it. */
    private static void waiting(ServerLevel level, long now) {
        if (WAITING.isEmpty()) return;
        Iterator<Map.Entry<AbstractArrow, Long>> it = WAITING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AbstractArrow, Long> w = it.next();
            AbstractArrow arrow = w.getKey();
            if (arrow.level() != level) continue;
            if (arrow.isRemoved() || w.getValue() <= now || !(arrow.getOwner() instanceof LivingEntity owner)) {
                it.remove();
                continue;
            }
            List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, arrow.getBoundingBox().inflate(WAIT_REACH),
                    l -> ArtefactVerbs.foe(l, owner));
            if (near.isEmpty()) continue;
            it.remove();
            LivingEntity foe = near.get(0);
            foe.hurt(level.damageSources().arrow(arrow, owner), WAIT_DAMAGE);
            level.sendParticles(ParticleTypes.CRIT, arrow.getX(), arrow.getY(), arrow.getZ(), 8, 0.2, 0.2, 0.2, 0.2);
            arrow.discard();
        }
    }

    /** Tidal Staff: foes under the undertow are held down and drown. */
    private static void undertows(ServerLevel level, long now) {
        Iterator<Map.Entry<LivingEntity, Hold>> it = UNDER.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Hold> u = it.next();
            LivingEntity foe = u.getKey();
            if (foe.level() != level) continue;
            if (!foe.isAlive() || u.getValue().until() <= now) {
                it.remove();
                continue;
            }
            Vec3 v = foe.getDeltaMovement();
            foe.setDeltaMovement(v.x * 0.5, Math.min(v.y, -0.3), v.z * 0.5);
            foe.hurtMarked = true;
            if (now % 20 == 0) {
                foe.hurt(level.damageSources().drown(), UNDERTOW_DAMAGE);
                level.sendParticles(ParticleTypes.BUBBLE, foe.getX(), foe.getY(0.8), foe.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            }
        }
    }

    /** Crane Horn: a swung foe that reaches its mark crashes into it, and both take the blow. */
    private static void swings(ServerLevel level, long now) {
        if (SWUNG.isEmpty()) return;
        Iterator<Map.Entry<LivingEntity, Swing>> it = SWUNG.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Swing> s = it.next();
            LivingEntity foe = s.getKey();
            if (foe.level() != level) continue;
            Swing sw = s.getValue();
            if (!foe.isAlive() || sw.until() <= now) {
                it.remove();
                continue;
            }
            if (!foe.getBoundingBox().inflate(0.5).intersects(sw.into().getBoundingBox())) continue;
            it.remove();
            DamageSource src = level.damageSources().indirectMagic(sw.by(), sw.by());
            foe.hurt(src, SWING_DAMAGE);
            sw.into().invulnerableTime = 0;
            sw.into().hurt(src, SWING_DAMAGE);
            level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
    }

    /** Regolith Staff: you and your allies in a dome jump high and fall slowly. */
    private static void domes(ServerLevel level, long now) {
        Iterator<Dome> it = DOMES.iterator();
        while (it.hasNext()) {
            Dome d = it.next();
            if (d.level() != level) continue;
            if (d.until() <= now) {
                it.remove();
                continue;
            }
            level.sendParticles(ParticleTypes.WHITE_ASH, d.at().x, d.at().y + 1, d.at().z, 12, DOME_RANGE / 2, 1.5, DOME_RANGE / 2, 0);
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(d.at(), d.at()).inflate(DOME_RANGE),
                    l -> Act8Verbs.ally(l, d.owner()) && l.position().distanceTo(d.at()) <= DOME_RANGE)) {
                l.addEffect(new MobEffectInstance(MobEffects.JUMP, 30, 1, false, false), d.owner());
                l.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false), d.owner());
            }
        }
    }
}
