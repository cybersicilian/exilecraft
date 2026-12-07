package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A larder's four hooks (rules: {@link Curing}; the hooks themselves: {@link CuringRack}). About every ten seconds the
 * hooks are brought up to today, reading the room's storage band once (the season reaches it through the room's
 * outdoor climate), so a shed cures in Salting and not in Highsun. Each day a hook moves, clients get the new count,
 * which the look-at mark reads.
 */
public class LarderBlockEntity extends BlockEntity implements KeepsState {

    /** The hung cuts drop when it is broken, so they never travel on the item (KeepsState). */
    @Override
    public Set<String> spilledKeys() { return Set.of("hooks"); }

    private static final long CHECK_TICKS = 200;

    private final CuringRack rack = new CuringRack(Curing.HOOKS);

    public LarderBlockEntity(BlockPos pos, BlockState state) {
        super(ExileFood.LARDER_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LarderBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % CHECK_TICKS == 0) be.advance();
    }

    /** The hooks, for the renderer and the look-at mark. */
    public CuringRack rack() { return rack; }

    private long today() { return level == null ? 0L : FoodStacks.today(level); }

    /** Brings every hook up to today; the room is read once, and only when a hook needs it. */
    private void advance() {
        if (level == null) return;
        Level l = level;
        if (rack.advance(today(), () -> RoomClimates.at(l, worldPosition, RoomClimate.AVERAGE_SUN).storage())) changed();
    }

    /** Hangs one of {@code held} on the first free hook; false when the larder is full. */
    public boolean hang(ItemStack held) {
        if (!rack.hang(held, today())) return false;
        changed();
        return true;
    }

    /** Takes down the most-cured cut for {@code cook}; empty when nothing hangs. */
    public ItemStack takeDown(ServerPlayer cook) {
        advance();
        if (level == null) return ItemStack.EMPTY;
        ItemStack cut = rack.takeDown(level, cook);
        if (!cut.isEmpty()) changed();
        return cut;
    }

    /** Everything on the hooks, taken down with no cook (the larder is broken). */
    public List<ItemStack> release() {
        advance();
        if (level == null) return List.of();
        List<ItemStack> out = rack.release(level);
        setChanged();
        return out;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("hooks", rack.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        rack.load(tag.getList("hooks", Tag.TAG_COMPOUND), registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
