package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.explosive.Blasts;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** A bounded record of solid, single-item building blocks. No inventories, entity data, fluids or displaced blocks. */
final class Restoration {
    private static final String RECORD = "Structure";
    private static final int EDGE = 8;
    private static final int CELLS = EDGE * EDGE * EDGE;

    private Restoration() {}

    /** The cube starts beyond the back of the frame. Every point is derived from the same saved orientation. */
    private static BlockPos position(FormedMachine m, int index) {
        Direction back = Direction.NORTH;
        for (int i = 0; i < m.rotation(); i++) back = back.getClockWise();
        int depth = index % EDGE;
        int side = index / EDGE % EDGE - EDGE / 2;
        int height = index / (EDGE * EDGE);
        int clearance = m.definition().equals(WorldEngine.ID) ? 10 : 5;
        return m.controllerPos().relative(back, clearance + depth).relative(back.getClockWise(), side).above(height);
    }

    private static boolean recordable(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && state == state.getBlock().defaultBlockState() && state.getDestroySpeed(level, pos) >= 0
                && state.isCollisionShapeFullBlock(level, pos) && !FormedParts.isFormed(state)
                && state.getBlock().asItem() instanceof BlockItem item && item.getBlock() == state.getBlock();
    }

    /** A failed survey leaves the previous record intact, including when a corner is unloaded. */
    static int survey(FormedMachine m, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ListTag result = new ListTag();
        for (int i = 0; i < CELLS; i++) {
            BlockPos pos = position(m, i);
            if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)) return -1;
            BlockState state = level.getBlockState(pos);
            if (!recordable(level, pos, state)) continue;
            CompoundTag cell = new CompoundTag();
            cell.putInt("index", i);
            cell.putString("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
            result.add(cell);
        }
        if (result.isEmpty()) return -1;
        m.data().put(RECORD, result);
        m.changed();
        return result.size();
    }

    /** The storage sits immediately above the input. Its bottom face decides what may be extracted. */
    static void restore(FormedMachine m, String ownerKey) {
        if (!(m.level() instanceof ServerLevel level) || !m.data().hasUUID(ownerKey) || !m.data().contains(RECORD)) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(m.data().getUUID(ownerKey));
        if (owner == null || owner.serverLevel() != level || owner.isSpectator()) return;
        var input = m.layout().cellsOf("stock").getFirst();
        BlockPos storage = m.worldPos(input).above();
        if (!level.hasChunkAt(storage) || !level.mayInteract(owner, storage)) return;
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, storage, Direction.DOWN);
        if (handler == null) return;
        ListTag cells = m.data().getList(RECORD, Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(CELLS, cells.size()); i++) {
            CompoundTag cell = cells.getCompound(i);
            int index = cell.getInt("index");
            if (index < 0 || index >= CELLS) continue;
            BlockPos pos = position(m, index);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir() || !level.mayInteract(owner, pos)) continue;
            ResourceLocation id = ResourceLocation.tryParse(cell.getString("block"));
            if (id == null) continue;
            Block block = BuiltInRegistries.BLOCK.get(id);
            BlockState state = block.defaultBlockState();
            if (!recordable(level, pos, state) || !state.canSurvive(level, pos)
                    || !level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) continue;
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack preview = handler.extractItem(slot, 1, true);
                if (!preview.is(block.asItem()) || !preview.getComponentsPatch().isEmpty()) continue;
                ItemStack paid = handler.extractItem(slot, 1, false);
                if (paid.isEmpty()) continue;
                if (paid.getCount() == 1 && ItemStack.isSameItemSameComponents(paid, preview)
                        && level.getBlockState(pos).isAir() && Blasts.place(level, owner, pos, state)) return;
                var left = ItemHandlerHelper.insertItem(handler, paid, false);
                if (!left.isEmpty()) Block.popResource(level, storage.above(), left);
                return;
            }
        }
    }
}
