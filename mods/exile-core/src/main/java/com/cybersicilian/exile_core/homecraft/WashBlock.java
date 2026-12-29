package com.cybersicilian.exile_core.homecraft;

import com.cybersicilian.exile_core.body.Grime;
import com.cybersicilian.exile_core.body.continence.ExileContinence;
import com.cybersicilian.exile_core.world.capture.CaptureBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One bottle per wash. Never classify as a free RoomUses sink, even in a bathroom. */
public final class WashBlock extends Block {
    static final IntegerProperty WATER = IntegerProperty.create("level", 0, 3);
    private static final MapCodec<WashBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.fieldOf("plumbed").forGetter(b -> b.plumbed), propertiesCodec()).apply(i, WashBlock::new));
    private final boolean plumbed;

    WashBlock(boolean plumbed, Properties props) {
        super(props);
        this.plumbed = plumbed;
        registerDefaultState(defaultBlockState().setValue(WATER, 0));
    }

    @Override protected MapCodec<WashBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(WATER); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return box(1, 0, 1, 15, 14, 15);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level level, BlockPos pos,
            Player p, InteractionHand hand, BlockHitResult hit) {
        int water = s.getValue(WATER);
        ItemStack empty;
        boolean bottle = held.is(Items.POTION) && held.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
        if (bottle) empty = new ItemStack(Items.GLASS_BOTTLE);
        else if (held.is(Items.WATER_BUCKET)) empty = new ItemStack(Items.BUCKET);
        else if (BuiltInRegistries.ITEM.getKey(held.getItem()).toString().equals("meadow:wooden_water_bucket"))
            empty = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("meadow:wooden_bucket")));
        else return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && !empty.isEmpty() && (bottle ? water < 3 : water == 0)) {
            level.setBlockAndUpdate(pos, s.setValue(WATER, bottle ? water + 1 : 3));
            p.setItemInHand(hand, ItemUtils.createFilledResult(held, p, empty));
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 1);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void handlePrecipitation(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.level.biome.Biome.Precipitation weather) {
        if (weather == net.minecraft.world.level.biome.Biome.Precipitation.RAIN
                && state.getValue(WATER) < 3 && level.random.nextInt(20) == 0)
            level.setBlockAndUpdate(pos, state.cycle(WATER));
    }

    boolean draw(Level level, BlockPos pos) {
        if (!plumbed || level.isClientSide) return false;
        for (Direction d : Direction.values()) {
            BlockPos at = pos.relative(d);
            if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof CaptureBlockEntity tank
                    && tank.stored() >= 250 && tank.take(250) == 250) return true;
        }
        return false;
    }

    @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (p instanceof ServerPlayer sp) {
            int water = s.getValue(WATER);
            if (!Grime.grimy(sp) && !(plumbed && sp.hasEffect(ExileContinence.SOILED))) {
                sp.displayClientMessage(Component.translatable("homecraft.clean"), true);
            } else if (water > 0 || draw(level, pos)) {
                if (water > 0) level.setBlockAndUpdate(pos, s.setValue(WATER, water - 1));
                if (plumbed) Grime.bathe(sp);
                else Grime.wash(sp);
            } else sp.displayClientMessage(Component.translatable(plumbed ? "homecraft.pipe" : "homecraft.fill"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
