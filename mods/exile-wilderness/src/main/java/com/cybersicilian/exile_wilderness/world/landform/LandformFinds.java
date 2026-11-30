package com.cybersicilian.exile_wilderness.world.landform;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;

/**
 * What a player can take from a microbiome besides its blocks (#788, #791): rockhounding specimens in a boulder's top
 * cracks, keyed by the boulder's stone, and critters for a terrarium by a fallen log. Both name plain ids, resolved when
 * the landform is placed, so a row may name another mod's block or mob and is skipped when that mod is absent.
 */
public record LandformFinds(Map<ResourceLocation, List<ResourceLocation>> specimens, float specimenChance,
                            List<ResourceLocation> critters, float critterChance) {
    public static final LandformFinds NONE = new LandformFinds(Map.of(), 0, List.of(), 0);

    public static final MapCodec<LandformFinds> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC.listOf()).optionalFieldOf("specimens", Map.of())
                    .forGetter(LandformFinds::specimens),
            Codec.floatRange(0, 1).optionalFieldOf("specimen_chance", 0f).forGetter(LandformFinds::specimenChance),
            ResourceLocation.CODEC.listOf().optionalFieldOf("critters", List.of()).forGetter(LandformFinds::critters),
            Codec.floatRange(0, 1).optionalFieldOf("critter_chance", 0f).forGetter(LandformFinds::critterChance)
    ).apply(i, LandformFinds::new));

    /** A specimen of {@code stone}, when this stone has any and the roll finds one. */
    Optional<BlockState> specimen(BlockState stone, RandomSource random) {
        List<ResourceLocation> ids = specimens.get(BuiltInRegistries.BLOCK.getKey(stone.getBlock()));
        if (ids == null || ids.isEmpty() || random.nextFloat() >= specimenChance) {
            return Optional.empty();
        }
        return BuiltInRegistries.BLOCK.getOptional(ids.get(random.nextInt(ids.size()))).map(Block::defaultBlockState);
    }

    /**
     * Maybe one critter on {@code ground}'s open top: it stays (persistent), so the log is where to look for it. Returns
     * whether one was placed.
     */
    boolean critter(WorldGenLevel level, RandomSource random, BlockPos ground) {
        if (critters.isEmpty() || random.nextFloat() >= critterChance) {
            return false;
        }
        BlockPos at = ground.above();
        if (!level.isEmptyBlock(at) || !level.isEmptyBlock(at.above())
                || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
            return false;
        }
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(critters.get(random.nextInt(critters.size())));
        Entity entity = type.map(t -> t.create(level.getLevel())).orElse(null);
        if (!(entity instanceof Mob mob)) {
            return false;
        }
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(at), MobSpawnType.CHUNK_GENERATION, null);
        mob.setPersistenceRequired();
        level.addFreshEntityWithPassengers(mob);
        return true;
    }
}
