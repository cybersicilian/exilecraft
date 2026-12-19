package com.cybersicilian.exile_core.fishing.trap;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.cif.TrapWater;
import com.cybersicilian.exile_core.fishing.CritterBait;
import com.cybersicilian.exile_core.fishing.NightLines;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.skills.Fishing;
import com.cybersicilian.exile_core.world.RunningWater;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * A fish pot's bait and catch ({@link FishPotBlock}). Every {@link #CYCLE_TICKS} (sooner on quicker bait) a baited
 * pot in still water lifts one fish from the chunk's trap stock ({@link TrapWater}, shared with the weir, the nets and
 * Night Lines) and uses a piece of bait, unless the bait is one a fish leaves on. It rolls as the weir does, a
 * Fishing 1 hand with no rod, so it lifts the easy waters' fish and never a crate. Running water is the weir's.
 */
@KeepsState.Exempt("A worksite: the bait and the catch spill when it is broken; the time of the next lift belongs to the spot.")
public final class FishPotBlockEntity extends BlockEntity {
    static final int CYCLE_TICKS = 2400, CHECK_TICKS = 100;
    /** Fish a pot holds before it stops lifting. */
    static final int ROOM = 5;
    private ItemStack bait = ItemStack.EMPTY;
    private final List<ItemStack> caught = new ArrayList<>();
    private long next = -1;

    public FishPotBlockEntity(BlockPos pos, BlockState state) {
        super(Traps.FISH_POT_BE.get(), pos, state);
    }

    public ItemStack bait() { return bait; }

    public List<ItemStack> caught() { return List.copyOf(caught); }

    /** Puts bait from {@code held} in the pot: all of a matching stack that fits, or one piece into an empty pot. */
    boolean bait(ItemStack held) {
        if (bait.isEmpty()) {
            bait = held.split(held.getMaxStackSize() == 1 ? 1 : held.getCount());
            if (level != null) next = level.getGameTime() + period();
        } else if (ItemStack.isSameItemSameComponents(bait, held) && bait.getCount() < bait.getMaxStackSize()) {
            int n = Math.min(held.getCount(), bait.getMaxStackSize() - bait.getCount());
            bait.grow(n);
            held.shrink(n);
        } else {
            return false;
        }
        changed();
        return true;
    }

    /** The catch when there is one, else the bait. */
    List<ItemStack> takeOne() {
        List<ItemStack> out = new ArrayList<>(caught);
        if (caught.isEmpty() && !bait.isEmpty()) {
            out.add(bait);
            bait = ItemStack.EMPTY;
        }
        caught.clear();
        changed();
        return out;
    }

    /** All the pot keeps, for when it is broken. */
    List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>(caught);
        if (!bait.isEmpty()) out.add(bait);
        return out;
    }

    /** Ticks between lifts on this bait: each point of bite speed takes a fifth off, down to half. */
    int period() {
        int speed = CritterBait.of(bait).map(CritterBait.Bait::speed).orElse(0);
        return Math.max(CYCLE_TICKS / 2, CYCLE_TICKS - speed * CYCLE_TICKS / 5);
    }

    static void tick(Level level, BlockPos pos, BlockState state, FishPotBlockEntity pot) {
        if (!(level instanceof ServerLevel sl) || Math.floorMod(level.getGameTime() + pos.asLong(), CHECK_TICKS) != 0) return;
        if (pot.bait.isEmpty() || level.getGameTime() < pot.next) return;
        pot.next = level.getGameTime() + pot.period();
        pot.lift(sl, NightLines::roll, RunningWater.at(sl, pos) != RunningWater.Answer.RUNNING);
    }

    /**
     * One lift: with bait, room, still water and fish in the stock, rolls with {@code roll} and keeps the fish, one
     * from the stock each; a catch uses a piece of bait. Returns how many fish went in. GameTests pass their own roll.
     */
    int lift(ServerLevel level, Function<LootParams, List<ItemStack>> roll, boolean still) {
        if (bait.isEmpty() || caught.size() >= ROOM || !still || !getBlockState().getValue(FishPotBlock.WATERLOGGED)) return 0;
        if (TrapWater.stock(level, worldPosition) <= 0) return 0;
        int n = 0;
        for (ItemStack fish : rolled(roll, level)) {
            if (fish.isEmpty() || Fishing.kindOf(fish) != FishingRules.Catch.FISH || caught.size() >= ROOM) continue;
            if (!TrapWater.take(level, worldPosition)) break;
            caught.add(fish);
            n++;
        }
        if (n > 0) {
            if (level.random.nextDouble() >= CritterBait.keep(bait)) {
                ItemStack left = CritterBait.left(bait);
                bait.shrink(1);
                if (!left.isEmpty()) caught.add(left);   // a netted insect's empty net comes up with the fish
            }
            level.playSound(null, worldPosition, SoundEvents.FISH_SWIM, SoundSource.BLOCKS, 0.6f, 1.0f);
            changed();
        }
        return n;
    }

    /** One roll; a roller that fails on an unattended angler catches nothing rather than stopping the server tick. */
    private List<ItemStack> rolled(Function<LootParams, List<ItemStack>> roll, ServerLevel level) {
        try {
            ServerPlayer angler = FakePlayerFactory.getMinecraft(level);
            angler.setPos(Vec3.atCenterOf(worldPosition.above()));
            // built by hand: the fishing set requires a tool, and a pot has no rod (Tide reads no tool as a trap's roll)
            return roll.apply(new LootParams(level, Map.of(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition),
                    LootContextParams.THIS_ENTITY, angler), Map.of(), 0f));
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.warn("Fish pot at {}: the catch roll failed: {}", worldPosition, ex.toString());
            return List.of();
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState s = getBlockState();
            boolean full = caught.stream().anyMatch(c -> Fishing.kindOf(c) == FishingRules.Catch.FISH);
            if (s.getValue(FishPotBlock.FULL) != full) level.setBlockAndUpdate(worldPosition, s.setValue(FishPotBlock.FULL, full));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!bait.isEmpty()) tag.put("bait", bait.save(registries));
        tag.putLong("next", next);
        ListTag list = new ListTag();
        for (ItemStack s : caught) list.add(s.save(registries));
        tag.put("caught", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        bait = tag.contains("bait") ? ItemStack.parseOptional(registries, tag.getCompound("bait")) : ItemStack.EMPTY;
        next = tag.getLong("next");
        caught.clear();
        for (Tag t : tag.getList("caught", Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(caught::add);
    }
}
