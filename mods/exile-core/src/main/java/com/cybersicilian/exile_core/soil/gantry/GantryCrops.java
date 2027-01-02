package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile_core.multiblock.form.WorkPass;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.event.HarvestEvents;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The crop kinds the field gantry works (#2606), beyond vanilla's {@link CropBlock}s:
 * <ul>
 *   <li><b>Crops</b> ({@link CropBlock}): ripe at their max age, reaped by their own drops and resown at once from one
 *       seed.</li>
 *   <li><b>Other aged crops</b> ({@code #exile_core:gantry_crops}: nether wart, and every block in {@code #minecraft:crops}
 *       or {@code #c:crops}, so a mod's crop that is not a {@code CropBlock}, Pam's included, is worked by its tag): ripe
 *       when their {@code age} is at its top, reaped and resown the same way from the block's own item. Stems and
 *       two-block crops (pitcher) are left to their own rules.</li>
 *   <li><b>Picked plants</b> ({@code #exile_core:harvest/on_use}, the right-click harvest tag: sweet berries, tomatoes,
 *       grapes, cave vines): ripe at their top age or with berries out; the block picks itself as a hand's click would,
 *       and the gantry gathers what fell. The plant stays.</li>
 *   <li><b>Stems</b> (melon, pumpkin): a stem with its fruit set gives the fruit; the stem stays and fruits again.</li>
 * </ul>
 * Sowing takes the first plantable item in the bin that survives on the cell: a crop's seed, a stem's seed, or a
 * plant from either tag. A cell beside a stem is left bare for its fruit.
 */
final class GantryCrops {
    static final TagKey<Block> AGED =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gantry_crops"));

    @Nullable private final GantryLoad load;

    GantryCrops(@Nullable GantryLoad load) { this.load = load; }

    /** Reaps whatever is ripe at {@code p} into the bin; false when nothing was. */
    static boolean reap(ServerLevel level, BlockPos p, IItemHandler bin) {
        return new GantryCrops(null).harvest(level, p, bin);
    }

    boolean harvest(ServerLevel level, BlockPos p, IItemHandler bin) {
        BlockState state = level.getBlockState(p);
        if (state.is(HarvestEvents.ON_USE)) return ripe(state) && pick(level, p, state, bin);   // first: tomatoes are CropBlocks that are picked
        if (state.getBlock() instanceof CropBlock crop)
            return crop.isMaxAge(state) && replant(level, p, bin, state, crop.getCloneItemStack(level, p, state).getItem(), crop.getStateForAge(0));
        if (state.getBlock() instanceof AttachedStemBlock) return fruit(level, GantryPass.crop(p, state), bin, state);
        if (state.is(AGED) && !(state.getBlock() instanceof StemBlock) && !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            Optional<IntegerProperty> age = age(state);
            if (age.isEmpty() || state.getValue(age.get()) < top(age.get())) return false;
            return replant(level, p, bin, state, state.getBlock().asItem(), state.setValue(age.get(), bottom(age.get())));
        }
        return false;
    }

    /** Sows the empty cell at {@code p} with the first plantable item in the bin that will grow there. */
    static boolean sow(ServerLevel level, BlockPos p, IItemHandler bin) {
        return new GantryCrops(null).plant(level, p, bin);
    }

    boolean plant(ServerLevel level, BlockPos p, IItemHandler bin) {
        if (!level.getBlockState(p).isAir() || besideStem(level, p)) return false;
        for (int i = 0; i < bin.getSlots(); i++) {
            ItemStack s = bin.getStackInSlot(i);
            if (!(s.getItem() instanceof BlockItem bi) || !sowable(bi.getBlock().defaultBlockState())) continue;
            BlockState plant = bi.getBlock().defaultBlockState();
            if (!plant.canSurvive(level, p)) continue;
            var expected = s.copyWithCount(1);
            ItemStack one = bin.extractItem(i, 1, false);
            if (one.isEmpty()) continue;
            if (one.getCount() != 1 || !ItemStack.isSameItemSameComponents(expected, one) || !level.getBlockState(p).isAir()
                    || !level.setBlockAndUpdate(p, plant)) {
                store(level, p, bin, List.of(one));
                return false;
            }
            ExileServices.cropTraits().planted(level, p, plant, one);
            return true;
        }
        return false;
    }

    /** A plant the gantry sows: a seed's, or a picked plant's (berries, which are harvest as well). */
    static boolean sowable(BlockState plant) {
        return seed(plant) || plant.is(HarvestEvents.ON_USE);
    }

    /** A plant whose item is only for sowing: a crop's, a stem's or an aged crop's. The panel keeps these back. */
    static boolean seed(BlockState plant) {
        return plant.getBlock() instanceof CropBlock || plant.getBlock() instanceof StemBlock
                || (plant.is(AGED) && !plant.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF));
    }

    /** Takes the ripe plant's drops, keeps one seed back to replant it (from the bin if the drops held none). */
    private boolean replant(ServerLevel level, BlockPos p, IItemHandler bin, BlockState ripe, Item seed, BlockState young) {
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(ripe, level, p, null));
        var traits = ExileServices.cropTraits();
        if (!(ripe.getBlock() instanceof CropBlock && traits.plantPinned(level, p, young, seed))) {
            ItemStack one = ItemStack.EMPTY;
            for (ItemStack d : drops) {
                if (!d.isEmpty() && d.is(seed)) { one = d.split(1); break; }
            }
            boolean fromBin = one.isEmpty();
            if (fromBin) {
                int slot = find(bin, seed);
                if (slot >= 0) one = bin.extractItem(slot, 1, false);
            }
            if ((!one.isEmpty() && (one.getCount() != 1 || !one.is(seed)))
                    || level.getBlockState(p) != ripe
                    || !level.setBlockAndUpdate(p, one.isEmpty() ? Blocks.AIR.defaultBlockState() : young)) {
                if (fromBin && !one.isEmpty()) store(level, p, bin, List.of(one));
                return false;
            }
            if (!one.isEmpty()) traits.planted(level, p, young, one);
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p, Block.getId(ripe));
        store(level, p, bin, drops);
        return true;
    }

    /** Breaks a stem's fruit into the bin; the stem turns back to a growing stem on its own. */
    private boolean fruit(ServerLevel level, BlockPos at, IItemHandler bin, BlockState stem) {
        if (!level.hasChunkAt(at)) return false;
        BlockState f = level.getBlockState(at);
        if (f.isAir() || f.hasBlockEntity()
                || (stem.is(Blocks.ATTACHED_MELON_STEM) && !f.is(Blocks.MELON))
                || (stem.is(Blocks.ATTACHED_PUMPKIN_STEM) && !f.is(Blocks.PUMPKIN))) return false;
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(f, level, at, null));
        if (!level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState())) return false;
        if (bin instanceof WorkPass.Tray tray) tray.from(at);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, at, Block.getId(f));
        store(level, at, bin, drops);
        return true;
    }

    /**
     * Lets the plant pick itself as a bare hand's click would, then gathers what it dropped: only the items that were not
     * lying within a block of it before the click, so nothing else on the ground is swept into the bin.
     */
    private boolean pick(ServerLevel level, BlockPos p, BlockState state, IItemHandler bin) {
        AABB near = new AABB(p).inflate(1.0);
        Set<Integer> lying = new HashSet<>();
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, near)) lying.add(e.getId());
        FakePlayer hand = FakePlayerFactory.getMinecraft(level);
        hand.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false);
        ItemInteractionResult r = state.useItemOn(ItemStack.EMPTY, level, hand, InteractionHand.MAIN_HAND, hit);
        if (r == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) state.useWithoutItem(level, hand, hit);
        if (level.getBlockState(p) == state) return false;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, near, e -> e.isAlive() && !lying.contains(e.getId()))) {
            ItemStack left = ItemHandlerHelper.insertItemStacked(bin, e.getItem().copy(), false);
            if (left.isEmpty()) e.discard();
            else if (load != null) {
                load.keep(p, left);
                e.discard();
            } else e.setItem(left);
        }
        return true;
    }

    private void store(ServerLevel level, BlockPos p, IItemHandler bin, List<ItemStack> drops) {
        for (ItemStack d : drops) {
            if (d.isEmpty()) continue;
            ItemStack left = ItemHandlerHelper.insertItemStacked(bin, d, false);
            if (left.isEmpty()) continue;
            if (load != null) load.keep(p, left);
            else Block.popResource(level, p, left);
        }
    }

    /** Ripe for picking: its {@code berries} out where it has them (cave vines' age is growth, not ripeness), else its {@code age} at the top. */
    static boolean ripe(BlockState state) {
        for (Property<?> prop : state.getProperties())
            if (prop instanceof BooleanProperty b && "berries".equals(prop.getName())) return state.getValue(b);
        return age(state).map(a -> state.getValue(a) >= top(a)).orElse(false);
    }

    private static boolean besideStem(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Block b = level.getBlockState(p.relative(d)).getBlock();
            if (b instanceof StemBlock || b instanceof AttachedStemBlock) return true;
        }
        return false;
    }

    private static Optional<IntegerProperty> age(BlockState state) {
        for (Property<?> prop : state.getProperties())
            if (prop instanceof IntegerProperty a && "age".equals(prop.getName())) return Optional.of(a);
        return Optional.empty();
    }

    private static int top(IntegerProperty a) { return a.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0); }

    private static int bottom(IntegerProperty a) { return a.getPossibleValues().stream().mapToInt(Integer::intValue).min().orElse(0); }

    private static int find(IItemHandler h, @Nullable Item item) {
        if (item == null) return -1;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) return i;
        return -1;
    }
}
