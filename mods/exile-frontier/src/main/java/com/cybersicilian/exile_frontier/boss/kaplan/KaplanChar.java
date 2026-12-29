package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The char rule of Kaplan's floor (docs/bosses/23-kaplan.md § Summon and arena, the arena rule; #1942, not compiled):
 * while his fight is on, a block placed on the Span, the dais or over the Pit chars at once and crumbles {@link
 * KaplanActors#CHAR} ticks later, so nobody bridges a fallen bay or builds a pillar. Contraptions keep their honest
 * cost: a drill on a cart, carried in and run at a key, is allowed, and the rule takes only its scaffolding away. The
 * landing and the Bailey are free to build on. A charred block breaks at a touch, and the fight's end clears them all.
 */
final class KaplanChar {
    /** How far from a placed block a fighting Kaplan is looked for: his floor is 132 blocks long. */
    private static final double REACH = 140.0;

    private KaplanChar() {
    }

    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.isCanceled()) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (BlockSnapshot placed : multi.getReplacedBlockSnapshots()) charIfHis(level, placed.getPos());
        } else {
            charIfHis(level, event.getPos());
        }
    }

    /**
     * Masonry and timber can't be broken while he lives: on the Span, the dais and in the Pit only what a player placed
     * (charred already) comes away under a tool. Keys and clamp hearts are entities, and break as they always did.
     */
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        // A fire is always beaten out at a touch: the Dissonant Kiln's answer (KaplanKiln).
        if (event.getState().getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) return;
        for (KaplanEntity him : ArenaIndex.nearby(level, KaplanEntity.class, new AABB(pos).inflate(REACH),
                k -> k.isAlive() && k.fighting())) {
            if (!him.arena().chars(pos)) continue;
            if (!him.actors().charred.forget(pos)) event.setCanceled(true);
            return;
        }
    }

    private static void charIfHis(ServerLevel level, BlockPos pos) {
        for (KaplanEntity him : ArenaIndex.nearby(level, KaplanEntity.class, new AABB(pos).inflate(REACH),
                k -> k.isAlive() && k.fighting())) {
            if (!him.arena().chars(pos)) continue;
            him.actors().placed(level, pos.immutable());
            return;
        }
    }

    /** The block chars as it is set down: smoke and flakes, and the hiss of green wood on a fire. */
    static void scorch(ServerLevel level, BlockPos pos) {
        level.sendParticles(KaplanEntity.FX.get("char_flake"), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.4, 0.4,
                0.4, 0.02);
        level.sendParticles(KaplanEntity.FX.get("ash"), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.01);
        BossSound.play(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, "entity.kaplan.vent", SoundSource.BLOCKS, 0.6F, 1.6F);
    }

    /** A charred block's time is up (or the fight ended): it crumbles to ash, dropping nothing. */
    static void crumble(ServerLevel level, BlockPos pos, boolean early) {
        if (level.getBlockState(pos).isAir()) return;
        level.sendParticles(KaplanEntity.FX.get("ash"), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 14, 0.4, 0.4, 0.4, 0.02);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (!early) {
            BossSound.play(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, "entity.kaplan.slab_crumble", SoundSource.BLOCKS,
                    0.7F, 1.4F);
        }
    }
}
