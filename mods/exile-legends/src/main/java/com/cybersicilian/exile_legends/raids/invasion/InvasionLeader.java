package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.variant.MobTraits;
import com.cybersicilian.exile_core.variant.VariantRules;
import com.cybersicilian.exile_core.variant.Variants;
import com.cybersicilian.exile_frontier.boss.AttackDirector;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.world.StarfallLanding;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * An invasion's leader as a barred miniboss (#1166; docs/invasions-and-defense.md, "Leaders"). It comes with one wave
 * like any invader and counts toward the invasion's bar, and on top of that it has its own health bar, Frontier's
 * {@link AttackDirector} grace (a player it just hit hard can't be hit by it again for two seconds), Core's party
 * scaling, and {@link BossArena}'s leash on the town's centre: dragged past {@link InvasionPlan#LEADER_LEASH} it drops
 * its target, walks back and heals, so it can't be pulled off and cheesed, and the town can fall back. Its verb is
 * the invasion's ({@link InvasionDefinition.Verb}). One invasion at a time, so one leader: its state is not saved and
 * is rebuilt from {@link InvasionData.Active#leader} after a restart.
 */
public final class InvasionLeader {
    /** Persistent-data key marking an invader as its invasion's leader. */
    static final String TAG = "exile_legends_leader";
    private static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath("exile_legends", "leader_health");
    private static final int SMOKE_STEPS = 12;
    private static final Map<UUID, AttackDirector> DIRECTORS = new HashMap<>();
    @Nullable
    private static ServerBossEvent bar;
    @Nullable
    private static UUID barFor;
    @Nullable
    private static BossArena arena;
    private static boolean fed;
    /** How far the blinking leader is on its way out with the stack (0 to 1). */
    private static double away;
    /** The crater leader's trick now, once a crater has given it one. */
    @Nullable
    private static Variants.Trait trick;

    private InvasionLeader() {
    }

    /** Whether an entity is an invasion's leader. */
    public static boolean leader(@Nullable Entity e) {
        return e != null && e.getPersistentData().getBoolean(TAG);
    }

    /** Spawns the leader with its wave: an invader of one, its health raised, its name over its head. */
    @Nullable
    static Mob spawn(ServerLevel level, BlockPos at, InvasionDefinition.Leader l, UUID run) {
        Mob m = InvasionSpawner.spawn(level, at,
                new InvasionDefinition.Group(l.entity(), 1, l.points(), RaidRole.FIGHTER), run);
        if (m == null) return null;
        AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && l.health() > 1) {
            hp.addOrReplacePermanentModifier(new AttributeModifier(HEALTH, l.health() - 1,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        m.setHealth(m.getMaxHealth());
        m.setCustomName(Component.literal(l.name()));
        m.setCustomNameVisible(true);
        m.getPersistentData().putBoolean(TAG, true);
        return m;
    }

    /**
     * Every tick while an invasion with a leader on the field is under way: the leash each tick, party scaling and
     * the verb each second, the bar twice a second.
     */
    static void tick(ServerLevel level, InvasionData.Active a, InvasionDefinition.Leader l, List<ServerPlayer> watchers) {
        Entity e = a.leader == null ? null : level.getEntity(a.leader);
        if (!(e instanceof Mob m) || !m.isAlive()) {
            clear();
            return;
        }
        if (!m.getUUID().equals(barFor)) {
            clear();
            barFor = m.getUUID();
            arena = new BossArena(InvasionPlan.LEADER_LEASH);
            arena.setCentre(new BlockPos(a.centerX, a.centerY, a.centerZ));
            bar = new ServerBossEvent(Component.literal(l.name()), BossEvent.BossBarColor.PURPLE,
                    BossEvent.BossBarOverlay.PROGRESS);
        }
        // A blinking leader with the stack is fleeing, not being pulled off: no leash then (#1166).
        if (!(l.verb() == InvasionDefinition.Verb.BLINK && RaiderRoles.carrying(m))) arena.pullHome(m);
        long now = level.getGameTime();
        if (now % 20 == 0) {
            int players = level.getEntitiesOfClass(Player.class, m.getBoundingBox().inflate(PartyScaling.RADIUS),
                    p -> p.isAlive() && !p.isSpectator()).size();
            if (players > 0) PartyScaling.scale(m, Scaling.partyHealthFactor(players, PlayerData.CFG));
            feed(level, m, l, new BlockPos(a.targetX, a.targetY, a.targetZ));
            if (l.verb() == InvasionDefinition.Verb.BLINK) blink(level, m);
            if (l.verb() == InvasionDefinition.Verb.CRATER) crater(level, m);
        }
        if (now % 10 == 0) {
            bar.setName(title(l));
            bar.setProgress(Math.max(0F, Math.min(1F, m.getHealth() / m.getMaxHealth())));
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!watchers.contains(p)) bar.removePlayer(p);
            for (ServerPlayer p : watchers) bar.addPlayer(p);
        }
    }

    /**
     * Smog Night's verb: while the stack it marched on smokes over its line, a trail of smoke runs from the stack to
     * the leader (the tell) and it takes half damage; when the stack is cleaned, the trail goes out with a hiss.
     */
    private static void feed(ServerLevel level, Mob m, InvasionDefinition.Leader l, BlockPos stack) {
        boolean now = InvasionPlan.fed(l.verb(), ExileServices.pollution().pressure(level, stack, 0), l.feedsAbove());
        if (now) {
            Vec3 from = Vec3.atCenterOf(stack).add(0, 1, 0), to = m.position().add(0, m.getBbHeight() / 2, 0);
            for (int i = 0; i <= SMOKE_STEPS; i++) {
                Vec3 p = from.lerp(to, i / (double) SMOKE_STEPS);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 2, 0.15, 0.15, 0.15, 0.0);
            }
        } else if (fed) {
            level.playSound(null, m.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 2F, 0.6F);
            level.sendParticles(ParticleTypes.CLOUD, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
        }
        fed = now;
    }

    /** The leader's bar: its name, and what its verb is doing now (fed, about to blink, its trick). */
    private static Component title(InvasionDefinition.Leader l) {
        if (fed) return Component.translatable("exile_legends.invasion.leader_fed", l.name());
        if (away >= InvasionPlan.BLINK_TELL) return Component.translatable("exile_legends.invasion.leader_blinking", l.name());
        if (trick != null) {
            return Component.translatable("exile_legends.invasion.leader_trick", l.name(),
                    Component.translatable("exile_legends.invasion.trick." + trick.id()));
        }
        return Component.literal(l.name());
    }

    /**
     * The Gleaning elder's verb, its tell: from {@link InvasionPlan#BLINK_TELL} of the way out with the stack, portal
     * motes gather round it, thicker the nearer the edge, and it hums; at the edge it blinks away with the stack
     * (the thief's own goal). Killed first, it drops the stack whole.
     */
    private static void blink(ServerLevel level, Mob m) {
        away = RaiderRoles.away(m);
        if (away < InvasionPlan.BLINK_TELL) return;
        level.sendParticles(ParticleTypes.PORTAL, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(),
                (int) (8 + 32 * away), 0.5, m.getBbHeight() / 2, 0.5, 0.6);
        level.playSound(null, m.blockPosition(), SoundEvents.ENDERMAN_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.5F);
    }

    /**
     * The Eclipse leader's verb: standing in a Starfall crater, it takes that crater's trick out of its variant's
     * table. Out of a crater it keeps the trick it has.
     */
    private static void crater(ServerLevel level, Mob m) {
        Structure crater = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(StarfallLanding.CRATER);
        if (crater == null) return;
        StructureStart start = level.structureManager().getStructureWithPieceAt(m.blockPosition(), crater);
        if (start.isValid()) trick(level, m, start.getChunkPos().toLong());
    }

    /** Gives the crater leader the trick of the crater keyed {@code crater}, with its tell if it changed. */
    static void trick(ServerLevel level, Mob m, long crater) {
        List<Variants.Trait> table = MobTraits.variant(m).flatMap(VariantRules.INSTANCE::named)
                .map(VariantRules.Rule::traits).orElse(List.of());
        if (table.isEmpty()) return;
        Variants.Trait t = table.get(InvasionPlan.craterTrick(table.size(), crater));
        trick = t;
        if (MobTraits.traits(m).equals(List.of(t))) return;
        MobTraits.retrait(m, List.of(t));
        level.sendParticles(ParticleTypes.END_ROD, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 30, 0.6, 0.8, 0.6, 0.08);
        level.playSound(null, m.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2F, 0.7F);
    }

    /** Whether the leader on the field is fed by its stack. */
    static boolean fed() {
        return fed;
    }

    /** The leader's bar while it stands (GameTests). */
    static java.util.Optional<ServerBossEvent> bar() {
        return java.util.Optional.ofNullable(bar);
    }

    /** The grace keeper for a leader, made on first use. */
    static AttackDirector director(Entity leader) {
        return DIRECTORS.computeIfAbsent(leader.getUUID(), u -> new AttackDirector());
    }

    /** The invasion is over or its leader is down: the bar goes, and so does what was kept for it. */
    static void clear() {
        if (bar != null) bar.removeAllPlayers();
        bar = null;
        barFor = null;
        arena = null;
        fed = false;
        away = 0;
        trick = null;
        DIRECTORS.clear();
    }

    // --- events ---

    /** A player in grace from the leader's last big hit takes none of its hits; a fed leader takes half. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        if (hurt.level().isClientSide()) return;
        Entity from = event.getSource().getEntity();
        if (hurt instanceof Player p && leader(from)) {
            if (director(from).inGrace(p.getUUID(), hurt.level().getGameTime())) event.setCanceled(true);
        } else if (fed && hurt.getUUID().equals(barFor)) {
            event.setAmount(event.getAmount() * InvasionPlan.FED_SHARE);
        }
    }

    /** A big hit from the leader (a fifth of the player's health) gives that player grace, as a Frontier boss's does. */
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player p && leader(event.getSource().getEntity())) {
            director(event.getSource().getEntity()).hitTaken(p, event.getNewDamage(), p.level().getGameTime());
        }
    }
}
