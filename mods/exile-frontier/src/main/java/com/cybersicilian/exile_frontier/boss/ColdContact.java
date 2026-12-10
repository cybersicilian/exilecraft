package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
    /** Cold things in flight (a frost bolt, an ice shard) beside snowballs and thrown water, for {@link #near}. */
    public static final TagKey<EntityType<?>> PROJECTILES = TagKey.create(Registries.ENTITY_TYPE, ExileFrontier.id("quenching"));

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

    /**
     * Whether cold reaches a point in the air, a hot thing with no body of its own (a firework rotor): a cold fluid or
     * block within {@code reach}, or something cold in flight there (a snowball, a thrown bottle of water, anything in
     * {@link #PROJECTILES}). A cold thing in flight is spent on it and gone. Rain doesn't count here.
     */
    public static boolean near(ServerLevel level, Vec3 at, double reach) {
        AABB box = new AABB(at, at).inflate(reach);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (cold(level.getBlockState(pos))) return true;
        }
        List<Entity> flying = level.getEntities((Entity) null, box, ColdContact::coldInFlight);
        if (flying.isEmpty()) return false;
        flying.get(0).discard();
        return true;
    }

    private static boolean coldInFlight(Entity e) {
        if (e instanceof Snowball || e.getType().is(PROJECTILES)) return true;
        return e instanceof ThrownPotion potion && potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS,
                PotionContents.EMPTY).is(Potions.WATER);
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
