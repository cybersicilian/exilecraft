package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * State for {@link WorkHeadBlock} (#3071): fuel from {@code FuelTable} (#35) and held bulk cargo. Implements
 * {@link KeepsState} with {@link #spilledKeys()} excluding {@code "items"} so cargo spills cleanly when broken while
 * remaining fuel travels on the block item.
 */
public final class WorkHeadBlockEntity extends BlockEntity implements KeepsState {
    public static final int MAX_FUEL = 3200;
    private static final int STOCKPILE_RADIUS = 4;
    private static final TagKey<Block> C_ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));

    private int fuel;
    private final List<ItemStack> hold = new ArrayList<>();

    public WorkHeadBlockEntity(BlockPos pos, BlockState state) {
        super(WorkHeads.BLOCK_ENTITY.get(), pos, state);
    }

    public WorkHeads.Kind kind() {
        return getBlockState().getBlock() instanceof WorkHeadBlock b ? b.kind() : WorkHeads.Kind.LOADER;
    }

    @Override
    public Set<String> spilledKeys() {
        return Set.of("items");
    }

    public int fuel() {
        return fuel;
    }

    public double fuelShare() {
        return Math.clamp(fuel / (double) MAX_FUEL, 0.0, 1.0);
    }

    public int addFuel(int energy) {
        if (energy <= 0 || fuel >= MAX_FUEL) return 0;
        int room = MAX_FUEL - fuel;
        int add = Math.min(room, energy);
        fuel += add;
        setChanged();
        return add;
    }

    public int loadCount() {
        int total = 0;
        for (ItemStack s : hold) total += s.getCount();
        return total;
    }

    public double loadShare() {
        int cap = Math.max(1, kind().maxItems);
        return Math.clamp(loadCount() / (double) cap, 0.0, 1.0);
    }

    public ItemStack sampleHeld(ItemStack fallback) {
        for (ItemStack s : hold) {
            if (!s.isEmpty()) return s.copyWithCount(1);
        }
        return fallback;
    }

    /** Inserts as many items from {@code stack} as fit under {@link WorkHeads.Kind#maxItems}; returns count accepted. */
    public int insert(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int room = kind().maxItems - loadCount();
        if (room <= 0) return 0;
        int take = Math.min(room, stack.getCount());
        int left = take;
        for (ItemStack existing : hold) {
            if (left <= 0) break;
            if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
                int add = Math.min(left, existing.getMaxStackSize() - existing.getCount());
                existing.grow(add);
                left -= add;
            }
        }
        while (left > 0) {
            int chunk = Math.min(left, stack.getMaxStackSize());
            hold.add(stack.copyWithCount(chunk));
            left -= chunk;
        }
        setChanged();
        return take;
    }

    /** Empties and returns every stack held (used on block break). */
    public List<ItemStack> drainAll() {
        if (hold.isEmpty()) return List.of();
        List<ItemStack> copy = new ArrayList<>(hold);
        hold.clear();
        setChanged();
        return copy;
    }

    /**
     * One scoop (skid steer) or dig (excavator) stroke along {@code facing}. Posts {@link BlockEvent.BreakEvent} when
     * {@code operator != null} so Mining/Construction XP flows through {@code WorkEvents}. Returns items scooped.
     */
    public int workStroke(ServerLevel level, Direction facing, @Nullable ServerPlayer operator) {
        WorkHeads.Kind k = kind();
        if (!k.burnsFuel || fuel < k.fuelPerStroke || loadCount() >= k.maxItems) return 0;
        List<BlockPos> targets = targets(facing, k);
        int collected = 0;
        boolean brokeAny = false;
        for (BlockPos target : targets) {
            if (loadCount() >= k.maxItems) break;
            BlockState targetState = level.getBlockState(target);
            if (!canWork(level, target, targetState, k)) continue;
            if (operator != null) {
                BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(level, target, targetState, operator);
                if (NeoForge.EVENT_BUS.post(ev).isCanceled()) continue;
            }
            List<ItemStack> drops = Block.getDrops(targetState, level, target, null, operator, ItemStack.EMPTY);
            level.removeBlock(target, false);
            level.playSound(null, target, targetState.getSoundType(level, target, operator).getBreakSound(),
                    SoundSource.BLOCKS, 0.7f, 0.9f);
            brokeAny = true;
            for (ItemStack drop : drops) {
                int accepted = insert(drop);
                collected += accepted;
                int rem = drop.getCount() - accepted;
                if (rem > 0) Block.popResource(level, target, drop.copyWithCount(rem));
            }
        }
        if (brokeAny) {
            fuel = Math.max(0, fuel - k.fuelPerStroke);
            setChanged();
        }
        return collected;
    }

    /**
     * Unloads bucket cargo into an adjacent {@link WorkHeads.Kind#DUMP_BED} first, then into nearby stockpiles via
     * {@link ExileServices#stockpiles()}, optionally spilling remainder on the ground when {@code dropRemainder} is true.
     */
    public int unloadToBedOrStockpile(ServerLevel level, Direction facing, boolean dropRemainder) {
        if (hold.isEmpty()) return 0;
        int moved = 0;
        WorkHeadBlockEntity bed = findAdjacentBed(level);
        if (bed != null) {
            Iterator<ItemStack> it = hold.iterator();
            while (it.hasNext()) {
                ItemStack s = it.next();
                int accepted = bed.insert(s);
                if (accepted > 0) {
                    s.shrink(accepted);
                    moved += accepted;
                }
                if (s.isEmpty()) it.remove();
            }
        }
        BlockPos dropAt = worldPosition.relative(facing);
        if (!hold.isEmpty()) {
            Iterator<ItemStack> it = hold.iterator();
            while (it.hasNext()) {
                ItemStack s = it.next();
                int before = s.getCount();
                ItemStack rem = ExileServices.stockpiles().putNear(level, dropAt, STOCKPILE_RADIUS, s.copy(), false);
                int put = before - rem.getCount();
                if (put > 0) moved += put;
                if (rem.isEmpty()) {
                    it.remove();
                } else if (dropRemainder) {
                    Block.popResource(level, dropAt, rem);
                    moved += rem.getCount();
                    it.remove();
                } else {
                    s.setCount(rem.getCount());
                }
            }
        }
        if (moved > 0) {
            level.playSound(null, dropAt, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7f, 0.85f);
            setChanged();
        }
        return moved;
    }

    /** Tips a dump truck bed: pushes cargo into nearby {@code StockpileAccess} stockpiles and spills any remainder. */
    public int tip(ServerLevel level, Direction facing) {
        if (hold.isEmpty()) return 0;
        BlockPos tailgate = worldPosition.relative(facing.getOpposite());
        int total = 0;
        Iterator<ItemStack> it = hold.iterator();
        while (it.hasNext()) {
            ItemStack s = it.next();
            int before = s.getCount();
            ItemStack rem = ExileServices.stockpiles().putNear(level, tailgate, STOCKPILE_RADIUS, s.copy(), false);
            total += before - rem.getCount();
            if (!rem.isEmpty()) {
                Block.popResource(level, tailgate, rem);
                total += rem.getCount();
            }
            it.remove();
        }
        if (total > 0) {
            level.playSound(null, tailgate, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 0.75f);
            level.sendParticles(ParticleTypes.CLOUD, tailgate.getX() + 0.5, tailgate.getY() + 0.4,
                    tailgate.getZ() + 0.5, 6, 0.3, 0.15, 0.3, 0.02);
            setChanged();
        }
        return total;
    }

    private List<BlockPos> targets(Direction facing, WorkHeads.Kind k) {
        BlockPos front = worldPosition.relative(facing);
        if (k == WorkHeads.Kind.LOADER) {
            Direction left = facing.getCounterClockWise();
            Direction right = facing.getClockWise();
            return List.of(front, front.relative(left), front.relative(right));
        }
        // Excavator: 3-block digging arm arc reaching forward and down
        BlockPos far = front.relative(facing);
        return List.of(front, far, far.below());
    }

    private static boolean canWork(ServerLevel level, BlockPos pos, BlockState state, WorkHeads.Kind k) {
        if (state.isAir() || state.hasBlockEntity()) return false;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0f || hardness > 50f) return false;
        if (k == WorkHeads.Kind.LOADER) {
            return state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.is(C_ORES);
        }
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.is(C_ORES);
    }

    @Nullable
    private WorkHeadBlockEntity findAdjacentBed(ServerLevel level) {
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof WorkHeadBlockEntity other
                    && other.kind() == WorkHeads.Kind.DUMP_BED) {
                return other;
            }
        }
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (fuel > 0) tag.putInt("fuel", fuel);
        if (!hold.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack s : hold) {
                if (!s.isEmpty()) list.add(s.save(registries));
            }
            tag.put("items", list);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = Math.clamp(tag.getInt("fuel"), 0, MAX_FUEL);
        hold.clear();
        if (tag.contains("items", Tag.TAG_LIST)) {
            ListTag list = tag.getList("items", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                ItemStack.parse(registries, list.getCompound(i)).ifPresent(hold::add);
            }
        }
    }
}
