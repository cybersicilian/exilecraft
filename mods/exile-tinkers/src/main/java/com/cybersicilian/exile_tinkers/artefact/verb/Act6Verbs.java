package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_tinkers.vessel.VesselItem;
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
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 6 Artefacts' verbs (the Warden, #2586): sound, stillness and the deep. */
final class Act6Verbs {
    /** Echo Blade: when the echo lands, its share of the blow, and how far the foe may have moved. */
    static final int ECHO_TICKS = 20;
    static final float ECHO_SHARE = 0.5F;
    static final double ECHO_SLACK = 1.0;
    /** Shrieker's Scythe: how far the shriek carries and how long its fear lasts. */
    static final double SHRIEK_RANGE = 8.0;
    static final int FEAR_TICKS = 60;
    /** Heartbeat Hammer: how long a foe's heart races, and what each block it moves costs it. */
    static final int RACE_TICKS = 100;
    static final float RACE_DAMAGE = 1.0F;
    /** Vibration Bow: how far its arrows hear, and how hard they turn each tick. */
    static final double HEAR_RANGE = 24.0, TURN = 0.2;
    /** Ricochet Ring: how far its ring carries to idle mobs, and how long they follow it. */
    static final double DECOY_RANGE = 12.0;
    static final int DECOY_TICKS = 100;
    /** Muffle Sling: the cloud's reach and how long it lasts. */
    static final double MUFFLE_RANGE = 3.0;
    static final int MUFFLE_TICKS = 120;
    /** Sonic Staff: the beam's length, its width and damage. */
    static final double BEAM_LENGTH = 16.0, BEAM_WIDTH = 1.0;
    static final float BEAM_DAMAGE = 6.0F;
    /** Echo Wand: how long ago its echo stands, and how far it may be. */
    static final int ECHO_BACK = 60;
    static final double ECHO_REACH = 32.0;
    /** Stillness Staff: how long an ally must have stood still, how far it reaches, and the heal. */
    static final int STILL_TICKS = 40;
    static final double STILL_RANGE = 8.0;
    static final float STILL_HEAL = 4.0F;
    /** Root Lash: how far its roots feed your summons. */
    static final double ROOT_RANGE = 16.0;
    /** Shrieker Horn: how long the spectre stays, and how far it hunts round you. */
    static final int SPECTRE_TICKS = 400;
    static final double SPECTRE_RANGE = 24.0;
    /** Deep Lute: how near a summon a foe turns to it. */
    static final double DEEP_RANGE = 6.0, DEEP_REACH = 24.0;

    static final ModifierId ECHO = ArtefactVerbs.verb("echo", EchoStrike::new);
    static final ModifierId SHRIEK = ArtefactVerbs.verb("shriek", Shriek::new);
    static final ModifierId HEARTBEAT = ArtefactVerbs.verb("heartbeat", Heartbeat::new);
    static final ModifierId VIBRATION = ArtefactVerbs.marker("vibration");
    static final ModifierId DECOY = ArtefactVerbs.marker("decoy");
    static final ModifierId MUFFLE = ArtefactVerbs.marker("muffle");
    static final ModifierId SONIC_BEAM = ArtefactVerbs.marker("sonic_beam");
    static final ModifierId ECHO_CAST = ArtefactVerbs.marker("echo_cast");
    static final ModifierId STILLNESS = ArtefactVerbs.marker("stillness");
    static final ModifierId ROOT_DRINK = ArtefactVerbs.verb("root_drink", RootDrink::new);
    static final ModifierId SPECTRE = ArtefactVerbs.marker("spectre");
    static final ModifierId DEEP_SONG = ArtefactVerbs.marker("deep_song");

    private static final List<Echo> ECHOES = new ArrayList<>();
    private static final Map<Mob, Fear> FEARED = new WeakHashMap<>();
    private static final Map<AbstractArrow, LivingEntity> SEEKERS = new WeakHashMap<>();
    private static final List<Cloud> CLOUDS = new ArrayList<>();
    private static final Map<Player, Vec3[]> PATHS = new WeakHashMap<>();
    private static final Map<Player, Still> STILL = new WeakHashMap<>();
    private static final Map<Vex, LivingEntity> SPECTRES = new WeakHashMap<>();
    private static final Map<LivingEntity, Race> RACING = new WeakHashMap<>();
    private static final Map<Mob, Decoy> DECOYED = new WeakHashMap<>();

    private record Echo(LivingEntity target, Vec3 at, float damage, LivingEntity by, long due) {}

    private record Fear(Vec3 from, long until) {}

    private record Cloud(ServerLevel level, Vec3 at, LivingEntity owner, long until) {}

    private record Still(Vec3 at, long since) {}

    /** A racing heart: who set it racing, where the foe was last, how far it has gone unpaid, and until when. */
    private static final class Race {
        final LivingEntity by;
        final long until;
        Vec3 last;
        double owed;

        Race(LivingEntity by, Vec3 at, long until) {
            this.by = by;
            this.last = at;
            this.until = until;
        }
    }

    private record Decoy(Vec3 at, long until) {}

    private Act6Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onTarget);
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act6Verbs::onPlayerTick);
    }

    /** Echo Blade: each hit lands again a second later, if the foe hasn't moved off. */
    static final class EchoStrike extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isAlive()) {
                ECHOES.add(new Echo(target, target.position(), dealt * ECHO_SHARE, attacker, target.level().getGameTime() + ECHO_TICKS));
            }
        }
    }

    /** Whether an echo on {@code target}, struck at {@code at}, lands: it is alive and within the slack of the spot. */
    static boolean echoLands(LivingEntity target, Vec3 at) {
        return target.isAlive() && target.position().distanceToSqr(at) <= ECHO_SLACK * ECHO_SLACK;
    }

    /** Shrieker's Scythe: a kill shrieks, and hostile mobs near it flee. */
    static final class Shriek extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.isDeadOrDying()) shriek(target);
        }
    }

    /** Every hostile mob within {@link #SHRIEK_RANGE} of {@code dead} drops its fight and flees the spot; how many. */
    static int shriek(LivingEntity dead) {
        long until = dead.level().getGameTime() + FEAR_TICKS;
        int n = 0;
        for (Mob m : dead.level().getEntitiesOfClass(Mob.class, dead.getBoundingBox().inflate(SHRIEK_RANGE),
                m -> m != dead && ArtefactVerbs.hostile(m))) {
            FEARED.put(m, new Fear(dead.position(), until));
            m.setTarget(null);
            n++;
        }
        dead.level().playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 1.0F, 1.0F);
        return n;
    }

    /** Whether {@code m} is fleeing a shriek now. */
    static boolean afraid(Mob m) {
        Fear f = FEARED.get(m);
        return f != null && f.until() > m.level().getGameTime();
    }

    /** Heartbeat Hammer: a charged blow sets the foe's heart racing, and every block it moves hurts. */
    static final class Heartbeat extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!context.isFullyCharged() || !target.isAlive()) return;
            RACING.put(target, new Race(attacker, target.position(), target.level().getGameTime() + RACE_TICKS));
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.0F, 1.4F);
        }
    }

    /** What a racing heart costs a foe that moved {@code blocks} more, with {@code owed} unpaid before: [damage, owed after]. */
    static double[] raceCost(double owed, double blocks) {
        double all = owed + blocks;
        double whole = Math.floor(all);
        return new double[]{whole * RACE_DAMAGE, all - whole};
    }

    /** Root Lash: the roots drink from the foe and feed your summons. */
    static final class RootDrink extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            List<Mob> mine = ArtefactVerbs.summons(attacker, ROOT_RANGE);
            if (mine.isEmpty()) return;
            for (Mob m : mine) m.heal(dealt / mine.size());
            if (target.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SCULK_SOUL, target.getX(), target.getY(0.5), target.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
            }
        }
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        echoes(level, now);
        seek(level);
        if (now % 5 == 0) {
            flee(level, now);
            muffle(level, now);
            race(level, now);
            decoys(level, now);
        }
        if (now % 10 == 0) hunt(level);
    }

    /** Echo Blade: due echoes land, or fade if the foe moved off. */
    private static void echoes(ServerLevel level, long now) {
        Iterator<Echo> it = ECHOES.iterator();
        while (it.hasNext()) {
            Echo echo = it.next();
            if (echo.target().level() != level || echo.due() > now) continue;
            it.remove();
            LivingEntity t = echo.target();
            if (!echoLands(t, echo.at())) continue;
            DamageSource src = echo.by() instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(echo.by());
            t.invulnerableTime = 0;
            t.hurt(src, echo.damage());
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, t.getX(), t.getY(0.5), t.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
        }
    }

    /** Fleeing mobs run from the shriek. */
    private static void flee(ServerLevel level, long now) {
        Iterator<Map.Entry<Mob, Fear>> it = FEARED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, Fear> f = it.next();
            Mob m = f.getKey();
            if (m.level() != level) continue;
            if (!m.isAlive() || f.getValue().until() <= now) {
                it.remove();
                continue;
            }
            Vec3 away = m.position().subtract(f.getValue().from()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1.0E-4) away = new Vec3(m.getRandom().nextGaussian(), 0, m.getRandom().nextGaussian());
            Vec3 to = m.position().add(away.normalize().scale(6));
            m.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
        }
    }

    /** Vibration Bow: each arrow in flight bends toward the nearest moving foe it can hear. */
    private static void seek(ServerLevel level) {
        if (SEEKERS.isEmpty()) return;
        Iterator<Map.Entry<AbstractArrow, LivingEntity>> it = SEEKERS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AbstractArrow, LivingEntity> s = it.next();
            AbstractArrow arrow = s.getKey();
            if (arrow.isRemoved()) {
                it.remove();
                continue;
            }
            if (arrow.level() != level) continue;
            LivingEntity foe = heard(arrow, s.getValue());
            if (foe == null) continue;
            Vec3 v = arrow.getDeltaMovement();
            double speed = v.length();
            Vec3 to = foe.getBoundingBox().getCenter().subtract(arrow.position()).normalize();
            arrow.setDeltaMovement(v.normalize().scale(1 - TURN).add(to.scale(TURN)).normalize().scale(speed));
        }
    }

    /** The moving foe of {@code owner}'s nearest {@code arrow} and ahead of it within {@link #HEAR_RANGE}, or null. */
    static LivingEntity heard(AbstractArrow arrow, LivingEntity owner) {
        Vec3 v = arrow.getDeltaMovement();
        if (v.lengthSqr() < 0.01) return null;
        Vec3 dir = v.normalize();
        LivingEntity best = null;
        double bestD = HEAR_RANGE * HEAR_RANGE;
        for (LivingEntity l : arrow.level().getEntitiesOfClass(LivingEntity.class, arrow.getBoundingBox().inflate(HEAR_RANGE),
                l -> ArtefactVerbs.foe(l, owner) && moving(l))) {
            Vec3 to = l.getBoundingBox().getCenter().subtract(arrow.position());
            double d = to.lengthSqr();
            if (d < bestD && to.normalize().dot(dir) > 0.5) {
                bestD = d;
                best = l;
            }
        }
        return best;
    }

    /** Whether {@code l} moved since the last tick. */
    static boolean moving(LivingEntity l) {
        double dx = l.getX() - l.xo, dy = l.getY() - l.yo, dz = l.getZ() - l.zo;
        return dx * dx + dy * dy + dz * dz > 4.0E-4;
    }

    /** Racing hearts: each foe pays for the blocks it moved. */
    private static void race(ServerLevel level, long now) {
        if (RACING.isEmpty()) return;
        Iterator<Map.Entry<LivingEntity, Race>> it = RACING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Race> r = it.next();
            LivingEntity foe = r.getKey();
            if (foe.level() != level) continue;
            Race race = r.getValue();
            if (!foe.isAlive() || race.until <= now) {
                it.remove();
                continue;
            }
            double[] cost = raceCost(race.owed, foe.position().distanceTo(race.last));
            race.last = foe.position();
            race.owed = cost[1];
            if (cost[0] <= 0) continue;
            foe.invulnerableTime = 0;
            foe.hurt(level.damageSources().indirectMagic(race.by, race.by), (float) cost[0]);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, foe.getX(), foe.getY(0.7), foe.getZ(), 2, 0.2, 0.2, 0.2, 0);
        }
    }

    /** Decoyed mobs walk to the ring until they take a fight or their time is up. */
    private static void decoys(ServerLevel level, long now) {
        if (DECOYED.isEmpty()) return;
        Iterator<Map.Entry<Mob, Decoy>> it = DECOYED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, Decoy> d = it.next();
            Mob m = d.getKey();
            if (m.level() != level) continue;
            if (!m.isAlive() || d.getValue().until() <= now || m.getTarget() != null) {
                it.remove();
                continue;
            }
            Vec3 at = d.getValue().at();
            if (m.position().distanceToSqr(at) > 2.0) m.getNavigation().moveTo(at.x, at.y, at.z, 1.1);
        }
    }

    /** Ricochet Ring: every idle hostile mob within {@link #DECOY_RANGE} of {@code at} goes to it; how many. */
    static int decoy(ServerLevel level, Vec3 at) {
        long until = level.getGameTime() + DECOY_TICKS;
        int n = 0;
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(DECOY_RANGE),
                m -> ArtefactVerbs.hostile(m) && m.getTarget() == null)) {
            DECOYED.put(m, new Decoy(at, until));
            m.getNavigation().moveTo(at.x, at.y, at.z, 1.1);
            n++;
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1.5F, 1.0F);
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, at.x, at.y + 0.2, at.z, 10, 0.3, 0.2, 0.3, 0.02);
        return n;
    }

    /** Muffle clouds hide their owner from the mobs inside, and fade. */
    private static void muffle(ServerLevel level, long now) {
        Iterator<Cloud> it = CLOUDS.iterator();
        while (it.hasNext()) {
            Cloud c = it.next();
            if (c.level() != level) continue;
            if (c.until() <= now) {
                it.remove();
                continue;
            }
            level.sendParticles(ParticleTypes.CLOUD, c.at().x, c.at().y + 0.5, c.at().z, 4, MUFFLE_RANGE / 2, 0.5, MUFFLE_RANGE / 2, 0);
            for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(c.at(), c.at()).inflate(MUFFLE_RANGE), m -> m.getTarget() == c.owner())) {
                m.setTarget(null);
            }
        }
    }

    /** Whether {@code m} stands in a Muffle cloud of {@code who}'s. */
    static boolean muffled(Mob m, LivingEntity who) {
        for (Cloud c : CLOUDS) {
            if (c.owner() == who && c.level() == m.level() && c.until() > m.level().getGameTime()
                    && m.position().distanceToSqr(c.at()) <= MUFFLE_RANGE * MUFFLE_RANGE) {
                return true;
            }
        }
        return false;
    }

    /** Shrieker Horn: each spectre goes for the nearest moving foe round its caller. */
    private static void hunt(ServerLevel level) {
        if (SPECTRES.isEmpty()) return;
        Iterator<Map.Entry<Vex, LivingEntity>> it = SPECTRES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Vex, LivingEntity> s = it.next();
            Vex vex = s.getKey();
            if (vex.level() != level) continue;
            if (!vex.isAlive()) {
                it.remove();
                continue;
            }
            LivingEntity t = vex.getTarget();
            if (t != null && t.isAlive() && moving(t)) continue;
            LivingEntity owner = s.getValue();
            LivingEntity best = null;
            double bestD = Double.MAX_VALUE;
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(SPECTRE_RANGE),
                    l -> ArtefactVerbs.foe(l, owner) && !(l instanceof Vex v && SPECTRES.containsKey(v)) && moving(l))) {
                double d = l.distanceToSqr(vex);
                if (d < bestD) {
                    bestD = d;
                    best = l;
                }
            }
            if (best != null) vex.setTarget(best);
        }
    }

    /** Fleeing mobs take no target; a mob in a Muffle cloud can't take its owner. */
    private static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity next = e.getNewAboutToBeSetTarget();
        if (next == null || !(e.getEntity() instanceof Mob m) || m.level().isClientSide) return;
        if (afraid(m) || !CLOUDS.isEmpty() && muffled(m, next)) e.setCanceled(true);
    }

    /** Vibration Bow's arrows start listening. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() && !e.getLevel().isClientSide() && e.getEntity() instanceof AbstractArrow arrow
                && ArtefactVerbs.has(ArtefactVerbs.launcher(arrow), VIBRATION) && arrow.getOwner() instanceof LivingEntity owner) {
            SEEKERS.put(arrow, owner);
        }
    }

    /** A Vibration arrow that lands stops listening; a Muffle shot leaves its cloud; a Ricochet Ring rings where it lands. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level)) return;
        if (pr instanceof AbstractArrow arrow) SEEKERS.remove(arrow);
        if (ArtefactVerbs.stamped(pr, MUFFLE) && pr.getOwner() instanceof LivingEntity owner) {
            CLOUDS.add(new Cloud(level, e.getRayTraceResult().getLocation(), owner, level.getGameTime() + MUFFLE_TICKS));
        }
        if (pr instanceof ThrownTool ring && ArtefactVerbs.has(ring.getDisplayTool(), DECOY)) decoy(level, e.getRayTraceResult().getLocation());
    }

    /** Sonic Staff's beam; Stillness Staff heals the still. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (ArtefactVerbs.has(e.getItem(), SONIC_BEAM)) sonicBeam(p);
        if (ArtefactVerbs.has(e.getItem(), STILLNESS)) stillness(p);
    }

    /** A beam {@link #BEAM_LENGTH} ahead of {@code p}'s eyes, through blocks, strikes every foe on it; how many. */
    static int sonicBeam(Player p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = eye.add(look.scale(BEAM_LENGTH));
        int n = 0;
        for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(BEAM_WIDTH),
                l -> ArtefactVerbs.foe(l, p))) {
            Vec3 to = l.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look);
            if (along < 0 || along > BEAM_LENGTH || to.subtract(look.scale(along)).length() > BEAM_WIDTH + l.getBbWidth() / 2) continue;
            l.hurt(p.damageSources().sonicBoom(p), BEAM_DAMAGE);
            n++;
        }
        if (p.level() instanceof ServerLevel level) {
            for (int i = 2; i <= BEAM_LENGTH; i += 2) {
                Vec3 at = eye.add(look.scale(i));
                level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
        return n;
    }

    /** Heals every player near {@code p} (themself too) who has stood still long enough; how many. */
    static int stillness(Player p) {
        long now = p.level().getGameTime();
        int n = 0;
        for (Player ally : p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(STILL_RANGE))) {
            Still s = STILL.get(ally);
            if (s == null || now - s.since() < STILL_TICKS) continue;
            ally.heal(STILL_HEAL);
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY(1.1), ally.getZ(), 2, 0.3, 0.2, 0.3, 0);
            n++;
        }
        return n;
    }

    /** Echo Wand casts again from its echo; Shrieker Horn raises a spectre. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return;
        if (ArtefactVerbs.has(stack, ECHO_CAST) && stack.getItem() instanceof VesselItem vessel) echoCast(p, stack, vessel);
        else if (ArtefactVerbs.has(stack, SPECTRE)) spectre(p);
    }

    /** Echo Wand: casts from where {@code p} stood {@link #ECHO_BACK} ticks ago, at the foe they face; whether it did. */
    static boolean echoCast(ServerPlayer p, ItemStack wand, VesselItem vessel) {
        Vec3[] path = PATHS.get(p);
        Vec3 then = path == null ? null : path[(p.tickCount + 1) % ECHO_BACK];
        if (then == null || then.distanceTo(p.position()) > ECHO_REACH || then.distanceToSqr(p.position()) < 0.25) return false;
        LivingEntity foe = ArtefactVerbs.faced(p, ECHO_REACH);
        Vec3 now = p.position();
        float yRot = p.getYRot(), xRot = p.getXRot();
        p.setPos(then);
        try {
            if (foe != null) {
                Vec3 to = foe.getBoundingBox().getCenter().subtract(p.getEyePosition());
                p.setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F);
                p.setXRot((float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG));
            }
            DeckRuntime.play(p, wand, vessel.stats(wand));
        } finally {
            p.setPos(now);
            p.setYRot(yRot);
            p.setXRot(xRot);
        }
        ((ServerLevel) p.level()).sendParticles(ParticleTypes.SCULK_SOUL, then.x, then.y + 1, then.z, 6, 0.2, 0.4, 0.2, 0.02);
        return true;
    }

    /** Shrieker Horn: a spectre that hunts by sound comes for a while; it, or null. */
    static Vex spectre(Player p) {
        Vex vex = EntityType.VEX.create(p.level());
        if (vex == null) return null;
        vex.moveTo(p.getX(), p.getY(1.5), p.getZ(), p.getYRot(), 0);
        vex.setLimitedLife(SPECTRE_TICKS + 20);
        Brought.add(vex, p, SPECTRE_TICKS);
        SPECTRES.put(vex, p);
        p.level().addFreshEntity(vex);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.VEX_CHARGE, SoundSource.PLAYERS, 1.0F, 0.6F);
        return vex;
    }

    /** Echo Wand keeps its holder's path; stillness is timed; Deep Lute turns foes to your summons. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        if (!ArtefactVerbs.held(p, ECHO_CAST).isEmpty()) {
            PATHS.computeIfAbsent(p, k -> new Vec3[ECHO_BACK])[p.tickCount % ECHO_BACK] = p.position();
        } else {
            PATHS.remove(p);
        }
        Still s = STILL.get(p);
        if (s == null || s.at().distanceToSqr(p.position()) > 1.0E-4) STILL.put(p, new Still(p.position(), now));
        if (p.tickCount % 10 == 0 && ArtefactVerbs.using(p, DEEP_SONG)) deepSong(p);
    }

    /** Deep Lute: foes near {@code p}'s summons that are after {@code p} turn to the nearest summon; how many. */
    static int deepSong(Player p) {
        List<Mob> mine = ArtefactVerbs.summons(p, DEEP_REACH);
        int n = 0;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(DEEP_REACH + DEEP_RANGE), m -> m.getTarget() == p)) {
            Mob near = null;
            double bestD = DEEP_RANGE * DEEP_RANGE;
            for (Mob s : mine) {
                double d = s.distanceToSqr(m);
                if (d < bestD) {
                    bestD = d;
                    near = s;
                }
            }
            if (near != null) {
                m.setTarget(near);
                n++;
            }
        }
        return n;
    }
}
