package io.github.stainlessstasis.manifold.factory_component.container;

import io.github.stainlessstasis.manifold.factory.FactoryLinking;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.*;
import io.github.stainlessstasis.manifold.menu.container.ContainerMenu;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

public class ContainerBlockEntity extends FactoryBlockEntity<Container> implements net.minecraft.world.Container, MenuProvider {
    public static final int SLOT_COUNT = 27;

    private Container container;
    private @Nullable ContainerItemHandler itemHandler;
    private @Nullable ContainerTank fluidTank;

    public ContainerBlockEntity(BlockPos pos, BlockState state) {
        super(ManifoldBlockEntities.CONTAINER.get(), pos, state);
    }

    public ContainerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;

        FactoryNetwork network = FactoryNetwork.get(serverLevel);
        container = network.getOrCreateContainer(
                GlobalPos.of(serverLevel.dimension(), getBlockPos()), () -> new Container(SLOT_COUNT));

        GlobalPos selfPos = GlobalPos.of(serverLevel.dimension(), getBlockPos());
        itemHandler = new ContainerItemHandler(container, serverLevel::getGameTime, this::setChanged,
                network.getAdapters().flowsAt(selfPos, serverLevel::getGameTime));
        fluidTank = network.getAdapters().fluidTank(selfPos, serverLevel::getGameTime);

        relink(network);
        FactoryLinking.relinkNeighbors(serverLevel, getBlockPos());
    }

    /** The item edge for {@code Capabilities.ItemHandler.BLOCK}; null on the client and before load. */
    public @Nullable ContainerItemHandler getItemHandler() {
        return itemHandler;
    }

    /** The fluid edge for {@code Capabilities.FluidHandler.BLOCK} (#1272), owned by the network; null on the client and before load. */
    public @Nullable ContainerTank getFluidHandler() {
        return fluidTank;
    }

    public void relink(FactoryNetwork network) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        GlobalPos selfPos = GlobalPos.of(serverLevel.dimension(), getBlockPos());
        Direction outputDirection = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockPos outputPos = getBlockPos().relative(outputDirection);
        network.linkContainerOutput(selfPos, GlobalPos.of(serverLevel.dimension(), outputPos), outputDirection);
    }

    public void onNeighborChanged() {
        if (level instanceof ServerLevel serverLevel) relink(FactoryNetwork.get(serverLevel));
    }

    @Override
    public int getContainerSize() {
        return container.getSlotCount();
    }

    @Override
    public boolean isEmpty() {
        return container.isEmpty();
    }

    @Override
    public @NotNull ItemStack getItem(int slot) {
        Payload payload = container.getSlot(slot);
        if (payload == null) return ItemStack.EMPTY;
        ItemStack stack = PayloadItems.toItemStack(payload);
        return stack != null ? stack : ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack removeItem(int slot, int amount) {
        Payload payload = container.getSlot(slot);
        if (payload == null || amount <= 0) return ItemStack.EMPTY;

        int taken = Math.min(amount, payload.count());
        ItemStack result = PayloadItems.toItemStack(payload.itemId(), taken);
        int remaining = payload.count() - taken;
        container.setSlot(slot, remaining > 0 ? payload.withCount(remaining) : null);
        setChanged();
        return result != null ? result : ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack removeItemNoUpdate(int slot) {
        Payload payload = container.getSlot(slot);
        container.setSlot(slot, null);
        setChanged();
        if (payload == null) return ItemStack.EMPTY;
        ItemStack result = PayloadItems.toItemStack(payload);
        return result != null ? result : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        container.setSlot(slot, stack.isEmpty() ? null : PayloadItems.fromItemStack(stack));
        setChanged();
    }

    @Override
    public void setChanged() {
        if (level instanceof ServerLevel serverLevel) FactoryNetwork.get(serverLevel).setDirty();
    }

    @Override
    public void clearContent() {
        container.clear();
        setChanged();
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        if (level == null || level.getBlockEntity(getBlockPos()) != this) return false;
        return player.distanceToSqr(getBlockPos().getX() + 0.5, getBlockPos().getY() + 0.5, getBlockPos().getZ() + 0.5) <= 64;
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, @NotNull Inventory playerInventory, @NotNull Player player) {
        return new ContainerMenu(containerId, playerInventory, this);
    }

    @Override
    public Container getFactoryComponent() {
        return container;
    }
}