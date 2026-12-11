package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 7 Artefacts' verbs (the Wither, #2586): tithes, souls, skulls and ash. */
final class Act7Verbs {
    /** Tithe Blade: the share of the foe's health left that each hit takes, and the most it takes. */
    static final float TITHE_SHARE = 0.1F, TITHE_MOST = 10.0F;
    /** Soulhew: absorption levels a kill adds (Absorption I is 2 hearts), the most, and how long it lasts. */
    static final int SOUL_MOST = 2, SOUL_TICKS = 600;
    /** Yoke Mace: how far apart two foes may be yoked, and for how long. */
    static final double YOKE_RANGE = 16.0;
    static final int YOKE_TICKS = 200;
    /** Three-Skull Crossbow: how far a kill's skull flies, what it does, and its wither. */
    static final double SKULL_RANGE = 16.0;
    static final float SKULL_DAMAGE = 6.0F;
    static final int SKULL_WITHER = 100;
    /** Ashen Sling: how long an ash mark holds its foe (#2599 1b: a foe that teleports is pulled back onto the mark). */
    static final int ASH_TICKS = 200;
    /** Caged-Star Knives: the most that hang, how long, how far they are sent, and how fast. */
    static final int MOST_HANGING = 8, HANG_TICKS = 1200;
    static final double SEND_RANGE = 24.0, SEND_SPEED = 2.0;
    /** Soulfire Staff: how far ahead the wall stands, its half-width, height, how long it lasts and what it does. */
    static final double WALL_AHEAD = 3.0, WALL_HALF = 2.5, WALL_HEIGHT = 3.0;
    static final int WALL_TICKS = 200, WALL_BURN = 3;
    /** Skull Lash: how long the skull circles, how far it spits, and what each spit does. */
    static final int SKULL_TICKS = 400, SPIT_WITHER = 60;
    static final double SPIT_RANGE = 10.0;
    static final float SPIT_DAMAGE = 3.0F;
    /** Bone Horn: how far back and how far round it raises the dead, how many, and how long they fight. */
    static final int BONE_MEMORY = 1200, MOST_BONES = 4, BONE_TICKS = 400;
    static final double BONE_RANGE = 16.0;
    /** Tithe-Bell Lute: how far its tithe reaches your summons, and what each kill pays you. */
    static final double BELL_RANGE = 32.0;
    static final float BELL_HEAL = 2.0F;

    static final ModifierId TITHE = ArtefactVerbs.verb("tithe", Tithe::new);
    static final ModifierId SOUL_WARD = ArtefactVerbs.verb("soul_ward", SoulWard::new);
    static final ModifierId YOKE = ArtefactVerbs.verb("yoke", YokeVerb::new);
    static final ModifierId SKULL_SHOT = ArtefactVerbs.marker("skull_shot");
    static final ModifierId ASH_BOUND = ArtefactVerbs.marker("ash_bound");
    static final ModifierId CAGED_STAR = ArtefactVerbs.marker("caged_star");
    static final ModifierId BRAND = ArtefactVerbs.marker("brand");
    static final ModifierId TITHE_WARD = ArtefactVerbs.marker("tithe_ward");
    static final ModifierId SOULFIRE_WALL = ArtefactVerbs.marker("soulfire_wall");
    static final ModifierId SKULL_FAMILIAR = ArtefactVerbs.verb("skull_familiar", SkullFamiliar::new);
    static final ModifierId BONE_CALL = ArtefactVerbs.marker("bone_call");
    static final ModifierId TITHE_BELL = ArtefactVerbs.marker("tithe_bell");

    private static final Map<LivingEntity, LivingEntity> LAST_STRUCK = new WeakHashMap<>();
    private static final Map<LivingEntity, Yoke> YOKES = new WeakHashMap<>();
    private static final Map<LivingEntity, Ash> ASHEN = new WeakHashMap<>();
    private static final Map<ThrownTool, Long> HANGING = new WeakHashMap<>();
    private static final List<Wall> WALLS = new ArrayList<>();
    private static final Map<LivingEntity, Long> SKULLS = new WeakHashMap<>();
    private static final Map<ServerLevel, List<Grave>> GRAVES = new WeakHashMap<>();
    private static boolean yoking;

    private record Yoke(LivingEntity partner, long until) {}

    private record Wall(ServerLevel level, Vec3 at, Vec3 normal, LivingEntity owner, long until) {}

    private record Grave(Vec3 at, long when) {}
    /** Ashen Sling: where the shot struck its foe, and until when the mark holds. */
    private record Ash(Vec3 mark, long until) {}

    private Act7Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onTeleport);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onChorus);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onInteract);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onDeath);
        NeoForge.EVENT_BUS.addListener(Act7Verbs::onLevelTick);
    }

    /** Tithe Blade: each hit also takes a tenth of the health the foe has left. */
    static final class Tithe extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            float tithe = tithe(target);
            if (tithe <= 0) return;
            target.invulnerableTime = 0;
            target.hurt(attacker.damageSources().indirectMagic(attacker, attacker), tithe);
        }
    }

    /** What the Tithe Blade takes from {@code foe}: {@link #TITHE_SHARE} of its health left, at most {@link #TITHE_MOST}. */
    static float tithe(LivingEntity foe) {
        return foe.isAlive() ? Math.min(TITHE_MOST, foe.getHealth() * TITHE_SHARE) : 0;
    }

    /** Soulhew: a kill wraps you in its soul. */
    static final class SoulWard extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isDeadOrDying()) ward(attacker);
        }
    }

    /** Raises {@code who}'s soul ward a level, to at most {@link #SOUL_MOST}, and fills it; the level now. */
    static int ward(LivingEntity who) {
        MobEffectInstance had = who.getEffect(MobEffects.ABSORPTION);
        int level = had == null ? 0 : Math.min(SOUL_MOST, had.getAmplifier() + 1);
        if (had != null) who.removeEffect(MobEffects.ABSORPTION);
        who.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, SOUL_TICKS, level), who);
        who.level().playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return level;
    }

    /** Yoke Mace: a hit yokes the foe to the last foe you struck. */
    static final class YokeVerb extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!ArtefactVerbs.foe(target, attacker)) return;
            LivingEntity last = LAST_STRUCK.put(attacker, target);
            if (last != null && last != target) yoke(last, target);
        }
    }

    /** Yokes {@code a} and {@code b} for {@link #YOKE_TICKS}, if both live near each other; whether it did. */
    static boolean yoke(LivingEntity a, LivingEntity b) {
        if (!a.isAlive() || !b.isAlive() || a.level() != b.level() || a.distanceToSqr(b) > YOKE_RANGE * YOKE_RANGE) return false;
        long until = a.level().getGameTime() + YOKE_TICKS;
        YOKES.put(a, new Yoke(b, until));
        YOKES.put(b, new Yoke(a, until));
        return true;
    }

    /** Skull Lash: a crack raises a skull that circles you and spits at foes. */
    static final class SkullFamiliar extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            SKULLS.put(attacker, attacker.level().getGameTime() + SKULL_TICKS);
        }
    }

    /** Yoked harm passes on; a Three-Skull kill looses a skull; an Ashen shot marks; Brand Staff brands. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        LivingEntity target = e.getEntity();
        DamageSource src = e.getSource();
        if (!(target.level() instanceof ServerLevel level) || e.getNewDamage() <= 0) return;
        Yoke y = YOKES.get(target);
        if (!yoking && y != null && y.until() > level.getGameTime() && y.partner().isAlive()) {
            yoking = true;
            try {
                y.partner().invulnerableTime = 0;
                y.partner().hurt(src, e.getNewDamage());
            } finally {
                yoking = false;
            }
        }
        if (src.getDirectEntity() == null) return;
        LivingEntity by = src.getEntity() instanceof LivingEntity l ? l : null;
        if (by != null && target.isDeadOrDying() && ArtefactVerbs.stamped(src.getDirectEntity(), SKULL_SHOT)) skull(level, target, by);
        if (ArtefactVerbs.stamped(src.getDirectEntity(), ASH_BOUND)) {
            ASHEN.put(target, new Ash(target.position(), level.getGameTime() + ASH_TICKS));
            level.sendParticles(ParticleTypes.ASH, target.getX(), target.getY(0.5), target.getZ(), 20, 0.3, 0.5, 0.3, 0);
        }
        if (by instanceof ServerPlayer p && ArtefactVerbs.spellHit(src, p, BRAND)) brand(p, target);
    }

    /** Three-Skull Crossbow: a skull flies from {@code dead} at the nearest other foe and withers it; whom it struck. */
    static LivingEntity skull(ServerLevel level, LivingEntity dead, LivingEntity by) {
        LivingEntity next = Act2Verbs.nearest(dead, by, SKULL_RANGE);
        if (next == null) return null;
        Vec3 a = dead.getBoundingBox().getCenter(), b = next.getBoundingBox().getCenter();
        for (int k = 1; k < 6; k++) {
            Vec3 at = a.lerp(b, k / 6.0);
            level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
        }
        next.hurt(by.damageSources().indirectMagic(by, by), SKULL_DAMAGE);
        next.addEffect(new MobEffectInstance(MobEffects.WITHER, SKULL_WITHER, 0), by);
        level.playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.6F, 1.2F);
        return next;
    }

    /** Brand Staff: moves one harmful effect from {@code from} onto {@code to}; whether there was one. */
    static boolean brand(LivingEntity from, LivingEntity to) {
        for (MobEffectInstance fx : new ArrayList<>(from.getActiveEffects())) {
            if (fx.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) continue;
            to.addEffect(new MobEffectInstance(fx.getEffect(), fx.getDuration(), fx.getAmplifier()), from);
            from.removeEffect(fx.getEffect());
            return true;
        }
        return false;
    }

    /** The ash mark that holds {@code who} now, or null: where an Ashen Sling shot struck it, for 10 seconds. */
    static Vec3 ashMark(LivingEntity who) {
        Ash a = ASHEN.get(who);
        return a != null && a.until() > who.level().getGameTime() ? a.mark() : null;
    }

    /** Ashen Sling anchors, it doesn't forbid: a marked foe's teleport lands it back on its ash mark. */
    private static void anchor(EntityTeleportEvent e, LivingEntity who) {
        Vec3 mark = ashMark(who);
        if (mark == null) return;
        e.setTargetX(mark.x);
        e.setTargetY(mark.y);
        e.setTargetZ(mark.z);
        if (who.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ASH, mark.x, mark.y + 0.5, mark.z, 30, 0.3, 0.6, 0.3, 0);
        }
    }

    private static void onTeleport(EntityTeleportEvent.EnderEntity e) {
        anchor(e, e.getEntityLiving());
    }

    private static void onChorus(EntityTeleportEvent.ChorusFruit e) {
        anchor(e, e.getEntityLiving());
    }

    /** Caged-Star Knives: a knife that strikes a block stops and hangs there. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof ThrownTool knife) || knife.level().isClientSide
                || !(e.getRayTraceResult() instanceof BlockHitResult) || !ArtefactVerbs.has(knife.getDisplayTool(), CAGED_STAR)
                || !(knife.getOwner() instanceof Player owner) || hanging(owner).size() >= MOST_HANGING) return;
        e.setCanceled(true);
        knife.setDeltaMovement(Vec3.ZERO);
        knife.setNoGravity(true);
        HANGING.put(knife, knife.level().getGameTime() + HANG_TICKS);
    }

    /** {@code owner}'s hanging knives, in this level. */
    static List<ThrownTool> hanging(Player owner) {
        List<ThrownTool> out = new ArrayList<>();
        for (ThrownTool k : HANGING.keySet()) {
            if (!k.isRemoved() && k.getOwner() == owner && k.level() == owner.level()) out.add(k);
        }
        return out;
    }

    /** Caged-Star Knives are sent; Bone Horn raises the dead. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        if (p.isShiftKeyDown() && ArtefactVerbs.has(stack, CAGED_STAR)) {
            if (send(p) > 0) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        } else if (ArtefactVerbs.has(stack, BONE_CALL) && !p.getCooldowns().isOnCooldown(stack.getItem())) {
            raise(p);
        }
    }

    /** Sends every knife of {@code p}'s hanging within reach at the foe they face; how many. */
    static int send(Player p) {
        LivingEntity foe = ArtefactVerbs.faced(p, SEND_RANGE);
        if (foe == null) return 0;
        int n = 0;
        for (ThrownTool k : hanging(p)) {
            if (k.distanceTo(p) > SEND_RANGE * 2) continue;
            HANGING.remove(k);
            k.setNoGravity(false);
            k.setDeltaMovement(foe.getBoundingBox().getCenter().subtract(k.position()).normalize().scale(SEND_SPEED));
            k.hasImpulse = true;
            n++;
        }
        if (n > 0) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 1.6F);
        return n;
    }

    /** Bone Horn: a skeleton rises where each of the last minute's dead fell near {@code p}, up to four; how many. */
    static int raise(Player p) {
        if (!(p.level() instanceof ServerLevel level)) return 0;
        List<Grave> graves = GRAVES.get(level);
        if (graves == null) return 0;
        long now = level.getGameTime();
        int n = 0;
        Iterator<Grave> it = graves.iterator();
        while (it.hasNext() && n < MOST_BONES) {
            Grave g = it.next();
            if (now - g.when() > BONE_MEMORY || g.at().distanceTo(p.position()) > BONE_RANGE) continue;
            Skeleton sk = EntityType.SKELETON.create(level);
            if (sk == null) continue;
            it.remove();
            sk.moveTo(g.at().x, g.at().y, g.at().z, p.getRandom().nextFloat() * 360, 0);
            Brought.add(sk, p, BONE_TICKS);
            level.addFreshEntity(sk);
            LivingEntity foe = Act2Verbs.nearest(sk, p, BONE_RANGE);
            if (foe != null) sk.setTarget(foe);
            level.sendParticles(ParticleTypes.SOUL, g.at().x, g.at().y + 0.5, g.at().z, 6, 0.3, 0.3, 0.3, 0.02);
            n++;
        }
        if (n > 0) level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SKELETON_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.6F);
        return n;
    }

    /** Tithe-Ward Wand: used on an ally, it takes their harmful effects onto you. */
    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        Player p = e.getEntity();
        if (p.level().isClientSide || !ArtefactVerbs.has(e.getItemStack(), TITHE_WARD) || !(e.getTarget() instanceof LivingEntity ally)
                || !(ally instanceof Player || ArtefactVerbs.ownerOf(ally) == p)) return;
        int n = 0;
        while (brand(ally, p)) n++;
        if (n > 0) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Soulfire Staff: a cast raises its wall. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ArtefactVerbs.has(e.getItem(), SOULFIRE_WALL)) return;
        Vec3 normal = p.getLookAngle().multiply(1, 0, 1);
        if (normal.lengthSqr() < 1.0E-4) return;
        normal = normal.normalize();
        ServerLevel level = (ServerLevel) p.level();
        WALLS.add(new Wall(level, p.position().add(normal.scale(WALL_AHEAD)), normal, p, level.getGameTime() + WALL_TICKS));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    /** The dead are remembered for the Bone Horn; Tithe-Bell Lute: a summon's kill pays you. */
    private static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !(dead instanceof Mob m)) return;
        if (Brought.owner(m) == null && ArtefactVerbs.ownerOf(m) == null) {
            List<Grave> graves = GRAVES.computeIfAbsent(level, k -> new ArrayList<>());
            graves.removeIf(g -> level.getGameTime() - g.when() > BONE_MEMORY);
            if (graves.size() < 64) graves.add(new Grave(dead.position(), level.getGameTime()));
        }
        if (e.getSource().getEntity() instanceof Mob killer && ArtefactVerbs.ownerOf(killer) instanceof Player owner
                && ArtefactVerbs.using(owner, TITHE_BELL) && owner.distanceToSqr(killer) <= BELL_RANGE * BELL_RANGE) {
            owner.heal(BELL_HEAL);
            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.6F, 1.4F);
        }
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now % 2 == 0) walls(level, now);
        if (now % 20 != 0) return;
        skulls(level, now);
        Iterator<Map.Entry<ThrownTool, Long>> it = HANGING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ThrownTool, Long> h = it.next();
            ThrownTool k = h.getKey();
            if (k.level() != level) continue;
            if (k.isRemoved() || h.getValue() <= now) {
                it.remove();
                if (!k.isRemoved()) k.setNoGravity(false);
            }
        }
    }

    /** Soulfire walls throw back and burn foes that touch them; allies pass. */
    private static void walls(ServerLevel level, long now) {
        Iterator<Wall> it = WALLS.iterator();
        while (it.hasNext()) {
            Wall w = it.next();
            if (w.level() != level) continue;
            if (w.until() <= now) {
                it.remove();
                continue;
            }
            Vec3 side = new Vec3(-w.normal().z, 0, w.normal().x);
            if (now % 4 == 0) {
                for (double s = -WALL_HALF; s <= WALL_HALF; s += 1.0) {
                    Vec3 at = w.at().add(side.scale(s));
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.2, at.z, 3, 0.1, WALL_HEIGHT / 3, 0.1, 0.01);
                }
            }
            AABB box = new AABB(w.at(), w.at()).inflate(WALL_HALF + 1, WALL_HEIGHT, WALL_HALF + 1);
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, box, l -> ArtefactVerbs.foe(l, w.owner()))) {
                Vec3 to = l.position().subtract(w.at());
                double across = to.dot(w.normal());
                if (Math.abs(across) > 0.8 || Math.abs(to.dot(side)) > WALL_HALF || to.y < -1 || to.y > WALL_HEIGHT) continue;
                double away = across >= 0 ? 1 : -1;
                l.setDeltaMovement(w.normal().scale(0.6 * away).add(0, 0.2, 0));
                l.hurtMarked = true;
                l.igniteForSeconds(WALL_BURN);
            }
        }
    }

    /** Skull Lash: each skull circles its owner and spits at the nearest foe. */
    private static void skulls(ServerLevel level, long now) {
        Iterator<Map.Entry<LivingEntity, Long>> it = SKULLS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Long> s = it.next();
            LivingEntity owner = s.getKey();
            if (owner.level() != level) continue;
            if (s.getValue() <= now || !owner.isAlive()) {
                it.remove();
                continue;
            }
            double a = now / 20.0;
            Vec3 at = owner.position().add(Math.cos(a) * 1.5, owner.getBbHeight() + 0.5, Math.sin(a) * 1.5);
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0);
            LivingEntity foe = null;
            double bestD = SPIT_RANGE * SPIT_RANGE;
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SPIT_RANGE),
                    l -> ArtefactVerbs.foe(l, owner) && owner.hasLineOfSight(l))) {
                double d = l.position().distanceToSqr(at);
                if (d < bestD) {
                    bestD = d;
                    foe = l;
                }
            }
            if (foe == null) continue;
            foe.hurt(owner.damageSources().indirectMagic(owner, owner), SPIT_DAMAGE);
            foe.addEffect(new MobEffectInstance(MobEffects.WITHER, SPIT_WITHER, 0), owner);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
    }
}
