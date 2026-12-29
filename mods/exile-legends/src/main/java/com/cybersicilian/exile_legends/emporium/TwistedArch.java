package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Two offset heels. The far edge of each ribbon becomes the near edge at the crown. */
final class TwistedArch {
    private TwistedArch() {}
    // Keep old states solely to identify our own blocks in pre-refit worlds.
    record Stone(Block old, Supplier<Block> material) {}

    static final Map<BlockPos, Stone> FRAME = frame();

    private static Map<BlockPos, Stone> frame() {
        Map<BlockPos, Stone> stones = new LinkedHashMap<>();
        for (int side : new int[] {-1, 1}) {
            int[][] path = {{2,0,1},{2,1,1},{2,1,0},{2,2,0},{2,3,0},{2,3,-1},{2,4,-1},{1,4,-1},{1,5,-1},{1,5,0}};
            for (int i = 0; i < path.length; i++) {
                int[] point = path[i];
                stones.put(new BlockPos(side * point[0], point[1], side * point[2]),
                        switch (i) {
                            case 0, 6 -> new Stone(Blocks.CHISELED_POLISHED_BLACKSTONE, FrontierRegistries.CHISELED_FOUNDRY_STONE);
                            case 2, 8 -> new Stone(Blocks.CRYING_OBSIDIAN, FrontierRegistries.CHISELED_FORGE_STONE);
                            case 4, 9 -> new Stone(Blocks.OXIDIZED_COPPER, FrontierRegistries.BELLBRONZE_BLOCK);
                            default -> new Stone(Blocks.POLISHED_BLACKSTONE_BRICKS, FrontierRegistries.FOUNDRY_BRICKS);
                        });
            }
        }
        stones.put(new BlockPos(0,5,0), new Stone(Blocks.CHISELED_TUFF_BRICKS, FrontierRegistries.FORGE_TILES));
        stones.put(new BlockPos(0,4,0), new Stone(Blocks.OCHRE_FROGLIGHT, HouseFitting.LAMP::block));
        stones.put(new BlockPos(0,3,0), new Stone(Blocks.POINTED_DRIPSTONE, HouseFitting.PENDULUM::block));
        return Map.copyOf(stones);
    }

    static void raise(ServerLevel level, BlockPos base) {
        FRAME.forEach((offset, stone) -> level.setBlock(base.offset(offset),
                stone.material.get().defaultBlockState(), Block.UPDATE_CLIENTS));
    }

    private static void refit(ServerLevel level, HouseData data) {
        FRAME.forEach((offset, stone) -> {
            BlockPos at = data.arch.offset(offset);
            if (level.getBlockState(at).is(stone.old))
                level.setBlock(at, stone.material.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        data.archUpgraded = true;
        data.setDirty();
    }

    /** Look only in loaded countryside. No terrain, fluid, wood, construction or block entity is replaced. */
    static boolean fits(ServerLevel level, BlockPos base) {
        if (level.isOutsideBuildHeight(base.above(5))) return false;
        for (BlockPos foot : BlockPos.betweenClosed(base.offset(-2,0,-1), base.offset(2,0,1))) {
            if (!level.getWorldBorder().isWithinBounds(foot)) return false;
            var ground = level.getBlockState(foot.below());
            if (!ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.PODZOL) && !ground.is(Blocks.MOSS_BLOCK)) return false;
            for (int dy = 0; dy <= 5; dy++) {
                var state = level.getBlockState(foot.above(dy));
                if (!state.isAir() && !state.is(Blocks.SHORT_GRASS)) return false;
            }
        }
        return SettlementData.get(level.getServer()).nearest(level, base, 128).isEmpty();
    }

    private static boolean bearing(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer)
                && p.isShiftKeyDown() && p.isHolding(Items.CLOCK);
    }

    /** No chunk generation. Test the whole footprint before placing the first stone. */
    private static BlockPos site(ServerLevel level, BlockPos column, boolean summoned) {
        if (!level.hasChunk((column.getX() - 2) >> 4, (column.getZ() - 1) >> 4)
                || !level.hasChunk((column.getX() + 2) >> 4, (column.getZ() + 1) >> 4)
                || !level.hasChunk((column.getX() + 2) >> 4, (column.getZ() - 1) >> 4)
                || !level.hasChunk((column.getX() - 2) >> 4, (column.getZ() + 1) >> 4)) return null;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        int clearance = summoned ? 12 : 40;
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at.getCenter()) < clearance * clearance) return null;
        if (!summoned && level.getChunkAt(at).getInhabitedTime() > 600) return null;
        return fits(level, at) ? at : null;
    }

    private static BlockPos wander(ServerLevel level) {
        if (level.getGameTime() % 80 != 0) return null;
        BlockPos spawn = level.getSharedSpawnPos();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p instanceof FakePlayer) continue;
            int x = (p.chunkPosition().x + level.random.nextInt(9) - 4) * 16 + 8;
            int z = (p.chunkPosition().z + level.random.nextInt(9) - 4) * 16 + 8;
            if (Math.abs(x - spawn.getX()) + Math.abs(z - spawn.getZ()) < 512) continue;
            BlockPos at = site(level, new BlockPos(x, 0, z), false);
            if (at != null) return at;
        }
        return null;
    }

    static void look(ServerLevel level, HouseData data) {
        if (data.arch == null) {
            var bearer = level.players().stream().filter(TwistedArch::bearing).findFirst().orElse(null);
            BlockPos at;
            if (bearer == null) {
                at = wander(level);
            } else {
                Direction facing = bearer.getDirection();
                if (!level.getWorldBorder().isWithinBounds(bearer.blockPosition().relative(facing, 64)))
                    facing = facing.getOpposite();
                at = data.search.seek(bearer.blockPosition(), facing, column -> site(level, column, true));
            }
            if (at != null) {
                raise(level, at);
                data.arch = at;
                data.archUpgraded = true;
                data.setDirty();
            }
        }
        if (data.arch != null && level.isLoaded(data.arch)) {
            if (!data.archUpgraded) refit(level, data);
            breathe(level, data.arch);
        }
        BlockPos target = data.arch != null ? data.arch : data.search.aim();
        if (target == null) return;
        for (ServerPlayer p : level.players()) {
            if (!bearing(p)) continue;
            Vec3 dir = target.getCenter().subtract(p.position()).multiply(1, 0, 1).normalize();
            for (int n = 1; n <= 5; n++) {
                var dot = p.position().add(dir.scale(n * 0.7));
                level.sendParticles(p, ParticleTypes.WAX_ON, false, dot.x, dot.y + 0.6, dot.z, 1, 0, 0, 0, 0);
            }
        }
    }

    static void breathe(ServerLevel level, BlockPos at) {
        double phase = level.getGameTime() / 12.0;
        for (int n = 0; n < 7; n++) {
            double t = phase + n * 0.52;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX() + 0.5 + Math.cos(t),
                    at.getY() + n * 0.45, at.getZ() + 0.5 + Math.sin(t) * 0.5, 1, 0, 0, 0, 0);
        }
    }

    static boolean touches(BlockPos base, BlockPos target) {
        return base != null && (FRAME.containsKey(target.subtract(base)) || target.equals(base.below()));
    }
}
