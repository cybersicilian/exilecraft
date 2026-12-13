package io.github.stainlessstasis.satiscraftory.resource_node;

import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

public class ResourceNodeBlock extends Block implements EntityBlock {
    private final ResourceLocation resourceItemId;

    public ResourceNodeBlock(Properties properties, ResourceLocation resourceItemId) {
        super(properties);
        this.resourceItemId = resourceItemId;
    }

    public ResourceLocation getResourceType() {
        return resourceItemId;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        ResourceNodeBlockEntity blockEntity = new ResourceNodeBlockEntity(SCBlockEntities.RESOURCE_NODE_MARKER.get(), pos, state);
        blockEntity.setResourceType(resourceItemId);
        return blockEntity;
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hitResult) {
        //noinspection DataFlowIssue
        if (!(level instanceof ServerLevel serverLevel) || !player.isCreative()) return InteractionResult.PASS;
        if (!(serverLevel.getBlockEntity(pos) instanceof ResourceNodeBlockEntity nodeBE)) return InteractionResult.PASS;

        var values = ResourceNodePurity.values();
        int next = (nodeBE.getPurity().ordinal() + 1) % values.length;
        nodeBE.setPurity(values[next]);
        // A creative builder's setting, so it goes to their chat: the pack shows no action-bar text.
        player.displayClientMessage(Component.literal("Purity set to " + values[next]), false);

        return InteractionResult.SUCCESS;
    }
}