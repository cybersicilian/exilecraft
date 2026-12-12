package com.cybersicilian.exile_genomics.library;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.holder.HolderType;
import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What a seed library holds (#2684): seeds and saplings of every kind, line by line, as a seed packet keeps them
 * ({@link HolderLines.Line}: same item, same components, so a seed's genome and line name stay whole). Lines of one kind
 * sit together, in the order they first came in. It holds {@link #MAX_LINES} lines of up to {@link #MAX_PER_LINE} each.
 */
@KeepsState.Exempt("Spills: broken, everything it holds comes out as seed packets (SeedLibraryBlock.onRemove).")
public final class SeedLibraryEntity extends BlockEntity {
    public static final int MAX_LINES = 128;
    public static final int MAX_PER_LINE = 1024;

    private final List<HolderLines.Line> lines = new ArrayList<>();
    private final IItemHandler hopper = new Hopper();

    public SeedLibraryEntity(BlockPos pos, BlockState state) {
        super(SeedLibrary.ENTITY.get(), pos, state);
    }

    public List<HolderLines.Line> lines() {
        return Collections.unmodifiableList(lines);
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    IItemHandler hopper() {
        return hopper;
    }

    /** How many of {@code stack} would go in: none for what a seed packet doesn't take. */
    int room(ItemStack stack) {
        if (!SeedLibrary.takes(stack)) return 0;
        for (HolderLines.Line l : lines) if (l.matches(stack)) return Math.min(stack.getCount(), MAX_PER_LINE - l.count());
        return lines.size() < MAX_LINES ? Math.min(stack.getCount(), MAX_PER_LINE) : 0;
    }

    /** Puts what fits of {@code stack} on its line (a new one beside its kind if none matches) and shrinks it; returns how many. */
    int insert(ItemStack stack) {
        int n = room(stack);
        if (n <= 0) return 0;
        int lastOfKind = -1;
        for (int i = 0; i < lines.size(); i++) {
            HolderLines.Line l = lines.get(i);
            if (l.matches(stack)) {
                lines.set(i, new HolderLines.Line(l.item(), l.count() + n));
                stack.shrink(n);
                setChanged();
                return n;
            }
            if (l.item().is(stack.getItem())) lastOfKind = i;
        }
        lines.add(lastOfKind + 1 == 0 ? lines.size() : lastOfKind + 1, new HolderLines.Line(stack, n));
        stack.shrink(n);
        setChanged();
        return n;
    }

    /**
     * Empties what fits of a seed packet in, line by line (an emptied packet is used up); returns how many seeds went
     * in. Anything else is left alone.
     */
    int insertPacket(ItemStack packet) {
        if (level == null || !packet.is(ExileGenomics.SEED_PACKET.get())) return 0;
        int moved = 0;
        for (HolderLines.Line l : List.copyOf(HolderItem.lines(packet).lines())) {
            int r = room(l.item().copyWithCount(l.count()));
            if (r <= 0) continue;
            ItemStack out = HolderItem.take(level, packet, l::matches, r);
            moved += insert(out);   // all of it: room said it fits
            if (packet.isEmpty()) break;
        }
        return moved;
    }

    /** Whether all of {@code packet} fits, for a hopper that can't leave half a packet behind. */
    boolean fitsWhole(ItemStack packet) {
        List<HolderLines.Line> in = HolderItem.lines(packet).lines();
        int fresh = 0;
        for (HolderLines.Line l : in) {
            Optional<HolderLines.Line> have = lines.stream().filter(h -> h.matches(l.item())).findFirst();
            if (have.isPresent() ? have.get().count() + l.count() > MAX_PER_LINE : l.count() > MAX_PER_LINE) return false;
            if (have.isEmpty()) fresh++;
        }
        return lines.size() + fresh <= MAX_LINES;
    }

    /** Up to {@code max} of line {@code index}, every component kept; the line goes when it runs out. */
    ItemStack take(int index, int max) {
        if (index < 0 || index >= lines.size() || max <= 0) return ItemStack.EMPTY;
        HolderLines.Line l = lines.get(index);
        int n = Math.min(max, l.count());
        if (n == l.count()) lines.remove(index);
        else lines.set(index, new HolderLines.Line(l.item(), l.count() - n));
        setChanged();
        return l.item().copyWithCount(n);
    }

    /** Line {@code index} as one seed packet: as much as a packet holds. Empty when the packet type is missing. */
    ItemStack takePacket(int index) {
        if (level == null || index < 0 || index >= lines.size()) return ItemStack.EMPTY;
        Optional<HolderType> type = HolderType.of(level.registryAccess(), ExileGenomics.SEED_PACKET.get());
        if (type.isEmpty()) return ItemStack.EMPTY;
        ItemStack seeds = take(index, type.get().capacityFor(lines.get(index).item()));
        return seeds.isEmpty() ? seeds : HolderItem.of(ExileGenomics.SEED_PACKET.get(), type.get(), seeds);
    }

    /** Everything, packed: one packet per packet's worth of each line, for when the library is broken. */
    List<ItemStack> packAll(Level level) {
        List<ItemStack> out = new ArrayList<>();
        Optional<HolderType> type = HolderType.of(level.registryAccess(), ExileGenomics.SEED_PACKET.get());
        while (!lines.isEmpty()) {
            if (type.isPresent()) {
                out.add(takePacket(0));
            } else {
                HolderLines.Line l = lines.getFirst();
                out.add(take(0, l.item().getMaxStackSize()));
            }
        }
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        HolderLines.Line.CODEC.listOf().encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), lines)
                .ifSuccess(t -> tag.put("lines", t));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lines.clear();
        if (tag.contains("lines")) {
            HolderLines.Line.CODEC.listOf().parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("lines"))
                    .resultOrPartial(e -> ExileGenomics.LOGGER.warn("Seed library at {}: {}", worldPosition, e))
                    .ifPresent(lines::addAll);
        }
    }

    /**
     * A hopper's, funnel's or pipe's view: one slot that only takes. Loose seeds go in as far as they fit; a seed packet
     * goes in only whole. Nothing comes out this way: a packet is handed out at the board.
     */
    private final class Hopper implements IItemHandler {
        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.is(ExileGenomics.SEED_PACKET.get())) {
                if (!fitsWhole(stack)) return stack;
                if (!simulate) insertPacket(stack.copy());
                return ItemStack.EMPTY;
            }
            int n = room(stack);
            if (n <= 0) return stack;
            if (!simulate) insert(stack.copyWithCount(n));
            return stack.copyWithCount(stack.getCount() - n);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return SeedLibrary.takes(stack) || stack.is(ExileGenomics.SEED_PACKET.get());
        }
    }
}
