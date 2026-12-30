package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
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
 *
 * <p>The larder is the cellar's hub (#2672, {@link Cellar}): its plate opens the panel ({@link CellarPanel}), and while it
 * runs its courier keeps the hooks and crocks around it filled and emptied, one carry a tick at a time.
 */
public class LarderBlockEntity extends BlockEntity implements KeepsState, MachineHost.Hosted, Moves {
    /** The rail, jogged as a cut is hung or taken down: what hangs from it swings. */
    public static final int RAIL = 0;
    private final PartState parts = new PartState(1);

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    /** The hung cuts drop when it is broken, so they never travel on the item (KeepsState). */
    @Override
    public Set<String> spilledKeys() { return Set.of("hooks"); }

    private static final long CHECK_TICKS = 200;
    /** How often the plate is read again while nothing is clicked. */
    private static final long PLATE_TICKS = 100;

    private final CuringRack rack = new CuringRack(Curing.HOOKS);

    public LarderBlockEntity(BlockPos pos, BlockState state) {
        super(ExileFood.LARDER_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LarderBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % CHECK_TICKS == 0) be.advance();
        if (!(level instanceof ServerLevel sl)) return;
        CellarPanel panel = new CellarPanel(be);
        if (MachineSettings.running(panel) && Cellar.tick(sl, be, panel.data(), panel.mode())) be.setChanged();
        if ((level.getGameTime() + pos.asLong()) % PLATE_TICKS == 0) panel.refreshPlate();
    }

    /** The cellar's panel (#2672), opened from the plate on the larder's post. */
    @Override
    public Optional<MachineHost> machineHost() { return Optional.of(new CellarPanel(this)); }

    /** The hooks, for the renderer and the look-at mark. */
    public CuringRack rack() { return rack; }

    private long today() { return level == null ? 0L : FoodStacks.today(level); }

    /** Brings every hook up to today; the room is read once, and only when a hook needs it. */
    void advance() {
        if (level == null) return;
        Level l = level;
        if (rack.advance(today(), () -> RoomClimates.at(l, worldPosition, RoomClimate.AVERAGE_SUN).storage())) changed();
    }

    /** Hangs one of {@code held} on the first free hook; false when the larder is full. */
    public boolean hang(ItemStack held) {
        return hang(held,null);
    }

    boolean hang(ItemStack held, ServerPlayer player) {
        var owner = player != null && com.cybersicilian.exile_core.skills.ExileSkills.has(player,"preserving.siege_stores")
                ? com.cybersicilian.exile_core.character.Characters.id(player) : null;
        if (!rack.hang(held, today(),owner)) return false;
        parts.pulse(this, RAIL);
        changed();
        return true;
    }

    public boolean issueRations() {
        if (!(level instanceof ServerLevel)) return false;
        advance();
        if (!rack.stocked(today())) return false;
        rack.release(level);
        parts.pulse(this,RAIL);
        changed();
        return true;
    }

    /** Takes down the most-cured cut for {@code cook}; empty when nothing hangs. */
    public ItemStack takeDown(ServerPlayer cook) {
        advance();
        if (level == null) return ItemStack.EMPTY;
        ItemStack cut = rack.takeDown(level, cook);
        if (!cut.isEmpty()) {
            parts.pulse(this, RAIL);
            changed();
        }
        return cut;
    }

    /** The most-cured cut that is cured, taken down with no cook (the cellar's courier, #2672); empty when none is. */
    ItemStack takeCured() {
        advance();
        if (level == null) return ItemStack.EMPTY;
        ItemStack cut = rack.takeDown(level, null, s -> !CuringRack.cheese(s), true);
        if (!cut.isEmpty()) {
            parts.pulse(this, RAIL);
            changed();
        }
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
