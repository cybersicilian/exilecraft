package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.factions.FactionHooks;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The world side of a {@link RaidForce}: where it comes from and what it leaves (#1284). A force with {@code biomes}
 * is drawn only by a town with one of them near it, on the surface or under it (the kobold warrens' swamps and caves);
 * a force with a {@code snare} lays it on the march, one per member, once the member is within {@link #LAY} blocks of
 * where the band is going. Friendly and allied towns are never drawn ({@link FactionHooks#spares}), nor a town that
 * hangs a war banner won from the force's faction (#1909).
 */
public final class ForceHabits {
    /** How far out from the centre the biomes are looked at (eight points on a ring, and the centre). */
    static final int SAMPLE = 48;
    /** How far below the surface the cave biomes are looked for. */
    static final int[] DEPTHS = {0, 24, 48};
    /** A member lays its snare when it is this close to the march target: round the town, not in the square. */
    static final int LAY = 32;
    /** Persistent-data key: this member has laid its snare. */
    static final String LAID = "exile_legends.snare_laid";

    private ForceHabits() {
    }

    /** The force a town draws: not one its standing spares, and only one whose ground is near. */
    static Optional<RaidForce> choose(MinecraftServer server, ServerLevel level, SettlementData.Town town, double pollution, int act) {
        List<RaidForce> open = RaidsInit.Forces.INSTANCE.all().stream()
                .filter(f -> !FactionHooks.spares(server, town.settlement.id, f.id()))
                // a war banner won from its faction's invasion hangs in the town: its bands keep away (#1909)
                .filter(f -> !com.cybersicilian.exile_legends.raids.invasion.WarBanners.stops(server, town.settlement.id, f.id()))
                // a camp banner of the force, hung by a plunderer with Trophy: it comes half as often (#1553)
                .filter(f -> !CampCrimes.wards(server, town.settlement.id, f.id()) || level.random.nextBoolean())
                .filter(f -> near(level, town.center, f.biomes())).toList();
        return RaidForce.choose(open, pollution, act);
    }

    /** Whether one of the biomes (ids or #tags; none means anywhere) is near a town, among loaded chunks. */
    public static boolean near(ServerLevel level, BlockPos center, List<String> biomes) {
        if (biomes.isEmpty()) return true;
        for (int i = -1; i < 8; i++) {
            int x = center.getX() + (i < 0 ? 0 : (int) (Math.cos(i * Math.PI / 4) * SAMPLE));
            int z = center.getZ() + (i < 0 ? 0 : (int) (Math.sin(i * Math.PI / 4) * SAMPLE));
            if (!level.hasChunkAt(new BlockPos(x, center.getY(), z))) continue;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            for (int d : DEPTHS) {
                if (matches(level.getBiome(new BlockPos(x, top - d, z)), biomes)) return true;
            }
        }
        return false;
    }

    static boolean matches(Holder<Biome> biome, List<String> biomes) {
        for (String b : biomes) {
            boolean tag = b.startsWith("#");
            ResourceLocation rl = ResourceLocation.tryParse(tag ? b.substring(1) : b);
            if (rl != null && (tag ? biome.is(TagKey.create(Registries.BIOME, rl)) : biome.is(rl))) return true;
        }
        return false;
    }

    /** Once a second: each member of a snare-laying band that has come close lays its snare where it stands. */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        RaidData data = RaidData.get(server);
        RaidData.Active raid = data.active;
        RaidLeader leader = raid == null ? null : data.leaders.get(raid.leader);
        ServerLevel level = raid == null ? null : RaidManager.level(server, raid.dimension);
        if (leader == null || level == null) return;
        Optional<Block> snare = RaidsInit.Forces.INSTANCE.get(leader.force).flatMap(RaidForce::snare).flatMap(RaidLairs::block);
        if (snare.isEmpty()) return;
        BlockPos goal = new BlockPos(raid.targetX, raid.targetY, raid.targetZ);
        for (UUID u : raid.band) {
            if (level.getEntity(u) instanceof Mob m && m.isAlive() && m.getTarget() == null
                    && !m.getPersistentData().getBoolean(LAID) && m.blockPosition().closerThan(goal, LAY)) {
                lay(level, m, snare.get());
            }
        }
    }

    /** Lays the snare at the member's feet if the spot takes it; otherwise it tries again on the next step. */
    static boolean lay(ServerLevel level, Mob m, Block snare) {
        BlockPos at = m.blockPosition();
        BlockState s = snare.defaultBlockState();
        if (!level.getBlockState(at).canBeReplaced() || !level.getFluidState(at).isEmpty() || !s.canSurvive(level, at)) return false;
        level.setBlockAndUpdate(at, s);
        m.getPersistentData().putBoolean(LAID, true);
        return true;
    }
}
