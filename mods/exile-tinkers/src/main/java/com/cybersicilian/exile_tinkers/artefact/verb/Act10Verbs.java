package com.cybersicilian.exile_tinkers.artefact.verb;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.tools.entity.ThrownTool;

/** The Act 10 Artefacts' verbs (the Core's six and Kaplan, #2587): clocks, glass, lightning, seals and song. */
final class Act10Verbs {
    /** Rewinding Blade: how far back it sends a foe, how often and how far round it watches where foes go. */
    static final int REWIND_TICKS = 40, TRAIL_STEP = 5, TRAIL_SLOTS = 9;
    static final double TRAIL_RANGE = 16.0;
    /** Felling Axe: how high above the foe it looks, and what each block that comes down does, at most. */
    static final int FELL_HEIGHT = 6;
    static final float FELL_PER = 2.0F, FELL_MOST = 10.0F;
    /** Beadglass Spear: how far its shards fly, how many foes they hit, and what each does. */
    static final double SHARD_RANGE = 6.0;
    static final int SHARD_FOES = 5;
    static final float SHARD_DAMAGE = 4.0F;
    /** Lightning-Rod Crossbow: how long a rod stands, how far it arcs, what each arc does, and the most rods you keep. */
    static final int ROD_TICKS = 200, MOST_RODS = 3;
    static final double ROD_RANGE = 5.0;
    static final float ROD_DAMAGE = 3.0F;
    /** Mirror Bow: how far a glancing arrow looks for a foe, and the most times it glances. */
    static final double GLANCE_RANGE = 24.0;
    static final int MOST_GLANCES = 3;
    /** Pendulum Sling: how long a foe sways, and how hard. */
    static final int SWAY_TICKS = 60, SWAY_BEAT = 10;
    static final double SWAY_PUSH = 0.45;
    /** Hollow-Seal Staff: the seal's reach and how long it lies. */
    static final double SEAL_RANGE = 4.0;
    static final int SEAL_TICKS = 200;
    /** Arc Wand: how long a foe stays magnetised, how far it pulls shots, and how hard. */
    static final int MAGNET_TICKS = 100;
    static final double MAGNET_RANGE = 4.0, MAGNET_PULL = 0.35;
    /** Count Staff: how far it reaches, how far round the target time slows, for how long, and by how much. */
    static final double COUNT_REACH = 24.0, COUNT_RANGE = 5.0, COUNT_SLOW = 0.5;
    static final int COUNT_TICKS = 60;
    static final ResourceLocation COUNT_ID = ExileTinkers.id("artefact/count");
    /** Wyrm-Bead Lash: how long a bead serpent fights. */
    static final int BEAD_TICKS = 400;
    /** Clockwork Horn: how far its call reaches, and its rest. */
    static final double WIND_RANGE = 32.0;
    static final int WIND_REST = 2400;
    /** Choir Lute: how far it hears your summons, how near three must stand, how near the foe, and the beam's harm. */
    static final double CHOIR_RANGE = 24.0, CHOIR_CLOSE = 6.0, CHOIR_REACH = 4.0;
    static final float CHOIR_DAMAGE = 5.0F;

    static final ModifierId REWIND_STRIKE = ArtefactVerbs.verb("rewind_strike", RewindStrike::new);
    static final ModifierId FELLING = ArtefactVerbs.verb("felling", Felling::new);
    static final ModifierId BEAD_BURST = ArtefactVerbs.marker("bead_burst");
    static final ModifierId ROD_BOLT = ArtefactVerbs.marker("rod_bolt");
    static final ModifierId GLANCE = ArtefactVerbs.marker("glance");
    static final ModifierId SWAY = ArtefactVerbs.marker("sway");
    static final ModifierId HOLLOW_SEAL = ArtefactVerbs.marker("hollow_seal");
    static final ModifierId MAGNETISE = ArtefactVerbs.marker("magnetise");
    static final ModifierId COUNT = ArtefactVerbs.marker("count");
    static final ModifierId WYRM_BEAD = ArtefactVerbs.verb("wyrm_bead", WyrmBead::new);
    static final ModifierId WIND_BACK = ArtefactVerbs.marker("wind_back");
    static final ModifierId CHOIR_BEAM = ArtefactVerbs.marker("choir_beam");

    private static final Map<LivingEntity, Trail> TRAILS = new WeakHashMap<>();
    private static final List<Rod> RODS = new ArrayList<>();
    private static final Map<LivingEntity, Sway> SWAYING = new WeakHashMap<>();
    private static final List<Seal> SEALS = new ArrayList<>();
    private static final Map<LivingEntity, Long> MAGNETS = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> COUNTED = new WeakHashMap<>();
    private static final Map<LivingEntity, Endermite> BEADS = new WeakHashMap<>();
    private static final Map<Player, Long> WOUND = new WeakHashMap<>();
    /** Where an arrow keeps how many times it has glanced. */
    private static final String GLANCES = "exile_tinkers:glances";

    /** Where a foe stood, a slot every {@link #TRAIL_STEP} ticks, and when. */
    private static final class Trail {
        final Vec3[] at = new Vec3[TRAIL_SLOTS];
        final long[] when = new long[TRAIL_SLOTS];
        int next;
    }

    private record Rod(ServerLevel level, Vec3 at, LivingEntity owner, long until) {}

    private record Sway(Vec3 from, long start) {}

    private record Seal(ServerLevel level, Vec3 at, LivingEntity owner, long until) {}

    private Act10Verbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onDeath);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onImpact);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onDamaged);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onStopUsing);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onApplicable);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onJoin);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onUse);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Act10Verbs::onLevelTick);
    }

    /** Rewinding Blade: a struck foe is sent back to where it stood 2 seconds ago. */
    static final class RewindStrike extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!target.isAlive() || Act8Verbs.boss(target)) return;
            Vec3 back = past(target, target.level().getGameTime());
            if (back == null || back.distanceToSqr(target.position()) < 0.25) return;
            if (target.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY(0.5), target.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
            }
            target.teleportTo(back.x, back.y, back.z);
        }
    }

    /** Notes that {@code l} stood at {@code at} at {@code when}. */
    static void remember(LivingEntity l, Vec3 at, long when) {
        Trail t = TRAILS.computeIfAbsent(l, k -> new Trail());
        t.at[t.next] = at;
        t.when[t.next] = when;
        t.next = (t.next + 1) % TRAIL_SLOTS;
    }

    /** Where {@code l} stood {@link #REWIND_TICKS} or more ticks before {@code now}, the latest such; or null. */
    static Vec3 past(LivingEntity l, long now) {
        Trail t = TRAILS.get(l);
        if (t == null) return null;
        Vec3 best = null;
        long bestWhen = Long.MIN_VALUE;
        for (int i = 0; i < TRAIL_SLOTS; i++) {
            if (t.at[i] != null && now - t.when[i] >= REWIND_TICKS && t.when[i] > bestWhen) {
                bestWhen = t.when[i];
                best = t.at[i];
            }
        }
        return best;
    }

    /** Felling Axe: a charged blow brings down what hangs over the foe. */
    static final class Felling extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (!context.isFullyCharged() || !target.isAlive()) return;
            int over = overhead(target);
            if (over == 0) return;
            BlockPos top = target.blockPosition().above((int) Math.ceil(target.getBbHeight()));
            if (target.level() instanceof ServerLevel level) {
                BlockState shown = level.getBlockState(top);
                for (int k = 0; k < FELL_HEIGHT && shown.isAir(); k++) shown = level.getBlockState(top.above(k + 1));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shown), target.getX(), target.getY(1.0) + 0.5, target.getZ(),
                        20, 0.4, 0.6, 0.4, 0.1);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WOOD_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
            }
            target.invulnerableTime = 0;
            target.hurt(target.level().damageSources().fallingBlock(attacker), Math.min(FELL_MOST, over * FELL_PER));
        }
    }

    /** How many solid blocks hang within {@link #FELL_HEIGHT} over {@code foe}'s head. */
    static int overhead(LivingEntity foe) {
        Level level = foe.level();
        BlockPos top = foe.blockPosition().above((int) Math.ceil(foe.getBbHeight()));
        int n = 0;
        for (int k = 0; k < FELL_HEIGHT; k++) {
            BlockPos at = top.above(k);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) n++;
        }
        return n;
    }

    /** Wyrm-Bead Lash: a crack splits off a bead serpent, or sets the one you have on the foe. */
    static final class WyrmBead extends HitVerb {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            Endermite had = BEADS.get(attacker);
            if (had != null && had.isAlive()) {
                had.setTarget(target);
                return;
            }
            Endermite bead = com.cybersicilian.exile_tinkers.artefact.summon.Summons.BEAD_SERPENT.get().create(attacker.level());
            if (bead == null) return;
            bead.moveTo(target.getX(), target.getY(), target.getZ(), attacker.getYRot(), 0);
            Brought.add(bead, attacker, BEAD_TICKS);
            BEADS.put(attacker, bead);
            attacker.level().addFreshEntity(bead);
            if (target.isAlive()) bead.setTarget(target);
            attacker.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6F, 1.6F);
        }
    }

    /** Beadglass Spear: a thrown kill shatters it into shards, and it comes back whole to your hand. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof ThrownTool spear) || !(spear.level() instanceof ServerLevel level)
                || !ArtefactVerbs.has(spear.getDisplayTool(), BEAD_BURST) || !(spear.getOwner() instanceof Player p)) return;
        shards(level, e.getEntity(), spear, p);
        if (spear.isRemoved() || spear.pickup != AbstractArrow.Pickup.ALLOWED) return;
        ItemStack back = spear.getPickupItemStackOrigin().copy();
        if (!back.isEmpty() && p.getInventory().add(back)) spear.discard();
    }

    /** Shards from {@code dead} strike up to {@link #SHARD_FOES} foes of {@code p}'s within {@link #SHARD_RANGE}; how many. */
    static int shards(ServerLevel level, LivingEntity dead, Projectile from, Player p) {
        level.sendParticles(ParticleTypes.END_ROD, dead.getX(), dead.getY(0.5), dead.getZ(), 16, 0.3, 0.3, 0.3, 0.2);
        level.playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.2F);
        int n = 0;
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(SHARD_RANGE),
                l -> l != dead && ArtefactVerbs.foe(l, p))) {
            if (n >= SHARD_FOES) break;
            l.hurt(level.damageSources().thrown(from, p), SHARD_DAMAGE);
            n++;
        }
        return n;
    }

    /** Lightning-Rod bolts plant rods; Mirror arrows glance off glass. */
    private static void onImpact(ProjectileImpactEvent e) {
        Projectile pr = e.getProjectile();
        if (!(pr.level() instanceof ServerLevel level) || !(e.getRayTraceResult() instanceof BlockHitResult hit)) return;
        if (ArtefactVerbs.stamped(pr, ROD_BOLT) && pr.getOwner() instanceof LivingEntity owner) rod(level, hit.getLocation(), owner);
        if (pr instanceof AbstractArrow arrow && ArtefactVerbs.stamped(arrow, GLANCE) && pr.getOwner() instanceof LivingEntity owner) {
            BlockState state = level.getBlockState(hit.getBlockPos());
            int glanced = arrow.getPersistentData().getInt(GLANCES);
            if ((state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES)) && glanced < MOST_GLANCES) {
                e.setCanceled(true);
                arrow.getPersistentData().putInt(GLANCES, glanced + 1);
                glance(arrow, hit, owner);
            }
        }
    }

    /** Lightning-Rod Crossbow: a rod stands at {@code at} for {@link #ROD_TICKS}; the oldest of more than {@link #MOST_RODS} goes. */
    static void rod(ServerLevel level, Vec3 at, LivingEntity owner) {
        List<Rod> mine = new ArrayList<>();
        for (Rod r : RODS) if (r.owner() == owner) mine.add(r);
        if (mine.size() >= MOST_RODS) RODS.remove(mine.get(0));
        RODS.add(new Rod(level, at, owner, level.getGameTime() + ROD_TICKS));
    }

    /** Mirror Bow: {@code arrow} glances off the glass at {@code hit} toward the nearest foe, or mirrors off it. */
    static void glance(AbstractArrow arrow, BlockHitResult hit, LivingEntity owner) {
        Vec3 v = arrow.getDeltaMovement();
        double speed = v.length();
        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 from = hit.getLocation().add(n.scale(0.3));
        LivingEntity foe = null;
        double bestD = GLANCE_RANGE * GLANCE_RANGE;
        for (LivingEntity l : arrow.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(GLANCE_RANGE),
                l -> ArtefactVerbs.foe(l, owner))) {
            Vec3 to = l.getBoundingBox().getCenter().subtract(from);
            if (to.dot(n) <= 0) continue;
            double d = to.lengthSqr();
            if (d < bestD) {
                bestD = d;
                foe = l;
            }
        }
        Vec3 out = foe != null ? foe.getBoundingBox().getCenter().subtract(from).normalize() : v.subtract(n.scale(2 * v.dot(n))).normalize();
        arrow.setPos(from.x, from.y, from.z);
        arrow.setDeltaMovement(out.scale(speed));
        arrow.hasImpulse = true;
        arrow.level().playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.8F);
    }

    /** Pendulum shots set foes swaying; Arc Wand's spells magnetise. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        LivingEntity target = e.getEntity();
        if (target.level().isClientSide || e.getNewDamage() <= 0 || !target.isAlive()) return;
        long now = target.level().getGameTime();
        if (ArtefactVerbs.stamped(e.getSource().getDirectEntity(), SWAY) && e.getSource().getEntity() instanceof LivingEntity by) {
            SWAYING.put(target, new Sway(by.position(), now));
        }
        if (e.getSource().getEntity() instanceof ServerPlayer p && ArtefactVerbs.spellHit(e.getSource(), p, MAGNETISE)) {
            MAGNETS.put(target, now + MAGNET_TICKS);
        }
    }

    /** Hollow-Seal lays its seal; Count Staff slows time. */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = (ServerLevel) p.level();
        if (ArtefactVerbs.has(e.getItem(), HOLLOW_SEAL)) {
            SEALS.add(new Seal(level, p.position(), p, level.getGameTime() + SEAL_TICKS));
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        if (ArtefactVerbs.has(e.getItem(), COUNT)) {
            LivingEntity foe = ArtefactVerbs.faced(p, COUNT_REACH);
            count(level, foe != null ? foe.position() : p.position(), p);
        }
    }

    /** Count Staff: time runs slow for every foe of {@code by}'s within {@link #COUNT_RANGE} of {@code at}; how many. */
    static int count(ServerLevel level, Vec3 at, LivingEntity by) {
        int n = 0;
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(COUNT_RANGE),
                l -> ArtefactVerbs.foe(l, by))) {
            AttributeInstance speed = l.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.addOrUpdateTransientModifier(new AttributeModifier(COUNT_ID, -COUNT_SLOW, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            COUNTED.put(l, level.getGameTime() + COUNT_TICKS);
            n++;
        }
        level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 1, at.z, 30, COUNT_RANGE / 2, 1, COUNT_RANGE / 2, 0.5);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6F, 0.5F);
        return n;
    }

    /** Whether time runs slow for {@code l} now. */
    static boolean counted(LivingEntity l) {
        Long until = COUNTED.get(l);
        return until != null && until > l.level().getGameTime();
    }

    /** Hollow-Seal: no new harmful effect takes hold on its caster or their allies inside it. */
    private static void onApplicable(MobEffectEvent.Applicable e) {
        LivingEntity who = e.getEntity();
        if (SEALS.isEmpty() || who.level().isClientSide || e.getEffectInstance().getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return;
        if (sealed(who)) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Whether {@code who} stands in a Hollow-Seal of an ally's (or their own) now. */
    static boolean sealed(LivingEntity who) {
        long now = who.level().getGameTime();
        for (Seal s : SEALS) {
            if (s.level() == who.level() && s.until() > now && who.position().distanceTo(s.at()) <= SEAL_RANGE && Act8Verbs.ally(who, s.owner())) {
                return true;
            }
        }
        return false;
    }

    /** Shots loosed by a foe whose time runs slow fly at half speed. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile pr) || COUNTED.isEmpty()
                || !(pr.getOwner() instanceof LivingEntity owner) || !counted(owner)) return;
        pr.setDeltaMovement(pr.getDeltaMovement().scale(1 - COUNT_SLOW));
    }

    /** Clockwork Horn winds your summons back to full health. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        if (ArtefactVerbs.has(stack, WIND_BACK) && !p.getCooldowns().isOnCooldown(stack.getItem())
                && WOUND.getOrDefault(p, 0L) <= p.level().getGameTime() && windBack(p) > 0) {
            WOUND.put(p, p.level().getGameTime() + WIND_REST);
        }
    }

    /** Heals every summon of {@code p}'s within {@link #WIND_RANGE} that is hurt to full; how many. */
    static int windBack(Player p) {
        int n = 0;
        for (Mob m : ArtefactVerbs.summons(p, WIND_RANGE)) {
            if (m.getHealth() >= m.getMaxHealth()) continue;
            m.setHealth(m.getMaxHealth());
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.WAX_OFF, m.getX(), m.getY(0.6), m.getZ(), 8, 0.3, 0.4, 0.3, 0.5);
            n++;
        }
        if (n > 0) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.0F, 1.2F);
        return n;
    }

    /** Rewinding Blade keeps the trails of foes round its holder; Choir Lute sings. */
    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        if (now % TRAIL_STEP == 0 && !ArtefactVerbs.held(p, REWIND_STRIKE).isEmpty()) {
            for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TRAIL_RANGE),
                    l -> ArtefactVerbs.foe(l, p))) {
                remember(l, l.position(), now);
            }
        }
        if (now % 20 == 0 && ArtefactVerbs.using(p, CHOIR_BEAM)) choir(p);
    }

    /** Choir Lute: three of {@code p}'s summons that stand close sing a beam at the nearest foe to them; whom it struck. */
    static LivingEntity choir(Player p) {
        List<Mob> mine = ArtefactVerbs.summons(p, CHOIR_RANGE);
        for (Mob a : mine) {
            List<Mob> trio = new ArrayList<>();
            trio.add(a);
            for (Mob b : mine) {
                if (b != a && b.distanceTo(a) <= CHOIR_CLOSE && trio.size() < 3) trio.add(b);
            }
            if (trio.size() < 3) continue;
            Vec3 mid = trio.get(0).position().add(trio.get(1).position()).add(trio.get(2).position()).scale(1 / 3.0);
            LivingEntity foe = null;
            double bestD = CHOIR_REACH * CHOIR_REACH;
            for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(mid, mid).inflate(CHOIR_REACH),
                    l -> ArtefactVerbs.foe(l, p))) {
                double d = l.position().distanceToSqr(mid);
                if (d < bestD) {
                    bestD = d;
                    foe = l;
                }
            }
            if (foe == null) continue;
            ServerLevel level = (ServerLevel) p.level();
            Vec3 to = foe.getBoundingBox().getCenter();
            for (Mob singer : trio) {
                Vec3 from = singer.getEyePosition();
                for (int k = 1; k <= 5; k++) {
                    Vec3 at = from.lerp(to, k / 5.0);
                    level.sendParticles(ParticleTypes.NOTE, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                }
            }
            foe.hurt(level.damageSources().indirectMagic(p, p), CHOIR_DAMAGE);
            return foe;
        }
        return null;
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        magnets(level, now);
        if (now % SWAY_BEAT == 0) sways(level, now);
        if (now % 20 != 0) return;
        rods(level, now);
        SEALS.removeIf(s -> s.level() == level && s.until() <= now);
        for (Seal s : SEALS) {
            if (s.level() == level) level.sendParticles(ParticleTypes.SCULK_SOUL, s.at().x, s.at().y + 0.1, s.at().z, 8, SEAL_RANGE / 2, 0, SEAL_RANGE / 2, 0);
        }
        Iterator<Map.Entry<LivingEntity, Long>> it = COUNTED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Long> c = it.next();
            if (c.getKey().level() != level || c.getValue() > now && c.getKey().isAlive()) continue;
            it.remove();
            AttributeInstance speed = c.getKey().getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(COUNT_ID);
        }
        TRAILS.keySet().removeIf(l -> !l.isAlive());
    }

    /** Lightning-Rod Crossbow: each rod arcs to the nearest foe of its owner's within reach. */
    private static void rods(ServerLevel level, long now) {
        Iterator<Rod> it = RODS.iterator();
        while (it.hasNext()) {
            Rod r = it.next();
            if (r.level() != level) continue;
            if (r.until() <= now || !r.owner().isAlive()) {
                it.remove();
                continue;
            }
            LivingEntity foe = null;
            double bestD = ROD_RANGE * ROD_RANGE;
            for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(r.at(), r.at()).inflate(ROD_RANGE),
                    l -> ArtefactVerbs.foe(l, r.owner()))) {
                double d = l.getBoundingBox().getCenter().distanceToSqr(r.at());
                if (d < bestD) {
                    bestD = d;
                    foe = l;
                }
            }
            if (foe == null) continue;
            Vec3 to = foe.getBoundingBox().getCenter();
            for (int k = 0; k <= 6; k++) {
                Vec3 at = r.at().lerp(to, k / 6.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
            }
            foe.hurt(level.damageSources().indirectMagic(r.owner(), r.owner()), ROD_DAMAGE);
            level.playSound(null, r.at().x, r.at().y, r.at().z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.3F, 1.8F);
        }
    }

    /** Pendulum Sling: a swaying foe is pushed one way across your line, then the other, each beat. */
    private static void sways(ServerLevel level, long now) {
        Iterator<Map.Entry<LivingEntity, Sway>> it = SWAYING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Sway> s = it.next();
            LivingEntity foe = s.getKey();
            if (foe.level() != level) continue;
            if (!foe.isAlive() || now - s.getValue().start() >= SWAY_TICKS) {
                it.remove();
                continue;
            }
            Vec3 line = foe.position().subtract(s.getValue().from()).multiply(1, 0, 1);
            if (line.lengthSqr() < 1.0E-4) continue;
            Vec3 side = new Vec3(-line.z, 0, line.x).normalize();
            double sign = ((now - s.getValue().start()) / SWAY_BEAT) % 2 == 0 ? 1 : -1;
            double held = 1.0 - foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            foe.push(side.x * SWAY_PUSH * sign * held, 0.05, side.z * SWAY_PUSH * sign * held);
            foe.hurtMarked = true;
        }
    }

    /** Arc Wand: arrows and thrown weapons near a magnetised foe bend into it. */
    private static void magnets(ServerLevel level, long now) {
        if (MAGNETS.isEmpty()) return;
        Iterator<Map.Entry<LivingEntity, Long>> it = MAGNETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<LivingEntity, Long> m = it.next();
            LivingEntity foe = m.getKey();
            if (foe.level() != level) continue;
            if (!foe.isAlive() || m.getValue() <= now) {
                it.remove();
                continue;
            }
            if (now % 10 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, foe.getX(), foe.getY(0.5), foe.getZ(), 4, 0.3, 0.4, 0.3, 0);
            Vec3 at = foe.getBoundingBox().getCenter();
            for (AbstractArrow shot : level.getEntitiesOfClass(AbstractArrow.class, foe.getBoundingBox().inflate(MAGNET_RANGE),
                    a -> a.getOwner() != foe && a.getDeltaMovement().lengthSqr() > 0.04)) {
                Vec3 v = shot.getDeltaMovement();
                double speed = v.length();
                Vec3 to = at.subtract(shot.position()).normalize();
                shot.setDeltaMovement(v.normalize().scale(1 - MAGNET_PULL).add(to.scale(MAGNET_PULL)).normalize().scale(speed));
            }
        }
    }
}
