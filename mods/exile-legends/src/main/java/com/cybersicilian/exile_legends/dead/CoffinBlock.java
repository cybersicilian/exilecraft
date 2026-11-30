package com.cybersicilian.exile_legends.dead;

import com.mojang.serialization.MapCodec;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A coffin. When a townsperson dies one appears holding their name; set it down in town with a headstone beside it
 * and they are buried. Broken, it gives back the same coffin (with whoever lies in it), whatever broke it.
 */
public class CoffinBlock extends GraveBlock {
    public static final MapCodec<CoffinBlock> CODEC = simpleCodec(CoffinBlock::new);

    public CoffinBlock(Properties properties) {
        super(properties, Block.box(2, 0, 0, 14, 9, 16), Block.box(0, 0, 2, 16, 9, 14));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoffinBlockEntity(pos, state);
    }

    /** A coffin item holding someone. */
    public static ItemStack stackFor(@Nullable UUID departed, String name) {
        ItemStack stack = new ItemStack(DeadInit.COFFIN_ITEM.get());
        if (departed == null) return stack;
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Departed", departed);
        tag.putString("Name", name);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("block.exile_legends.coffin.of", name));
        return stack;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level.getBlockEntity(pos) instanceof CoffinBlockEntity be)) return;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.hasUUID("Departed")) be.set(tag.getUUID("Departed"), tag.getString("Name"));
        }
        if (level instanceof ServerLevel server) DeadHooks.tryBury(server, pos, placer instanceof Player p ? p : null);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof CoffinBlockEntity be) {
            Block.popResource(level, pos, stackFor(be.departed(), be.name()));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CoffinBlockEntity be) {
            // a knock on the lid: hollow when empty, dull when someone rests in it (their name goes on the headstone)
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.WOOD_HIT, net.minecraft.sounds.SoundSource.BLOCKS,
                    0.7F, be.departed() == null ? 1.3F : 0.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
