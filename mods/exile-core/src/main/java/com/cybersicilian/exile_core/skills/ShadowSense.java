package com.cybersicilian.exile_core.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;

/** Light-sensitive watchers and the capital's rod-and-slab sundial share the same shadow rule. */
public final class ShadowSense {
    private static final TagKey<EntityType<?>> WARY = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_core", "light_wary"));
    private static final DustParticleOptions SHADE = new DustParticleOptions(new Vector3f(.12f, .12f, .17f), .6f);

    private ShadowSense() {}

    public static boolean unmarked(LivingEntity watcher, Player subject) {
        return watcher.getType().is(WARY) && FeatKit.feat(subject, "no_shadow");
    }

    static void dial(ServerPlayer p) {
        if (p.tickCount % 10 != 0 || !p.onGround() || p.isSpectator() || p.isInvisible()
                || FeatKit.feat(p, "no_shadow")) return;
        var level = p.serverLevel();
        var foot = p.getOnPos();
        if (!level.getBlockState(foot).is(Blocks.SMOOTH_STONE_SLAB)
                || !level.canSeeSky(foot.above()) || level.isRainingAt(foot.above())) return;
        for (BlockPos center : BlockPos.betweenClosed(foot.offset(-1, 0, -1), foot.offset(1, 0, 1))) {
            if (!level.hasChunkAt(center) || !level.getBlockState(center).is(Blocks.CHISELED_STONE_BRICKS)
                    || !level.getBlockState(center.above()).is(Blocks.LIGHTNING_ROD)) continue;
            var sky = FeatSky.view(p, 0);
            if (sky == null || sky.sun().y() <= 0) return;
            var sun = sky.sun();
            double scale = Math.min(1.8 / sun.y(), 2.8);
            for (int i = 1; i <= 6; i++) {
                double x = p.getX() - sun.x() * scale * i / 6;
                double z = p.getZ() - sun.z() * scale * i / 6;
                var tile = BlockPos.containing(x, foot.getY(), z);
                if (!tile.closerThan(center, 1.5) || !level.hasChunkAt(tile)
                        || !level.getBlockState(tile).is(Blocks.SMOOTH_STONE_SLAB)) break;
                level.sendParticles(SHADE, x, p.getY() + .025, z, 1, 0, 0, 0, 0);
            }
            return;
        }
    }
}
