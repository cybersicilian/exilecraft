package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.FrogVariant;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * A tree frog (#1779): vanilla's frog, small, with three variants of its own by climate (green, grey in the cold,
 * red-eyed in the heat), in wet woods. It doesn't breed: vanilla's spawn hatches vanilla's tadpoles. Like every frog
 * it calls when a storm is on its way ({@link FrogCalls}).
 */
public class TreeFrog extends Frog {
    public static final DeferredRegister<FrogVariant> VARIANTS = DeferredRegister.create(Registries.FROG_VARIANT, ExileWilderness.MODID);
    public static final DeferredHolder<FrogVariant, FrogVariant> GREEN = variant("green_tree_frog");
    public static final DeferredHolder<FrogVariant, FrogVariant> GREY = variant("grey_tree_frog");
    public static final DeferredHolder<FrogVariant, FrogVariant> RED_EYED = variant("red_eyed_tree_frog");

    public TreeFrog(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        setVariant(GREEN);
    }

    private static DeferredHolder<FrogVariant, FrogVariant> variant(String id) {
        return VARIANTS.register(id, () -> new FrogVariant(ExileWilderness.id("textures/entity/frog/" + id + ".png")));
    }

    public static boolean checkSpawnRules(EntityType<TreeFrog> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.FROGS_SPAWNABLE_ON) || below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS)) && isBrightEnoughToSpawn(level, pos);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        Holder<Biome> biome = level.getBiome(blockPosition());
        setVariant(biome.is(BiomeTags.SPAWNS_COLD_VARIANT_FROGS) ? GREY : biome.is(BiomeTags.SPAWNS_WARM_VARIANT_FROGS) ? RED_EYED : GREEN);
        return data;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return WildSounds.TREE_FROG.get();
    }

    @Override
    public float getVoicePitch() {
        return 1.0F + (random.nextFloat() - random.nextFloat()) * 0.15F;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }
}
