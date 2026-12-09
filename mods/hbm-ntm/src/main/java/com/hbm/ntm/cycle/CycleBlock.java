package com.hbm.ntm.cycle;

import com.mojang.serialization.MapCodec;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * The fuel cycle's blocks (#2526): each is one block with a block entity that ticks on the server, worked by hand in
 * the world (no GUI box): use an item on it to load it, use it with an empty hand to take out what it made.
 */
public abstract class CycleBlock extends BaseEntityBlock {
    /** A block entity that steps each server tick. */
    public interface Ticking {
        void serverTick();
    }

    private final MapCodec<? extends BaseEntityBlock> codec;

    protected CycleBlock(Properties props, Function<Properties, ? extends CycleBlock> self) {
        super(props);
        this.codec = simpleCodec(p -> (CycleBlock) self.apply(p));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (l, p, s, be) -> {
            if (be instanceof Ticking t) t.serverTick();
        };
    }

    /** Gives {@code stack} to {@code player}, dropping what doesn't fit. */
    static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
    }

    /** The item {@code id} names, or empty when its mod is absent. */
    static ItemStack stack(String id, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    /** An FE store the block itself fills or drains (NeoForge's own one only moves energy through its two calls). */
    public static final class Store extends EnergyStorage {
        public Store(int capacity, int maxReceive, int maxExtract) { super(capacity, maxReceive, maxExtract); }

        /** Adds what fits of {@code fe} (a generator's own output). */
        public void generate(int fe) { energy = Math.min(capacity, energy + Math.max(0, fe)); }

        /** Takes {@code fe} when there is that much; false (taking nothing) when not. */
        public boolean use(int fe) {
            if (energy < fe) return false;
            energy -= fe;
            return true;
        }

        /** Sets what it holds (loading, tests). */
        public void set(int fe) { energy = Math.max(0, Math.min(capacity, fe)); }
    }
}
