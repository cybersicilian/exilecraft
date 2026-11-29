package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A fired crucible's contents: the metal melted so far (one fluid, in mB) and a charge of pieces still melting.
 * Over a fire it melts one piece at a time. Picked up, it keeps its metal as item data ({@link Molten}).
 */
public class CrucibleBlockEntity extends BlockEntity implements KeepsState {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("charge"); }

    /** Four ingots' worth. */
    public static final int CAPACITY = 360;

    @Nullable private ResourceLocation fluid;
    private int amount;
    private ItemStack charge = ItemStack.EMPTY;
    private int progress;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.CRUCIBLE_BE.get(), pos, state);
    }

    @Nullable public ResourceLocation fluid() { return fluid; }

    public int amount() { return amount; }

    public ItemStack charge() { return charge; }

    @Nullable public Molten molten() { return fluid == null || amount <= 0 ? null : new Molten(fluid, amount); }

    /** Puts as many of the held pieces in as the crucible has room for, once they melt. */
    public void addCharge(ServerPlayer player, ItemStack stack) {
        PotteryTables.Melting m = PotteryTables.melting(stack);
        if (m == null) return;
        if (fluid != null && !fluid.equals(m.fluid())) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.crucible.other_metal", Molten.fluidName(fluid)), true);
            return;
        }
        if (!charge.isEmpty() && !ItemStack.isSameItemSameComponents(charge, stack)) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.crucible.still_melting"), true);
            return;
        }
        int room = (CAPACITY - amount) / m.amount() - charge.getCount();
        int n = Math.min(room, stack.getCount());
        if (n <= 0) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.crucible.full", amount, CAPACITY), true);
            return;
        }
        if (charge.isEmpty()) charge = stack.copyWithCount(n);
        else charge.grow(n);
        if (!player.getAbilities().instabuild) stack.shrink(n);
        if (level != null) level.playSound(null, worldPosition, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5f, 1.5f);
        changed();
    }

    public void status(ServerPlayer player) {
        boolean hot = level != null && CrucibleBlock.heated(level, worldPosition);
        Component fire = Component.translatable(hot ? "exile_core.pottery.crucible.on_fire" : "exile_core.pottery.crucible.no_fire");
        if (fluid == null || amount <= 0) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.crucible.empty", charge.getCount(), fire), true);
        } else {
            player.displayClientMessage(Component.translatable("exile_core.pottery.crucible.holds",
                    Molten.fluidName(fluid), amount, CAPACITY, charge.getCount(), fire), true);
        }
    }

    /** Takes the unmelted pieces back out (picking the crucible up hands them over). */
    public ItemStack takeCharge() {
        ItemStack out = charge;
        charge = ItemStack.EMPTY;
        progress = 0;
        changed();
        return out;
    }

    void setMolten(@Nullable Molten m) {
        fluid = m == null ? null : m.fluid();
        amount = m == null ? 0 : m.amount();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CrucibleBlockEntity c) {
        if (c.charge.isEmpty() || level.getGameTime() % 5 != 0 || !CrucibleBlock.heated(level, pos)) return;
        PotteryTables.Melting m = PotteryTables.melting(c.charge);
        if (m == null) return;
        c.progress += 5;
        if (c.progress < m.ticks()) return;
        if ((c.fluid != null && !c.fluid.equals(m.fluid())) || c.amount + m.amount() > CAPACITY) return;
        c.progress = 0;
        c.fluid = m.fluid();
        c.amount += m.amount();
        c.charge.shrink(1);
        if (c.charge.isEmpty()) c.charge = ItemStack.EMPTY;
        level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.5f, 1.2f);
        c.changed();
    }

    /** Smithing XP for a pour (casting trains Smithing, Materials tab). */
    static void pourXp(ServerPlayer player, int mb) {
        ExileXp.award(player, Skill.SMITHING, 1.0 + mb / 45.0);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // --- item data: the metal goes with the crucible when it is picked up or broken -------------------------

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        setMolten(input.get(PotteryRegistry.MOLTEN.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        Molten m = molten();
        if (m != null) builder.set(PotteryRegistry.MOLTEN.get(), m);
    }

    // --- saving ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (fluid != null && amount > 0) {
            tag.putString("fluid", fluid.toString());
            tag.putInt("amount", amount);
        }
        if (!charge.isEmpty()) tag.put("charge", charge.save(registries));
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluid = tag.contains("fluid") ? ResourceLocation.tryParse(tag.getString("fluid")) : null;
        amount = tag.getInt("amount");
        charge = tag.contains("charge") ? ItemStack.parseOptional(registries, tag.getCompound("charge")) : ItemStack.EMPTY;
        progress = tag.getInt("progress");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
