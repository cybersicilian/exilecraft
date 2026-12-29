package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Two offset heels. The far edge of each ribbon becomes the near edge at the crown. */
final class TwistedArch {
    private TwistedArch() {}
    static final Map<BlockPos, Block> FRAME = frame();

    private static Map<BlockPos, Block> frame() {
        Map<BlockPos, Block> stones = new LinkedHashMap<>();
        for (int side : new int[] {-1, 1}) {
            int[][] path = {{2,0,1},{2,1,1},{2,1,0},{2,2,0},{2,3,0},{2,3,-1},{2,4,-1},{1,4,-1},{1,5,-1},{1,5,0}};
            for (int i = 0; i < path.length; i++) {
                int[] point = path[i];
                stones.put(new BlockPos(side * point[0], point[1], side * point[2]),
                        switch (i) {
                            case 0, 6 -> Blocks.CHISELED_POLISHED_BLACKSTONE;
                            case 2, 8 -> Blocks.CRYING_OBSIDIAN;
                            case 4, 9 -> Blocks.OXIDIZED_COPPER;
                            default -> Blocks.POLISHED_BLACKSTONE_BRICKS;
                        });
            }
        }
        stones.put(new BlockPos(0,5,0), Blocks.CHISELED_TUFF_BRICKS);
        stones.put(new BlockPos(0,4,0), Blocks.OCHRE_FROGLIGHT);
        stones.put(new BlockPos(0,3,0), Blocks.POINTED_DRIPSTONE);
        return Map.copyOf(stones);
    }

    static void raise(ServerLevel level, BlockPos base) {
        FRAME.forEach((pos, block) -> {
            var state = block.defaultBlockState();
            if (block == Blocks.POINTED_DRIPSTONE) state = state.setValue(
                    net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, net.minecraft.core.Direction.DOWN);
            level.setBlock(base.offset(pos), state, Block.UPDATE_CLIENTS);
        });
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

    static void look(ServerLevel level, HouseData data) {
        if (data.arch == null) {
            // Try one unobserved column per traveller every four seconds, never generating a chunk.
            if (level.getGameTime() % 80 != 0) return;
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || p instanceof net.neoforged.neoforge.common.util.FakePlayer) continue;
                int x = p.chunkPosition().x + level.random.nextInt(9) - 4;
                int z = p.chunkPosition().z + level.random.nextInt(9) - 4;
                if (Math.abs(x * 16 + 8 - level.getSharedSpawnPos().getX())
                        + Math.abs(z * 16 + 8 - level.getSharedSpawnPos().getZ()) < 512 || !level.hasChunk(x, z)) continue;
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        new BlockPos(x * 16 + 8, 0, z * 16 + 8));
                if (level.players().stream().anyMatch(other -> other.distanceToSqr(at.getCenter()) < 40 * 40)) continue;
                if (level.getChunkAt(at).getInhabitedTime() > 600 || !fits(level, at)) continue;
                raise(level, at);
                data.arch = at;
                data.setDirty();
                break;
            }
        }
        BlockPos at = data.arch;
        if (at == null) return;
        if (level.isLoaded(at)) breathe(level, at);
        // A crouching clock-bearer sees a line of sparks, even across unloaded chunks.
        for (ServerPlayer p : level.players()) {
            if (!p.isShiftKeyDown() || !p.isHolding(Items.CLOCK)) continue;
            var dir = at.getCenter().subtract(p.position()).multiply(1, 0, 1).normalize();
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
