package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.story.Blow;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.factions.FactionHooks;
import com.cybersicilian.exile_legends.pace.TownPace;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import com.cybersicilian.exile_legends.raids.defence.BandMuster;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The raids' world glue (Living world tab, idea 6). At night, a few times a minute, it may send one band of vanilla
 * hostiles (led by a named vindicator), or of the {@link RaidForce} a smoky town draws, at a Commons town that a
 * player is near; it reads how band members die, lets
 * a surviving leader slip away at dawn or when its band breaks, and builds the leader's camp when a player comes
 * within sight of the lair. Only entities near players; no world scans.
 */
public final class RaidManager {
    private static final int CHECK_TICKS = 100;
    /** A player must be this close to a town for a raid to be sent at it (raids are seen, not simulated). */
    public static final double WATCH_RANGE = 128;
    /** The band gathers this far out from the town's centre. */
    private static final int MUSTER = 48;
    /** A player this close to a lair finds the camp. */
    private static final double LAIR_SIGHT = 64;

    private static final String RAID_TAG = "exile_legends_raid";
    private static final String LEADER_TAG = "exile_legends_leader";
    private static final String LAIR_TAG = "exile_legends_lair";
    private static final Random RNG = new Random();

    private RaidManager() {
    }

    // --- ticking ---

    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 13) return;
        RaidData data = RaidData.get(server);
        long day = ChronicleData.day(server);
        ServerLevel overworld = server.overworld();
        if (data.active != null) {
            check(server, data, day);
        } else if (overworld.isNight() && data.lastRollDay != day) {
            data.lastRollDay = day;
            data.setDirty();
            roll(server, data, day);
        }
        lairs(server, data);
    }

    private static void roll(MinecraftServer server, RaidData data, long day) {
        List<ThreatPressure.TownThreat> watched = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            ServerLevel level = level(server, t.dimension);
            if (level == null || !watched(level, t.center)) continue;
            watched.add(threat(level, t));
        }
        boolean busy = data.active != null || InvasionData.get(server).busy(); // never beside an invasion
        RaidDirector.choose(watched, TownPace.PACE, TownPace.get(server)::tension, busy, RNG)
                .flatMap(id -> SettlementData.get(server).town(id))
                .ifPresent(t -> start(server, data, t, day));
    }

    /** Whether a player is near enough to a town for a raid on it to be seen. */
    public static boolean watched(ServerLevel level, BlockPos center) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double dx = p.getX() - center.getX(), dz = p.getZ() - center.getZ();
            if (dx * dx + dz * dz <= WATCH_RANGE * WATCH_RANGE) return true;
        }
        return false;
    }

    /** Chunks around a town's centre whose air counts toward its raid pressure. */
    public static final int AIR_RADIUS = 4;

    private static ThreatPressure.TownThreat threat(ServerLevel level, SettlementData.Town t) {
        Settlement s = t.settlement;
        var pollution = ExileServices.pollution();
        double air = pollution.pressure(level, t.center, AIR_RADIUS);
        return new ThreatPressure.TownThreat(s.id, s.name, s.tier.ordinal(), s.population(), s.safety, air,
                pollution.evolution(level), s.riches(DailyTick.goods));
    }

    /** The act of the furthest-along player near a town (Exile Core's {@code Acts}): which of a force's kinds may come. */
    public static int act(ServerLevel level, BlockPos center) {
        int act = 0;
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - center.getX(), dz = p.getZ() - center.getZ();
            if (!p.isSpectator() && dx * dx + dz * dz <= WATCH_RANGE * WATCH_RANGE) act = Math.max(act, Acts.of(p));
        }
        return act;
    }

    /** Where a band or an invasion marches: the town's centre, or the polluter near it (the centre in clean air). */
    public static BlockPos marchTarget(ServerLevel level, BlockPos center, RaidTarget target) {
        if (target != RaidTarget.POLLUTER) return center;
        return ExileServices.pollution().polluter(level, center, AIR_RADIUS).orElse(center);
    }

    /**
     * Sends a band at a town now. Returns a line for the command, or empty on success. A new leader's band comes from
     * the {@link RaidForce} the town draws (biters over a smoky town), else the generic band; a returning leader keeps
     * its own.
     */
    public static Optional<Component> start(MinecraftServer server, RaidData data, SettlementData.Town town, long day) {
        if (data.active != null) return Optional.of(Component.translatable("commands.exile_legends.raid.busy"));
        ServerLevel level = level(server, town.dimension);
        if (level == null) return Optional.of(Component.translatable("commands.exile_legends.raid.no_level"));
        BlockPos drawn = muster(level, town.center);
        if (drawn == null) return Optional.of(Component.translatable("commands.exile_legends.raid.unloaded"));
        Settlement s = town.settlement;
        ThreatPressure.TownThreat threat = threat(level, town);
        int act = act(level, town.center);

        RaidLeader leader;
        boolean returning;
        Optional<RaidLeader> old = data.escapedFrom(s.id);
        if (old.isPresent() && FactionHooks.spares(server, s.id, old.get().force)) // a friendly town is spared (#1239)
            return Optional.of(Component.translatable("commands.exile_legends.raid.spared"));
        if (old.isPresent()) {
            leader = old.get();
            returning = true;
            UUID lairEntity = data.leaderEntities.remove(leader.id);
            if (lairEntity != null) {
                Entity e = level.getEntity(lairEntity);
                if (e != null) e.discard();
            }
            leader.ride();
        } else {
            leader = new RaidLeader(UUID.randomUUID(),
                    PeopleNames.peoples().person("raiders", Sex.ANY, RNG), s.id, s.name);
            leader.raidsLed = 1;
            leader.force = ForceHabits.choose(server, level, town, threat.pollution(), act).map(RaidForce::id).orElse("");
            returning = false;
            data.leaders.put(leader.id, leader);
        }
        Optional<RaidForce> force = RaidsInit.Forces.INSTANCE.get(leader.force);
        double pressure = RaidDirector.pressure(threat, TownPace.PACE, TownPace.get(server).tension(s.id));
        List<RaidRole> roles = RaidDirector.band(RaidDirector.bandSize(pressure), leader.trick);
        BlockPos weak = BandMuster.weakSide(level, town.center, roles, MUSTER, RNG); // the least-ready side (#1911)
        BlockPos muster = weak != null ? weak : drawn;
        RaidData.Active raid = new RaidData.Active(UUID.randomUUID(), leader.id, s.id, town.dimension,
                town.center.getX(), town.center.getY(), town.center.getZ());
        raid.startDay = day;
        BlockPos goal = marchTarget(level, town.center, force.map(RaidForce::target).orElse(RaidTarget.CENTRE));
        raid.targetX = goal.getX();
        raid.targetY = goal.getY();
        raid.targetZ = goal.getZ();

        Mob chief = spawnLeader(level, muster, leader, data, false, force, act);
        if (chief == null) return Optional.of(Component.translatable("commands.exile_legends.raid.unloaded"));
        // Over a heavily polluted town part of the band comes up out of the ground inside it (biters played for horror).
        int erupting = force.map(f -> f.erupting(roles.size(), threat.pollution(), act)).orElse(0);
        for (int i = 0; i < erupting; i++) erupt(server, level, raid, force.get(), act, leader.trick, goal, town.center, muster);
        // Each raider marches at its role's weak point on the muster's side, then on the goal (#1906).
        Map<RaidRole, BlockPos> aims = RaiderRoles.aims(level, town.center, muster);
        for (RaidRole role : roles.subList(0, roles.size() - erupting)) {
            BlockPos at = surface(level, muster.offset(RNG.nextInt(7) - 3, 0, RNG.nextInt(7) - 3));
            Mob m = spawnRaider(level, at, role, leader.trick, force, act, aims.get(role), goal);
            if (m == null) continue;
            m.getPersistentData().putUUID(RAID_TAG, raid.id);
            raid.band.add(m.getUUID());
        }
        raid.bandTotal = raid.band.size();
        data.active = raid;
        BandMuster.arrived(level, raid, town.center, muster, roles); // the post reads its side; the town goes to battle
        TownPace.get(server).blow(s.id, Blow.RAID, raid.id.toString());
        data.setDirty();

        RaidLine line = RaidLine.begun(leader, s.name, raid.bandTotal, returning, RaidDirector.cause(threat));
        ChronicleData.record(level, line.kind(), muster, line.args(), List.of(), true);
        level.playSound(null, muster, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64F, 1F);
        return Optional.empty();
    }

    /**
     * Queues one of the force's sappers (MineTorio's burrowers) to burst up near the band's goal ({@link Eruptions});
     * it joins the band when it comes up, and is dropped if the raid has ended by then.
     */
    private static void erupt(MinecraftServer server, ServerLevel level, RaidData.Active raid, RaidForce force, int act,
                              Trick trick, BlockPos goal, BlockPos center, BlockPos muster) {
        Optional<String> entity = force.raider(RaidRole.SAPPER, act, RNG);
        if (entity.isEmpty() || force.eruption().isEmpty()) return;
        UUID id = raid.id;
        Eruptions.schedule(level, id, entity.get(), goal, center, muster, force.eruption().get(), () -> {
            RaidData d = RaidData.get(server);
            return d.active != null && d.active.id.equals(id);
        }, m -> {
            RaidData d = RaidData.get(server);
            m.getPersistentData().putUUID(RAID_TAG, id);
            ward(m, trick);
            d.active.band.add(m.getUUID());
            d.active.bandTotal++;
            d.setDirty();
        });
    }

    /** A ticking spot on the surface {@link #MUSTER} blocks out from the centre, tried in eight directions. */
    private static BlockPos muster(ServerLevel level, BlockPos center) {
        double start = RNG.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 8; i++) {
            double a = start + i * Math.PI / 4;
            BlockPos p = new BlockPos(center.getX() + (int) (Math.cos(a) * MUSTER), center.getY(),
                    center.getZ() + (int) (Math.sin(a) * MUSTER));
            if (level.isPositionEntityTicking(p)) return surface(level, p);
        }
        return null;
    }

    private static BlockPos surface(ServerLevel level, BlockPos p) {
        return new BlockPos(p.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    /**
     * Spawns the leader's entity (a vindicator, or its force's leader at this act); its id is recorded first, so
     * {@link #onJoin} lets it in.
     */
    private static Mob spawnLeader(ServerLevel level, BlockPos at, RaidLeader leader, RaidData data, boolean atLair,
                                   Optional<RaidForce> force, int act) {
        Mob chief = force.flatMap(f -> f.leader(act)).map(id -> mob(level, id)).orElseGet(() -> EntityType.VINDICATOR.create(level));
        if (chief == null) return null;
        chief.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, RNG.nextFloat() * 360F, 0F);
        chief.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        chief.setCustomName(Component.literal(leader.name));
        chief.setCustomNameVisible(true);
        chief.setPersistenceRequired();
        chief.setDropChance(EquipmentSlot.MAINHAND, 0F);
        chief.getPersistentData().putUUID(LEADER_TAG, leader.id);
        if (atLair) chief.getPersistentData().putBoolean(LAIR_TAG, true);
        ward(chief, leader.trick);
        data.leaderEntities.put(leader.id, chief.getUUID());
        if (!level.addFreshEntity(chief)) {
            data.leaderEntities.remove(leader.id);
            return null;
        }
        return chief;
    }

    /**
     * A raider of a role: its force's kind at this act, else the generic band's vanilla mob. It marches at {@code aim}
     * (none: straight on) and then on {@code goal} by its role's goals (raids/roles, #1906). Public for their GameTest.
     */
    public static Mob spawnRaider(ServerLevel level, BlockPos at, RaidRole role, Trick trick,
                                  Optional<RaidForce> force, int act, BlockPos aim, BlockPos goal) {
        Mob kin = force.flatMap(f -> f.raider(role, act, RNG)).map(id -> mob(level, id)).orElse(null);
        EntityType<? extends Mob> type = switch (role) {
            case RANGED -> EntityType.SKELETON;
            case CLIMBER -> EntityType.SPIDER;
            case SAPPER -> EntityType.CREEPER;
            default -> EntityType.ZOMBIE;
        };
        Mob m = kin != null ? kin : type.create(level);
        if (m == null) return null;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, RNG.nextFloat() * 360F, 0F);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        if (m instanceof net.minecraft.world.entity.monster.Zombie z) z.setBaby(false);
        // A shield bearer turns shots from in front (RaiderRoles); a force's kind is its own armour.
        if (role == RaidRole.SHIELD && kin == null) m.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        for (EquipmentSlot slot : EquipmentSlot.values()) m.setDropChance(slot, 0F);
        ward(m, trick);
        RaiderRoles.give(m, role, aim, goal);
        level.addFreshEntityWithPassengers(m);
        return m;
    }

    /** A mob of this entity id, or null when the id names no registered mob. */
    private static Mob mob(ServerLevel level, String id) {
        return EntityType.byString(id).map(t -> t.create(level)).orElse(null) instanceof Mob m ? m : null;
    }

    private static void ward(Mob m, Trick trick) {
        if (trick == Trick.FIRE_WARD) {
            m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
        }
    }

    private static void check(MinecraftServer server, RaidData data, long day) {
        RaidData.Active raid = data.active;
        RaidLeader leader = data.leaders.get(raid.leader);
        ServerLevel level = level(server, raid.dimension);
        if (leader == null || level == null) {
            data.active = null;
            data.setDirty();
            return;
        }
        UUID chiefId = data.leaderEntities.get(leader.id);
        Entity chief = chiefId == null ? null : level.getEntity(chiefId);
        boolean leaderAlive = leader.status == RaidLeader.Status.RAIDING;
        int loadedAlive = 0;
        BlockPos center = new BlockPos(raid.centerX, raid.centerY, raid.centerZ);
        BlockPos goal = new BlockPos(raid.targetX, raid.targetY, raid.targetZ);
        for (UUID u : raid.band) {
            if (level.getEntity(u) instanceof Mob m && m.isAlive()) {
                loadedAlive++;
                // March on the town (or its polluter) when nobody is in reach.
                if (!RaiderRoles.marching(m) && m.getTarget() == null && m.distanceToSqr(goal.getX(), goal.getY(), goal.getZ()) > 16 * 16
                        && m.getNavigation().isDone()) {
                    m.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 1.0);
                }
            }
        }
        if (chief instanceof Mob c && c.isAlive() && c.getTarget() == null && c.getNavigation().isDone()) {
            c.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.9);
        }
        boolean dawn = !server.overworld().isNight() || day > raid.startDay + 1;
        RaidDirector.End end = RaidDirector.check(leaderAlive, chief != null && chief.isAlive(),
                Math.max(0, raid.bandTotal - raid.bandDead), raid.bandTotal, dawn);
        if (end == RaidDirector.End.NONE && chief == null && loadedAlive == 0 && Eruptions.pending(raid.id) == 0) {
            end = RaidDirector.End.BAND_FADED;
        }
        // Bounty Hunting's No Escape (#1501): a leader a hunter has pinned in the fight doesn't slip away.
        if (end == RaidDirector.End.LEADER_ESCAPED && chief != null && com.cybersicilian.exile_core.event.CrimeActs.pinned(chief)) {
            end = RaidDirector.End.NONE;
        }
        switch (end) {
            case NONE -> {
            }
            case LEADER_SLAIN -> finish(level, data, raid);
            case LEADER_ESCAPED, BAND_FADED -> {
                BlockPos at = chief != null ? chief.blockPosition() : center;
                if (chief != null) vanish(level, chief);
                int[] lair = RaidDirector.lair(raid.centerX, raid.centerZ, RNG);
                leader.escape(lair[0], lair[1]);
                data.leaderEntities.remove(leader.id);
                ChronicleData.record(level, "raid_escaped", at, Map.of("who", leader.name, "town", leader.townName,
                        "toward", compass(raid.centerX, raid.centerZ, lair[0], lair[1]),
                        "x", String.valueOf(lair[0]), "z", String.valueOf(lair[1]),
                        "trick", RaidLine.trick(leader.trick)), List.of(), true);
                finish(level, data, raid);
            }
        }
    }

    /** Ends the raid: what is left of the band slips away with its leader. */
    private static void finish(ServerLevel level, RaidData data, RaidData.Active raid) {
        for (UUID u : raid.band) {
            Entity e = level.getEntity(u);
            if (e != null && e.isAlive()) vanish(level, e);
        }
        data.active = null;
        data.setDirty();
        BandMuster.gone(level, raid.town); // the town's posts stand down
    }

    private static void vanish(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 12, 0.4, 0.6, 0.4, 0.02);
        e.discard();
    }

    // --- lairs ---

    private static void lairs(MinecraftServer server, RaidData data) {
        for (RaidLeader l : data.leaders.values()) {
            if (l.status != RaidLeader.Status.ESCAPED || !l.hasLair || l.lairBuilt) continue;
            Optional<SettlementData.Town> town = SettlementData.get(server).town(l.town);
            ServerLevel level = level(server, town.map(t -> t.dimension).orElse("minecraft:overworld"));
            if (level == null) continue;
            BlockPos probe = new BlockPos(l.lairX, level.getSeaLevel(), l.lairZ);
            boolean seen = false;
            for (ServerPlayer p : level.players()) {
                double dx = p.getX() - l.lairX, dz = p.getZ() - l.lairZ;
                if (!p.isSpectator() && dx * dx + dz * dz <= LAIR_SIGHT * LAIR_SIGHT) seen = true;
            }
            if (!seen || !level.isPositionEntityTicking(probe)) continue;
            BlockPos at = surface(level, probe);
            Optional<RaidForce> force = RaidsInit.Forces.INSTANCE.get(l.force);
            if (!force.flatMap(RaidForce::lair).map(lair -> nest(level, at, lair)).orElse(false)) camp(level, at);
            int act = act(level, at);
            Mob chief = spawnLeader(level, at.offset(2, 0, 2), l, data, true, force, act);
            if (chief == null) continue;
            if (chief instanceof PathfinderMob pm) pm.restrictTo(at, 12);
            for (RaidRole role : RaidDirector.band(2, l.trick)) {
                // Guards keep their role's verbs (a shield, a climb) but march nowhere: their goal is the lair itself.
                Mob guard = spawnRaider(level, surface(level, at.offset(RNG.nextInt(7) - 3, 0, RNG.nextInt(7) - 3)), role, l.trick,
                        force, act, null, at);
                if (guard != null) {
                    guard.getPersistentData().putUUID(LAIR_TAG + "_of", l.id);
                    guard.setPersistenceRequired();
                    if (guard instanceof PathfinderMob pm) pm.restrictTo(at, 12);
                }
            }
            l.lairBuilt = true;
            data.setDirty();
            ChronicleData.record(level, "raid_lair_found", at, Map.of("who", l.name, "town", l.townName), List.of(), false);
        }
    }

    /**
     * A force's own lair (#1277): its ground over the dirt round the middle and its core block there (for biters, a
     * MineTorio spawner, a real nest the player has to clear). False, and nothing placed, when the core isn't registered.
     */
    private static boolean nest(ServerLevel level, BlockPos at, RaidForce.Lair lair) {
        Optional<Block> core = block(lair.core());
        if (core.isEmpty()) return false;
        block(lair.ground()).ifPresent(ground -> {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz > 10) continue;
                    BlockPos below = surface(level, at.offset(dx, 0, dz)).below();
                    if (level.getBlockState(below).is(net.minecraft.tags.BlockTags.DIRT)) level.setBlock(below, ground.defaultBlockState(), 3);
                }
            }
        });
        place(level, at, core.get().defaultBlockState());
        return true;
    }

    static Optional<Block> block(String id) {
        ResourceLocation rl = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(rl);
    }

    /** A small camp: a ring of trodden earth, a fire, two log seats and a hide lean-to. Only replaces air and plants. */
    private static void camp(ServerLevel level, BlockPos at) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                BlockPos ground = surface(level, at.offset(dx, 0, dz)).below();
                if (level.getBlockState(ground).is(net.minecraft.tags.BlockTags.DIRT)) {
                    level.setBlock(ground, Blocks.COARSE_DIRT.defaultBlockState(), 3);
                }
            }
        }
        place(level, at, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        place(level, at.offset(2, 0, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        place(level, at.offset(-2, 0, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        for (int dx = -1; dx <= 1; dx++) {
            place(level, at.offset(dx, 0, -3), Blocks.SPRUCE_FENCE.defaultBlockState());
            place(level, at.offset(dx, 1, -3), Blocks.BROWN_WOOL.defaultBlockState());
            place(level, at.offset(dx, 1, -2), Blocks.BROWN_CARPET.defaultBlockState());
        }
        place(level, at.offset(0, 0, -2), Blocks.BARREL.defaultBlockState());
    }

    private static void place(ServerLevel level, BlockPos p, net.minecraft.world.level.block.state.BlockState state) {
        if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, state, 3);
    }

    // --- events ---

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        CompoundTag tag = dead.getPersistentData();
        RaidData data = RaidData.get(level.getServer());
        if (tag.hasUUID(LEADER_TAG)) {
            RaidLeader l = data.leaders.get(tag.getUUID(LEADER_TAG));
            if (l == null || l.status == RaidLeader.Status.DEAD) return;
            boolean atLair = tag.getBoolean(LAIR_TAG);
            l.die();
            data.leaderEntities.remove(l.id);
            data.setDirty();
            Entity killer = event.getSource().getEntity();
            List<UUID> people = killer instanceof Player p ? List.of(p.getUUID()) : List.of();
            String who = killer instanceof Player p ? Characters.name(p) : "the wilds";
            if (killer instanceof Player) {
                ItemStack trophy = new ItemStack(RaidsInit.RAIDER_TROPHY.get());
                trophy.set(RaidsInit.TROPHY.get(), new RaiderTrophyItem.Trophy(l.name, l.townName, l.trick.id(),
                        ChronicleData.day(level.getServer())));
                dead.spawnAtLocation(trophy);
                // Bounty Hunting (#1501): each escape it made raises the bounty; one run to ground at its lair escaped.
                // The killer's party near the body shares the bounty (docs/companies.md § The party).
                List<net.minecraft.server.level.ServerPlayer> hunters = killer instanceof net.minecraft.server.level.ServerPlayer sp
                        ? com.cybersicilian.exile_core.company.Fellows.partyNear(sp, dead.position(),
                                com.cybersicilian.exile_core.company.CompanyConfig.shareRange())
                        : List.of();
                if (hunters.isEmpty()) com.cybersicilian.exile_core.event.CrimeActs.bountyHunted((Player) killer, l.raidsLed - 1 + (atLair ? 1 : 0));
                for (Player hunter : hunters) com.cybersicilian.exile_core.event.CrimeActs.bountyHunted(hunter, l.raidsLed - 1 + (atLair ? 1 : 0));
            }
            ChronicleData.record(level, atLair ? "raid_leader_ended" : "raid_leader_slain", dead.blockPosition(),
                    Map.of("who", l.name, "by", who, "town", l.townName), people, true);
            return;
        }
        if (tag.hasUUID(RAID_TAG) && data.active != null && data.active.id.equals(tag.getUUID(RAID_TAG))) {
            RaidLeader l = data.leaders.get(data.active.leader);
            if (l != null) l.lost(cause(event.getSource()));
            data.active.bandDead++;
            data.setDirty();
        }
    }

    /** How far from a lair's middle its camp reaches (the camp is a ring of radius ~3; its guards keep within 12). */
    static final int CAMP_REACH = 8;

    /** Whether {@code e} marches in a raid band or leads one (Looting's Battlefield reaches its body, #1501). */
    public static boolean inBand(Entity e) {
        return e.getPersistentData().hasUUID(RAID_TAG) || e.getPersistentData().hasUUID(LEADER_TAG);
    }

    /**
     * Whether {@code pos} lies in a raid leader's built camp (for Core's Plundering and Arson, #1501): within
     * {@link #CAMP_REACH} of a built lair, in its town's dimension. The camp stays a camp after its leader falls.
     */
    public static boolean inLeaderCamp(ServerLevel level, BlockPos pos) {
        RaidData data = RaidData.get(level.getServer());
        String dim = level.dimension().location().toString();
        for (RaidLeader l : data.leaders.values()) {
            if (!l.hasLair || !l.lairBuilt) continue;
            double dx = pos.getX() - l.lairX, dz = pos.getZ() - l.lairZ;
            if (dx * dx + dz * dz > CAMP_REACH * CAMP_REACH) continue;
            String lairDim = SettlementData.get(level.getServer()).town(l.town).map(t -> t.dimension).orElse("minecraft:overworld");
            if (lairDim.equals(dim)) return true;
        }
        return false;
    }

    /** Whether an entity is a band member or a band's leader. */
    public static boolean raider(Entity e) {
        return e.getPersistentData().hasUUID(RAID_TAG) || e.getPersistentData().hasUUID(LEADER_TAG);
    }

    /** How a raider died, from its damage type. */
    static DeathCause cause(DamageSource s) {
        if (s.is(DamageTypeTags.IS_EXPLOSION)) return DeathCause.EXPLOSION;
        if (s.is(DamageTypeTags.IS_PROJECTILE)) return DeathCause.PROJECTILE;
        if (s.is(DamageTypeTags.IS_FIRE)) return DeathCause.FIRE;
        if (s.is(DamageTypeTags.IS_FALL)) return DeathCause.FALL;
        if (s.is(DamageTypeTags.IS_DROWNING)) return DeathCause.DROWNING;
        if (s.getEntity() != null) return DeathCause.MELEE;
        return DeathCause.OTHER;
    }

    /** Raiders saved in a chunk after their raid ended, and leaders who moved on, never come back from disk. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        CompoundTag tag = event.getEntity().getPersistentData();
        boolean leader = tag.hasUUID(LEADER_TAG), raider = tag.hasUUID(RAID_TAG), guard = tag.hasUUID(LAIR_TAG + "_of");
        if (!leader && !raider && !guard) return;
        RaidData data = RaidData.get(level.getServer());
        if (leader) {
            UUID expected = data.leaderEntities.get(tag.getUUID(LEADER_TAG));
            if (!event.getEntity().getUUID().equals(expected)) event.setCanceled(true);
        } else if (raider) {
            if (data.active == null || !data.active.id.equals(tag.getUUID(RAID_TAG))) event.setCanceled(true);
        } else {
            RaidLeader l = data.leaders.get(tag.getUUID(LAIR_TAG + "_of"));
            if (l == null || l.status != RaidLeader.Status.ESCAPED || !l.lairBuilt) event.setCanceled(true);
        }
    }

    // --- command ---

    /** {@code /legends raid <town>} (ops): sends a band at a town now, for testing. */
    public static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("legends").then(Commands.literal("raid").requires(s -> s.hasPermission(2))
                .then(Commands.argument("town", StringArgumentType.greedyString()).executes(c -> {
                    String name = StringArgumentType.getString(c, "town");
                    MinecraftServer server = c.getSource().getServer();
                    Optional<SettlementData.Town> town = find(SettlementData.get(server), name);
                    if (town.isEmpty()) {
                        c.getSource().sendFailure(Component.translatable("commands.exile_legends.raid.no_town", name));
                        return 0;
                    }
                    Optional<Component> problem = start(server, RaidData.get(server), town.get(), ChronicleData.day(server));
                    if (problem.isPresent()) {
                        c.getSource().sendFailure(problem.get());
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("commands.exile_legends.raid.sent",
                            town.get().settlement.name), true);
                    return 1;
                }))));
    }

    public static Optional<SettlementData.Town> find(SettlementData data, String name) {
        for (SettlementData.Town t : data.towns()) {
            if (t.settlement.name.equalsIgnoreCase(name.trim())) return Optional.of(t);
        }
        return Optional.empty();
    }

    // --- words ---

    private static String compass(int fromX, int fromZ, int toX, int toZ) {
        double a = Math.toDegrees(Math.atan2(toZ - fromZ, toX - fromX)); // 0 = east, 90 = south
        String[] dirs = {"east", "southeast", "south", "southwest", "west", "northwest", "north", "northeast"};
        int i = (int) Math.floorMod(Math.round(a / 45.0), 8L);
        return dirs[i];
    }

    public static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) return server.overworld();
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }
}
