package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A rod holder's line ({@link NightLines}): the rod set in it, who set it, the night last fished and the catch waiting. */
@KeepsState.Exempt("A worksite: the rod and the catch spill when it is broken; who set the line and the night it last "
        + "fished belong to the spot.")
public final class RodHolderBlockEntity extends BlockEntity implements Moves {
    /** The rod in the fork, there while one is set, and its tip nodding while a catch waits on the line. */
    public static final int ROD = 0, NOD = 1;
    private final PartState parts = new PartState(2);
    private static final int CHECK_TICKS = 100;
    private ItemStack rod = ItemStack.EMPTY;
    private Optional<UUID> setter = Optional.empty();
    private long fishedDay = -1, setAt = Long.MAX_VALUE;
    private final List<ItemStack> caught = new ArrayList<>();

    public RodHolderBlockEntity(BlockPos pos, BlockState state) {
        super(Tackle.ROD_HOLDER_BE.get(), pos, state);
    }

    @Override
    public PartState parts() { return parts; }

    /** The rod shows as the block's state says; the nod is what the server last sent. */
    @Override
    public float want(int part) {
        return part == ROD ? getBlockState().getValue(RodHolderBlock.HAS_ROD) ? 1 : 0 : parts.target(part);
    }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        return tag;
    }

    public ItemStack rod() { return rod; }

    /** Sets {@code stack} (one rod) in the holder for {@code by}. */
    void set(ItemStack stack, ServerPlayer by) {
        rod = stack;
        setter = Optional.of(Characters.id(by));
        setAt = by.level().getDayTime();
        changed();
    }

    /** Everything on the line, the catch first: the catch alone when there is one, else the rod. */
    List<ItemStack> takeOne() {
        List<ItemStack> out = new ArrayList<>(caught);
        if (caught.isEmpty() && !rod.isEmpty()) {
            out.add(rod);
            rod = ItemStack.EMPTY;
            setter = Optional.empty();
        }
        if (!caught.isEmpty() && level != null) setAt = level.getDayTime();
        caught.clear();
        changed();
        return out;
    }

    /** All the holder keeps, for when it is broken. */
    List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>(caught);
        if (!rod.isEmpty()) out.add(rod);
        return out;
    }

    public List<ItemStack> caught() { return List.copyOf(caught); }

    static void tick(Level level, BlockPos pos, BlockState state, RodHolderBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % CHECK_TICKS != 0) return;
        be.fish(sl, state);
    }

    /** One try a night, in the hour before sunrise, while the line is baited and empty. */
    void fish(ServerLevel level, BlockState state) {
        if (rod.isEmpty() || !caught.isEmpty()) return;
        long now = level.getDayTime();
        if (setAt == Long.MAX_VALUE) {
            setAt = now;
            setChanged();
        }
        long day = FishingRules.dueNight(now, setAt, fishedDay);
        if (day < 0) return;
        ServerPlayer by = setter.map(id -> Characters.awake(level.getServer(), id)).orElse(null);
        if (by == null) return;
        BlockPos water = NightLines.water(level, worldPosition, state.getValue(RodHolderBlock.FACING));
        fishedDay = day;
        setChanged();
        if (water == null) return;
        caught.addAll(NightLines.haul(level, water, by, rod));
        if (rod.isEmpty()) rod = ItemStack.EMPTY; // worn through on that catch
        changed();
    }

    private void changed() {
        setChanged();
        parts.set(this, NOD, caught.isEmpty() ? 0 : 1);
        if (level != null && !level.isClientSide) {
            BlockState s = getBlockState();
            if (s.getValue(RodHolderBlock.HAS_ROD) == rod.isEmpty()) level.setBlockAndUpdate(worldPosition, s.setValue(RodHolderBlock.HAS_ROD, !rod.isEmpty()));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!rod.isEmpty()) tag.put("rod", rod.save(registries));
        setter.ifPresent(id -> tag.putUUID("setter", id));
        tag.putLong("fished_day", fishedDay);
        tag.putLong("set_at", setAt);
        ListTag list = new ListTag();
        for (ItemStack s : caught) list.add(s.save(registries));
        tag.put("caught", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        rod = ItemStack.parseOptional(registries, tag.getCompound("rod"));
        setter = tag.hasUUID("setter") ? Optional.of(tag.getUUID("setter")) : Optional.empty();
        fishedDay = tag.contains("fished_day") ? tag.getLong("fished_day") : -1;
        setAt = tag.contains("set_at") ? tag.getLong("set_at") : Long.MAX_VALUE;
        caught.clear();
        for (Tag t : tag.getList("caught", Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(caught::add);
        if (tag.contains("parts")) parts.read(tag);   // a client's copy: only how the rod stands
        else parts.set(this, NOD, caught.isEmpty() ? 0 : 1);
    }
}
