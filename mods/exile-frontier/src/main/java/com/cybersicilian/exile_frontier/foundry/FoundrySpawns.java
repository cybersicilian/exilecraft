package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Foundry keeps its own spawns, as its stone forbids the world's: every few seconds, for each player inside its
 * bounds, it tops the area up to a handful of guardians, deeper levels sending harder ones, and to a few dwellers,
 * the small life that makes it a lived-in place (DESIGN-CALLS § The Foundry, vibrant at every level).
 *
 * <p>Who comes is data: {@link FoundrySpawnTable}, by level. The guardians are chosen by verb from mobs the pack has
 * (#56): upper halls a walker, a wall-phaser, a blinking caster and a key carrier with a Cast Key in hand; deep halls
 * armoured dead and casters. Guardians carry the {@code exile_frontier.foundry} tag, dwellers
 * {@code exile_frontier.foundry_dweller}.
 */
public final class FoundrySpawns {
    static final String TAG = "exile_frontier.foundry";
    static final int RADIUS = FoundryLabyrinth.SPAN;
    static final int CAP = 5;
    static final String DWELLER_TAG = "exile_frontier.foundry_dweller";
    static final int DWELLER_CAP = 3;

    private FoundrySpawns() {
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 80 != 0) {
            return;
        }
        FoundryData town = FoundryData.get(level.getServer());
        if (!town.foundryBuilt() || town.foundryTop() == town.foundryBottom()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator()) {
                continue;
            }
            BlockPos at = player.blockPosition();
            if (Math.abs(at.getX()) > RADIUS || Math.abs(at.getZ()) > RADIUS
                    || at.getY() > town.foundryTop() || at.getY() < town.foundryBottom()
                    || ColdRoom.inside(level.getServer(), player.position())) { // the Archon's room keeps no guardians
                continue;
            }
            // Any Mob: Iron's casters are pathfinders, and the tag already picks out the guardians.
            int near = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0),
                    m -> m.getTags().contains(TAG)).size();
            if (near < CAP) {
                trySpawn(level, player, at, town, false, CAP - near);
            }
            int life = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0),
                    m -> m.getTags().contains(DWELLER_TAG)).size();
            if (life < DWELLER_CAP) {
                trySpawn(level, player, at, town, true, DWELLER_CAP - life);
            }
        }
    }

    private static void trySpawn(ServerLevel level, ServerPlayer player, BlockPos at, FoundryData town, boolean dweller, int capacity) {
        int keeperFloor = town.keeperPos().getY() - 1;
        boolean deep = at.getY() <= keeperFloor + 2;
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            int dist = 8 + level.random.nextInt(12);
            BlockPos p = at.offset((int) (Math.cos(angle) * dist), level.random.nextInt(5) - 2,
                    (int) (Math.sin(angle) * dist));
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()
                    || !level.getBlockState(p.below()).isSolidRender(level, p.below())
                    || seen(level, player, p)) {
                continue;
            }
            String depth = deep ? FoundrySpawnTable.DEEP : FoundrySpawnTable.UPPER;
            FoundrySpawnTable.Entry entry;
            if (dweller) {
                entry = FoundrySpawnTable.dweller(depth, level.random);
            } else {
                boolean starfall = com.cybersicilian.exile_core.progress.Acts.of(player) >= 8;
                String roomKey = roomRoster(level, p);
                entry = null;
                if (roomKey != null && level.random.nextInt(100) < 60) {
                    entry = FoundrySpawnTable.pick(roomKey, level.random);
                }
                if (entry == null && starfall) {
                    entry = FoundrySpawnTable.pick(deep ? FoundrySpawnTable.DEEP_STARFALL : FoundrySpawnTable.UPPER_STARFALL,
                            level.random);
                }
                if (entry == null) {
                    entry = FoundrySpawnTable.pick(depth, level.random);
                }
            }
            if (entry == null) {
                return;
            }
            // A group is one roster roll, bounded by the same local population cap. Do not
            // turn a swarm into a lone mob just because the area is nearly full.
            if (entry.group() > 1 && capacity < 2) {
                return;
            }
            int count = Math.min(entry.group(), capacity);
            for (int member = 0; member < count; member++) {
                BlockPos spawn = member == 0 ? p : p.offset(level.random.nextInt(5) - 2, 0,
                        level.random.nextInt(5) - 2);
                if (!level.getBlockState(spawn).isAir() || !level.getBlockState(spawn.above()).isAir()
                        || !level.getBlockState(spawn.below()).isSolidRender(level, spawn.below())
                        || seen(level, player, spawn)) {
                    continue;
                }
                Entity mob = entry.type().spawn(level, spawn, MobSpawnType.STRUCTURE);
                if (mob != null) {
                    mob.addTag(dweller ? DWELLER_TAG : TAG);
                    entry.arm(mob);
                }
            }
            return;
        }
    }

    /** Identifies a room-kind roster from local Foundry furnishings around {@code p} (#1198), or null for default. */
    @org.jetbrains.annotations.Nullable
    private static String roomRoster(ServerLevel level, BlockPos p) {
        int bones = 0, bars = 0, lava = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx += 2) {
            for (int dz = -3; dz <= 3; dz += 2) {
                for (int dy = -1; dy <= 2; dy++) {
                    var state = level.getBlockState(m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz));
                    if (state.is(net.minecraft.world.level.block.Blocks.BONE_BLOCK)
                            || state.is(net.minecraft.world.level.block.Blocks.SKELETON_SKULL)
                            || state.is(net.minecraft.world.level.block.Blocks.SKELETON_WALL_SKULL)) {
                        bones++;
                    } else if (state.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) {
                        bars++;
                    } else if (state.is(net.minecraft.world.level.block.Blocks.LAVA)
                            || state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) {
                        lava++;
                    }
                }
            }
        }
        if (bones >= 2) return FoundrySpawnTable.OSSUARY;
        if (bars >= 3) return FoundrySpawnTable.CELLS;
        if (lava >= 2) return FoundrySpawnTable.FORGE;
        return null;
    }

    /** Guardians appear out of sight, round a corner or behind a wall, never in plain view. */
    private static boolean seen(ServerLevel level, ServerPlayer player, BlockPos p) {
        Vec3 target = new Vec3(p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5);
        return level.clip(new ClipContext(player.getEyePosition(), target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }
}
