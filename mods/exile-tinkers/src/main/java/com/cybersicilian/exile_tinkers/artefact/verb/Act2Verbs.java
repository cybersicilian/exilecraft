package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 2 Artefacts' verbs (the Splinter Matriarch and the Thrummother, #2585): webs, crystal and the hive. */
final class Act2Verbs {
    /** Splinterhew: how far a chipped shard flies, and what it does. */
    static final double SHARD_RANGE = 8.0;
    static final float SHARD_DAMAGE = 4.0F;
    /** Strand-Spinner: how far a tied foe may stray from where it was hit, and for how long. */
    static final double TETHER_SLACK = 2.0;
    static final int TETHER_TICKS = 100;
    /** Combshot Sling: how long the honey holds. */
    static final int HONEY_TICKS = 40;
    /** Eye-Shard Knives: the damage a knife in the back does, times the usual. */
    static final float BACKSTAB = 2.0F;
    /** Seer's Wand: how far round its hit foes are shown, and how long. */
    static final double SEE_RANGE = 8.0;
    static final int SEE_TICKS = 200;
    /** Splinter Prism: how many more foes the split reaches, how far, and at what share of the damage. */
    static final int SPLITS = 2;
    static final double SPLIT_RANGE = 6.0;
    static final float SPLIT_SHARE = 0.5F;
    /** Queen's Wand: how often it heals, how far, how much per bee, and at most how many bees count. */
    static final int FAVOUR_EVERY = 40, MOST_BEES = 3;
    static final double FAVOUR_RANGE = 8.0;
    static final float PER_BEE = 1.0F;
    /** Brood Lash: how long a hatchling fights, and how soon the lash hatches another. */
    static final int BROOD_TICKS = 600, BROOD_REST = 100;
    /** Drone Horn: how many bees, how far it sends them, and how long they stay. */
    static final int SWARM = 3, SWARM_TICKS = 400;
    static final double SWARM_RANGE = 24.0;
    /** Silkstring Lute: how far from you a summon is caught, and the health it keeps. */
    static final double SILK_RANGE = 32.0;
    static final float SILK_HEALTH = 2.0F;

    static final ModifierId STRANDCUT = ArtefactVerbs.verb("strandcut", Strandcut::new);
    static final ModifierId REAPING = ArtefactVerbs.verb("reaping", Reaping::new);
    static final ModifierId SPLINTER_CHIP = ArtefactVerbs.verb("splinter_chip", SplinterChip::new);
    static final ModifierId TETHER = ArtefactVerbs.marker("tether");
    static final ModifierId HONEYSHOT = ArtefactVerbs.marker("honeyshot");
    static final ModifierId BACKSTAB_VERB = ArtefactVerbs.marker("backstab");
    static final ModifierId SEEING = ArtefactVerbs.marker("seeing");
    static final ModifierId PRISM = ArtefactVerbs.marker("prism");
    static final ModifierId QUEENS_FAVOUR = ArtefactVerbs.marker("queens_favour");
    static final ModifierId BROOD = ArtefactVerbs.verb("brood", Brood::new);
    static final ModifierId SWARM_CALL = ArtefactVerbs.marker("swarm_call");
    static final ModifierId SILKSTRING = ArtefactVerbs.marker("silkstring");

    private static final Map<LivingEntity, Tie> TETHERS = new WeakHashMap<>();
    private static final Map<Mob, Hatch> HATCHED = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> BROOD_NEXT = new WeakHashMap<>();
    private static final Map<Entity, Boolean> SPLIT = new WeakHashMap<>();
    private static boolean splitting;

    private record Tie(Vec3 anchor, long until) {}

    /** A creature an Artefact brought in: whose it is and when it goes. */
    private record Hatch(LivingEntity owner, long until) {}

    private Act2Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onIncoming);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onTarget);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act2Verbs::onDeath);
    }

    /** Whether {@code foe} is caught in a web: a cobweb where it stands, or a Strand-Spinner's line. */
    static boolean webbed(LivingEntity foe) {
        Level level = foe.level();
        Tie tie = TETHERS.get(foe);
        return level.getBlockState(foe.blockPosition()).is(Blocks.COBWEB)
                || level.getBlockState(BlockPos.containing(foe.getEyePosition())).is(Blocks.COBWEB)
                || tie != null && tie.until() > level.getGameTime();
    }

    /** Ties {@code foe} to where it stands now for {@link #TETHER_TICKS}. */
    static void tie(LivingEntity foe) {
        TETHERS.put(foe, new Tie(foe.position(), foe.level().getGameTime() + TETHER_TICKS));
    }

    /** Strandcutter: a webbed foe is cut free and struck again. */
    static final class Strandcut extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!target.isAlive() || !webbed(target)) return;
            for (BlockPos at : List.of(target.blockPosition(), BlockPos.containing(target.getEyePosition()))) {
                if (target.level().getBlockState(at).is(Blocks.COBWEB)) target.level().destroyBlock(at, false, attacker);
            }
            TETHERS.remove(target);
            target.invulnerableTime = 0;
            target.hurt(context.makeDamageSource(), dealt);
        }
    }

    /** Silver Reaping Scythe: an undead it kills heals you by the blow. */
    static final class Reaping extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isDeadOrDying() && target.getType().is(EntityTypeTags.UNDEAD)) attacker.heal(dealt);
        }
    }

    /** Splinterhew: a blow on a crystal foe chips a shard into the nearest other foe. */
    static final class SplinterChip extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!target.getType().is(ArtefactVerbs.CRYSTAL) || !(target.level() instanceof ServerLevel level)) return;
            LivingEntity next = nearest(target, attacker, SHARD_RANGE);
            if (next == null) return;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_CLUSTER.defaultBlockState()),
                    next.getX(), next.getY(0.5), next.getZ(), 10, 0.2, 0.3, 0.2, 0.1);
            next.hurt(attacker.damageSources().thrown(target, attacker), SHARD_DAMAGE);
        }
    }

    /** The foe of {@code to} nearest {@code from} within {@code range}, not {@code from}. */
    static LivingEntity nearest(LivingEntity from, LivingEntity to, double range) {
        LivingEntity best = null;
        double bestD = range * range;
        for (LivingEntity l : from.level().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(range),
                l -> l != from && ArtefactVerbs.foe(l, to))) {
            double d = l.distanceToSqr(from);
            if (d < bestD) {
                bestD = d;
                best = l;
            }
        }
        return best;
    }

    /** Brood Lash: a crack on a webbed foe hatches a cave spider that fights for you. */
    static final class Brood extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            long now = target.level().getGameTime();
            if (!target.isAlive() || !webbed(target) || BROOD_NEXT.getOrDefault(attacker, 0L) > now) return;
            CaveSpider spider = EntityType.CAVE_SPIDER.create(target.level());
            if (spider == null) return;
            spider.moveTo(target.getX(), target.getY(), target.getZ(), target.getYRot(), 0);
            HATCHED.put(spider, new Hatch(attacker, now + BROOD_TICKS));
            target.level().addFreshEntity(spider);
            spider.setTarget(target);
            BROOD_NEXT.put(attacker, now + BROOD_REST);
        }
    }

    /** Strand-Spinner ties, Combshot Sling sticks, Seer's Wand shows, Splinter Prism splits. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        DamageSource src = e.getSource();
        Entity direct = src.getDirectEntity();
        LivingEntity target = e.getEntity();
        if (direct == null || target.level().isClientSide || e.getNewDamage() <= 0) return;
        LivingEntity by = src.getEntity() instanceof LivingEntity l ? l : null;
        if (ArtefactVerbs.stamped(direct, TETHER) && target.isAlive()) tie(target);
        if (ArtefactVerbs.stamped(direct, HONEYSHOT)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HONEY_TICKS, ArtefactVerbs.STUN_SLOW), by);
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if (!(by instanceof ServerPlayer p)) return;
        if (ArtefactVerbs.spellHit(src, p, SEEING)) reveal(target.level(), target.position(), p);
        // a bolt splits on the first foe it hits only; an instant spell on each
        if (!splitting && ArtefactVerbs.spellHit(src, p, PRISM) && (direct == p || SPLIT.putIfAbsent(direct, Boolean.TRUE) == null)) {
            split(target, p, src, e.getNewDamage());
        }
    }

    /** Seer's Wand: every foe of {@code seer}'s within {@link #SEE_RANGE} of {@code at} glows, the invisible too. */
    static int reveal(Level level, Vec3 at, LivingEntity seer) {
        int n = 0;
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(SEE_RANGE),
                l -> ArtefactVerbs.foe(l, seer))) {
            l.addEffect(new MobEffectInstance(MobEffects.GLOWING, SEE_TICKS, 0, false, false), seer);
            n++;
        }
        return n;
    }

    /** Splinter Prism: the hit splits to the nearest other foes, at a share of the damage. */
    private static void split(LivingEntity first, ServerPlayer p, DamageSource src, float amount) {
        List<LivingEntity> near = first.level().getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(SPLIT_RANGE),
                l -> l != first && ArtefactVerbs.foe(l, p));
        near.sort((a, b) -> Double.compare(a.distanceToSqr(first), b.distanceToSqr(first)));
        splitting = true;
        try {
            for (LivingEntity l : near.subList(0, Math.min(SPLITS, near.size()))) {
                l.hurt(new DamageSource(src.typeHolder(), src.getDirectEntity(), p), amount * SPLIT_SHARE);
            }
        } finally {
            splitting = false;
        }
    }

    /** Eye-Shard Knives: a knife in the back strikes twice as hard. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (e.getSource().getDirectEntity() instanceof ThrownTool knife && ArtefactVerbs.has(knife.getDisplayTool(), BACKSTAB_VERB)
                && fromBehind(e.getEntity(), knife.getDeltaMovement())) {
            e.setAmount(e.getAmount() * BACKSTAB);
        }
    }

    /** Whether something moving along {@code motion} meets {@code foe} from behind (within 60 degrees of its back). */
    static boolean fromBehind(LivingEntity foe, Vec3 motion) {
        Vec3 flat = motion.multiply(1, 0, 1);
        if (flat.lengthSqr() < 1.0E-6) return false;
        Vec3 facing = Vec3.directionFromRotation(0, foe.yBodyRot);
        return flat.normalize().dot(facing) > 0.5;
    }

    /** Seer's Wand: a bolt that lands in a block still shows the foes round it. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof BlockHitResult hit && !e.getProjectile().level().isClientSide
                && ArtefactVerbs.stamped(e.getProjectile(), SEEING) && e.getProjectile().getOwner() instanceof LivingEntity seer) {
            reveal(e.getProjectile().level(), hit.getLocation(), seer);
        }
    }

    /** Queen's Wand: bees near you heal you and yours. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % FAVOUR_EVERY == 0 && !ArtefactVerbs.held(p, QUEENS_FAVOUR).isEmpty()) {
            favour(p);
        }
    }

    /** Heals {@code p} and the players near by {@link #PER_BEE} for each bee near, up to {@link #MOST_BEES}; the heal. */
    static float favour(Player p) {
        int bees = Math.min(MOST_BEES, p.level().getEntitiesOfClass(Bee.class, p.getBoundingBox().inflate(FAVOUR_RANGE)).size());
        if (bees == 0) return 0;
        float heal = bees * PER_BEE;
        for (Player ally : p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(FAVOUR_RANGE))) ally.heal(heal);
        return heal;
    }

    /** Strand-Spinner's lines pull back; hatchlings and swarms go when their time is up. */
    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<LivingEntity, Tie>> ties = TETHERS.entrySet().iterator();
        while (ties.hasNext()) {
            Map.Entry<LivingEntity, Tie> t = ties.next();
            LivingEntity foe = t.getKey();
            if (foe.level() != level) continue;
            if (!foe.isAlive() || t.getValue().until() <= now) {
                ties.remove();
                continue;
            }
            Vec3 back = t.getValue().anchor().subtract(foe.position());
            if (back.length() > TETHER_SLACK) {
                foe.setDeltaMovement(back.normalize().scale(0.3));
                foe.hurtMarked = true;
            }
            if (now % 5 == 0) {
                Vec3 mid = foe.position().add(back.scale(0.5));
                level.sendParticles(ParticleTypes.ITEM_COBWEB, mid.x, mid.y + 0.5, mid.z, 2, back.x / 4, 0.1, back.z / 4, 0);
            }
        }
        if (now % 20 != 0 || HATCHED.isEmpty()) return;
        Iterator<Map.Entry<Mob, Hatch>> it = HATCHED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, Hatch> h = it.next();
            if (h.getKey().level() != level) continue;
            if (!h.getKey().isAlive() || h.getValue().until() <= now) {
                it.remove();
                if (h.getKey().isAlive()) h.getKey().discard();
            }
        }
    }

    /** A hatchling or a swarm bee never turns on whoever brought it in, nor on what they own. */
    private static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity next = e.getNewAboutToBeSetTarget();
        Hatch h = e.getEntity() instanceof Mob m ? HATCHED.get(m) : null;
        if (h != null && next != null && (next == h.owner() || ArtefactVerbs.ownerOf(next) == h.owner())) e.setCanceled(true);
    }

    /** Drone Horn: before its call, bees go for the foe you face. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        Player p = e.getEntity();
        ItemStack horn = e.getItemStack();
        if (p.level().isClientSide || !ArtefactVerbs.has(horn, SWARM_CALL) || p.getCooldowns().isOnCooldown(horn.getItem())) return;
        LivingEntity foe = ArtefactVerbs.faced(p, SWARM_RANGE);
        if (foe != null) swarm(p, foe);
    }

    /** Sends {@link #SWARM} bees from {@code p} at {@code foe}; how many came. */
    static int swarm(LivingEntity p, LivingEntity foe) {
        int n = 0;
        long until = p.level().getGameTime() + SWARM_TICKS;
        for (int i = 0; i < SWARM; i++) {
            Bee bee = EntityType.BEE.create(p.level());
            if (bee == null) continue;
            bee.moveTo(p.getX() + p.getRandom().nextGaussian() * 0.5, p.getY(1.0), p.getZ() + p.getRandom().nextGaussian() * 0.5, 0, 0);
            HATCHED.put(bee, new Hatch(p, until));
            p.level().addFreshEntity(bee);
            bee.setPersistentAngerTarget(foe.getUUID());
            bee.setRemainingPersistentAngerTime(SWARM_TICKS);
            bee.setTarget(foe);
            n++;
        }
        return n;
    }

    /** Silkstring Lute: a summon that would die near a player playing it is pulled to their side instead. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Mob m) || m.level().isClientSide || !(ArtefactVerbs.ownerOf(m) instanceof Player owner)
                || owner.level() != m.level() || !ArtefactVerbs.using(owner, SILKSTRING) || owner.distanceToSqr(m) > SILK_RANGE * SILK_RANGE) {
            return;
        }
        e.setCanceled(true);
        m.setHealth(SILK_HEALTH);
        m.clearFire();
        m.setTarget(null);
        m.teleportTo(owner.getX(), owner.getY(), owner.getZ());
        m.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.PLAYERS, 1.0F, 2.0F);
    }
}
