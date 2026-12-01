package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;

/**
 * "Cold reached it", tested as a condition so any system can make it true (#1130): a cold fluid or a cold block in
 * the entity's box (water from a bucket, a sluice, a Create pipe or spout, an Ars water glyph; ice, snow, powder
 * snow), rain, freezing ticks (powder snow, frost spells), or a hit of cold damage or a snowball. What counts is data:
 * the {@code exile_frontier:quenching} fluid, block and damage type tags. Hot things call {@link #touching} each tick
 * and {@link #boilOff} when the cold does its work, so a bucket is one douse, not a standing pool.
 */
public final class ColdContact {
    public static final TagKey<Fluid> FLUIDS = TagKey.create(Registries.FLUID, ExileFrontier.id("quenching"));
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, ExileFrontier.id("quenching"));
    public static final TagKey<DamageType> DAMAGE = TagKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id("quenching"));

    private ColdContact() {
    }

    /** Whether something cold touches {@code entity} now. */
    public static boolean touching(Entity entity) {
        if (entity.isInWaterRainOrBubble() || entity.getTicksFrozen() > 0) {
            return true;
        }
        ServerLevel level = (ServerLevel) entity.level();
        for (BlockPos pos : cells(entity)) {
            if (cold(level.getBlockState(pos))) {
                return true;
            }
        }
        return false;
    }

    /** Whether a hit is cold: a cold damage type, or a snowball. */
    public static boolean cold(DamageSource source) {
        return source.is(DAMAGE) || source.getDirectEntity() instanceof Snowball;
    }

    /** The cold turns to steam: cold fluids and blocks in the entity's box go (waterlogging drains), frost thaws. */
    public static void boilOff(Entity entity) {
        ServerLevel level = (ServerLevel) entity.level();
        for (BlockPos pos : cells(entity)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BLOCKS) || state.getBlock() instanceof LiquidBlock && state.getFluidState().is(FLUIDS)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } else if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) {
                level.setBlock(pos, state.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            }
        }
        entity.setTicksFrozen(0);
    }

    private static boolean cold(BlockState state) {
        return state.is(BLOCKS) || state.getFluidState().is(FLUIDS);
    }

    /** The cells of the entity's box, reaching a little below its feet so ice or a puddle it stands on counts. */
    private static Iterable<BlockPos> cells(Entity entity) {
        AABB b = entity.getBoundingBox();
        return BlockPos.betweenClosed(BlockPos.containing(b.minX, b.minY - 0.1, b.minZ),
                BlockPos.containing(b.maxX, b.maxY, b.maxZ));
    }
}
