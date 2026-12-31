package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;

/**
 * Raid leaders' lairs (split from {@link RaidManager}, #2308): an escaped leader with a lair builds it where a player
 * comes within sight, as its force's own nest or a small camp, with the leader and two guards kept to it; and whether a
 * spot lies in such a camp (Core's Plundering and Arson, #1501).
 */
public final class RaidLairs {
    /** A player this close to a lair finds the camp. */
    private static final double LAIR_SIGHT = 64;
    private static final Random RNG = new Random();

    private RaidLairs() {
    }

    /** Builds the lair of every escaped leader who has one, once a player comes within sight of it. */
    static void build(MinecraftServer server, RaidData data) {
        for (RaidLeader l : data.leaders.values()) {
            if (l.status != RaidLeader.Status.ESCAPED || !l.hasLair || l.deserted) continue;
            Optional<SettlementData.Town> town = SettlementData.get(server).town(l.town);
            ServerLevel level = RaidManager.level(server, town.map(t -> t.dimension).orElse("minecraft:overworld"));
            if (level == null) continue;
            BlockPos probe = new BlockPos(l.lairX, level.getSeaLevel(), l.lairZ);
            boolean seen = false, dreaded = false;
            for (ServerPlayer p : level.players()) {
                double dx = p.getX() - l.lairX, dz = p.getZ() - l.lairZ;
                if (p.isSpectator() || dx * dx + dz * dz > LAIR_SIGHT * LAIR_SIGHT) continue;
                if (l.lairBuilt && p.isAlive() && dx*dx+dz*dz <= 24*24)
                    com.cybersicilian.exile_core.skills.TownGossip.scout(p,l.id);
                seen = true;
                dreaded |= p.isAlive() && p.isPassenger() && CampCrimes.dreads(p, l.force);
            }
            if (!seen || l.lairBuilt && !dreaded || !level.isPositionEntityTicking(probe)) continue;
            if (l.lairBuilt) {
                // Another traveller already saw the camp. Evacuate only its own captain and guards.
                l.deserted=true;
                var id=data.leaderEntities.remove(l.id);
                if (id!=null && level.getEntity(id) instanceof Mob chief) chief.discard();
                var leaving=new java.util.ArrayList<Mob>();
                for (var e:level.getAllEntities()) {
                    if (!(e instanceof Mob guard)) continue;
                    var tag=guard.getPersistentData();
                    String key=RaidManager.LAIR_TAG+"_of";
                    if (tag.hasUUID(key) && l.id.equals(tag.getUUID(key))) leaving.add(guard);
                }
                leaving.forEach(Mob::discard);
                data.setDirty();
                continue;
            }
            BlockPos at = RaidManager.surface(level, probe);
            Optional<RaidForce> force = RaidsInit.Forces.INSTANCE.get(l.force);
            if (!force.flatMap(RaidForce::lair).map(lair -> nest(level, at, lair)).orElse(false)) camp(level, at);
            CampCrimes.raise(level, at, l.force); // the force's banner: Plundering's Trophy (#1553)
            if (dreaded) {
                // Dread Name (#1553): a plunderer this force has learnt to fear rides up, and the camp stands empty,
                // its fire lit and its store left. The leader is still at large and leads again.
                l.deserted=true;
                l.lairBuilt = true;
                data.setDirty();
                continue;
            }
            int act = RaidManager.act(level, at);
            Mob chief = RaidManager.spawnLeader(level, at.offset(2, 0, 2), l, data, true, force, act);
            if (chief == null) continue;
            if (chief instanceof PathfinderMob pm) pm.restrictTo(at, 12);
            for (RaidRole role : RaidDirector.band(2, l.trick)) {
                // Guards keep their role's verbs (a shield, a climb) but march nowhere: their goal is the lair itself.
                Mob guard = RaidManager.spawnRaider(level, RaidManager.surface(level, at.offset(RNG.nextInt(7) - 3, 0, RNG.nextInt(7) - 3)), role, l.trick,
                        force, act, null, at);
                if (guard != null) {
                    guard.getPersistentData().putUUID(RaidManager.LAIR_TAG + "_of", l.id);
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
                    BlockPos below = RaidManager.surface(level, at.offset(dx, 0, dz)).below();
                    if (level.getBlockState(below).is(net.minecraft.tags.BlockTags.DIRT)) level.setBlock(below, ground.defaultBlockState(), 3);
                }
            }
        });
        place(level, at, core.get().defaultBlockState());
        return true;
    }

    /** A registered block by id, or empty for a blank or unknown id. */
    static Optional<Block> block(String id) {
        ResourceLocation rl = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(rl);
    }

    /**
     * A small camp: a ring of trodden earth, a fire, two log seats and a hide lean-to. Only replaces air and plants. Also
     * an outrider's camp, once it is tailed home (#2185).
     */
    public static void camp(ServerLevel level, BlockPos at) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                BlockPos ground = RaidManager.surface(level, at.offset(dx, 0, dz)).below();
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
        place(level, at.offset(0, 0, -2), com.cybersicilian.exile_core.world.rewrite.LootHolds.forLoot(Blocks.BARREL.defaultBlockState())); // a find, not storage
    }

    private static void place(ServerLevel level, BlockPos p, net.minecraft.world.level.block.state.BlockState state) {
        if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, state, 3);
    }

    /** How far from a lair's middle its camp reaches (the camp is a ring of radius ~3; its guards keep within 12). */
    static final int CAMP_REACH = 8;

    /**
     * Whether {@code pos} lies in a raid leader's built camp (for Core's Plundering and Arson, #1501): within
     * {@link #CAMP_REACH} of a built lair, in its town's dimension. The camp stays a camp after its leader falls.
     */
    public static boolean inLeaderCamp(ServerLevel level, BlockPos pos) {
        return leaderOfCamp(level, pos).isPresent();
    }

    /** No structure lookup or chunk load for a camp already recorded in this world. */
    static Optional<BlockPos> nearestCamp(ServerLevel level,BlockPos at) {
        var data=RaidData.get(level.getServer());
        var towns=SettlementData.get(level.getServer());
        String dim=level.dimension().location().toString();
        return data.leaders.values().stream().filter(l->l.hasLair && l.lairBuilt)
                .filter(l->towns.town(l.town).map(t->t.dimension).orElse("minecraft:overworld").equals(dim))
                .map(l->new BlockPos(l.lairX,at.getY(),l.lairZ))
                .min(java.util.Comparator.comparingDouble(pos->pos.distSqr(at)));
    }

    /** The raid leader whose built camp {@code pos} lies in, alive or dead (the crime perks on camps, #1553). */
    public static Optional<RaidLeader> leaderOfCamp(ServerLevel level, BlockPos pos) {
        RaidData data = RaidData.get(level.getServer());
        String dim = level.dimension().location().toString();
        for (RaidLeader l : data.leaders.values()) {
            if (!l.hasLair || !l.lairBuilt) continue;
            double dx = pos.getX() - l.lairX, dz = pos.getZ() - l.lairZ;
            if (dx * dx + dz * dz > CAMP_REACH * CAMP_REACH) continue;
            String lairDim = SettlementData.get(level.getServer()).town(l.town).map(t -> t.dimension).orElse("minecraft:overworld");
            if (lairDim.equals(dim)) return Optional.of(l);
        }
        return Optional.empty();
    }

}
