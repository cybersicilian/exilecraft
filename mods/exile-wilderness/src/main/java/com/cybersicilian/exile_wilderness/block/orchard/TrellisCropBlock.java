package com.cybersicilian.exile_wilderness.block.orchard;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A trellis crop (#2521): a fruiting vine (HarvestCraft 2's pepper, vanilla and passion fruit) planted from a cutting on
 * farmland. It grows as any crop to {@link #CLIMB_AGE}, then only with something to climb: a block in
 * {@code #exile_wilderness:trellises} (a fence, wall, rope, chain, bars or scaffolding) beside it or over it. Ripe, it is
 * picked by hand (use, any hand): its harvest table ({@code exile_wilderness:harvest/<id>}) drops the fruit and the vine
 * falls back to {@link #REGROW_AGE}, to fruit again; a perennial, unlike a field crop. Broken, it gives its cutting
 * back (and its fruit when ripe). Its season is Serene Seasons' (block tag summer_crops). Farming XP for picking comes
 * from Exile Core's skill_xp data ({@code "use": {"age": "7"}}).
 */
public class TrellisCropBlock extends CropBlock {
    public static final TagKey<Block> TRELLISES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "trellises"));
    /** The last age a vine reaches with nothing to climb. */
    public static final int CLIMB_AGE = 3;
    /** The age a picked vine falls back to. */
    public static final int REGROW_AGE = 5;

    private final Supplier<? extends Item> cutting;
    private final ResourceKey<LootTable> harvest;

    public TrellisCropBlock(Supplier<? extends Item> cutting, String id, Properties properties) {
        super(properties);
        this.cutting = cutting;
        this.harvest = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "harvest/" + id));
    }

    /** Trellis crops are made in code ({@link OrchardBlocks}); this codec only names the type and loses the cutting. */
    public static final MapCodec<TrellisCropBlock> CODEC =
            simpleCodec(p -> new TrellisCropBlock(() -> Items.WHEAT_SEEDS, "none", p));

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return cutting.get();
    }

    /** Something to climb beside the vine or over it. */
    public static boolean supported(BlockGetter level, BlockPos pos) {
        if (level.getBlockState(pos.above()).is(TRELLISES)) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(TRELLISES)) return true;
        }
        return false;
    }

    /** The age a vine may grow to here: the top with a trellis, {@link #CLIMB_AGE} without. */
    public int ceiling(BlockGetter level, BlockPos pos) {
        return supported(level, pos) ? getMaxAge() : CLIMB_AGE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (getAge(state) >= ceiling(level, pos)) return;
        super.randomTick(state, level, pos, random);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return getAge(state) < ceiling(level, pos);
    }

    @Override
    public void growCrops(Level level, BlockPos pos, BlockState state) {
        int age = Math.min(getAge(state) + getBonemealAgeIncrease(level), ceiling(level, pos));
        level.setBlock(pos, getStateForAge(age), Block.UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!isMaxAge(state)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            LootTable table = server.getServer().reloadableRegistries().getLootTable(harvest);
            LootParams params = new LootParams.Builder(server)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.BLOCK_STATE, state)
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.BLOCK);
            table.getRandomItems(params).forEach(stack -> popResource(server, pos, stack));
            server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F,
                    0.8F + server.random.nextFloat() * 0.4F);
            server.setBlock(pos, getStateForAge(REGROW_AGE), Block.UPDATE_ALL);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
