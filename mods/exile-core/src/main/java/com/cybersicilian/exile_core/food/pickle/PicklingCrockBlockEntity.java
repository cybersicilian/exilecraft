package com.cybersicilian.exile_core.food.pickle;

import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Pickling;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A pickling crock's batch (rules: {@link Pickling.Crock}): one kind of produce, the brine left and the lid. No tick:
 * the batch is read against {@link FoodStacks#today} whenever it is used, seen or broken. Taken out pickled, the batch
 * becomes what the rules say ({@link Pickling#becomes}), is marked {@link PickleRegistry#PICKLED}, stamped through
 * {@link Cooking#dishCooked} (Cooking XP and the cook's grade) and given its pickled shelf. A batch released unpickled
 * (the crock broken) only has its batch day settled for the days it sat in the crock, at a crock's rate.
 */
public class PicklingCrockBlockEntity extends BlockEntity implements KeepsState, Moves {
    /** The lid: on at 1, and off and put by at 0. */
    public static final int LID = 0;
    private final PartState parts = new PartState(1);

    @Override
    public PartState parts() { return parts; }

    @Override
    public float want(int part) { return getBlockState().getValue(PicklingCrockBlock.SEALED) ? 1 : 0; }

    /** The batch pops out when it is broken; its brine and dates go with it, so a picked-up crock is empty (KeepsState). */
    @Override
    public Set<String> spilledKeys() { return Set.of("food", "brine", "sealed", "filled"); }

    private ItemStack food = ItemStack.EMPTY;
    private Pickling.Crock crock = Pickling.Crock.EMPTY;
    /** The day the first piece of this batch went in. */
    private long filledDay;

    public PicklingCrockBlockEntity(BlockPos pos, BlockState state) {
        super(PickleRegistry.PICKLING_CROCK_BE.get(), pos, state);
    }

    /** What pickles: picklable produce, not already pickled or cured (each keep is one job). */
    public static boolean picklable(ItemStack s) {
        return !s.isEmpty() && s.is(PickleRegistry.PICKLABLE) && !s.has(PickleRegistry.PICKLED.get())
                && !s.has(ExileFood.CURED.get());
    }

    /** The batch (empty when none), for the renderer and the cues. */
    public ItemStack food() { return food; }

    public Pickling.Crock crock() { return crock; }

    /** How far the batch under the lid has pickled, 0 to 1. */
    public double progress() { return crock.progress(today()); }

    long today() { return level == null ? 0L : FoodStacks.today(level); }

    public boolean ready() { return crock.ready(today()); }

    /** One bottle of vinegar poured in; false when the lid is on or the brine already covers a full crock. */
    public boolean pour() {
        if (!crock.takesVinegar()) return false;
        set(crock.pour());
        return true;
    }

    /** As much of {@code held} as the brine covers goes in (taken from the stack); how many went in. */
    public int add(ItemStack held) {
        if (!picklable(held) || (!food.isEmpty() && !held.is(food.getItem()))) return 0;
        int n = crock.room(held.getCount());
        if (n <= 0) return 0;
        ItemStack in = held.split(n);
        if (food.isEmpty()) {
            food = in;
            filledDay = today();
        } else {
            FoodStamp a = food.get(ExileFood.STAMP.get()), b = in.get(ExileFood.STAMP.get());
            if (a != null && b != null) food.set(ExileFood.STAMP.get(), FoodStamp.merge(a, b));
            else if (b != null) food.set(ExileFood.STAMP.get(), b);
            food.grow(n);
        }
        set(crock.add(n, today()));
        return n;
    }

    /** The lid put on by hand; false when there is nothing under it or it is already on. */
    public boolean seal() {
        Pickling.Crock next = crock.seal(today());
        if (next == crock) return false;
        set(next);
        return true;
    }

    /** The pickled batch, for {@code cook}; empty unless the lid is on and the days are done. */
    public ItemStack takeOut(ServerPlayer cook) {
        if (food.isEmpty() || !ready()) return ItemStack.EMPTY;
        ItemStack out = pickle(food, cook);
        clear();
        return out;
    }

    /** The batch as it stands, with no cook (the crock is broken): pickled if done, else settled. */
    public ItemStack release() {
        if (food.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = ready() ? pickle(food, null) : settle(food);
        clear();
        return out;
    }

    private void clear() {
        food = ItemStack.EMPTY;
        set(crock.emptied());
    }

    /** Unpickled produce leaving early: its batch day catches up with the slower ageing in a crock. */
    private ItemStack settle(ItemStack s) {
        FoodStamp st = s.get(ExileFood.STAMP.get());
        long days = today() - filledDay;
        if (st == null || days <= 0 || level == null) return s;
        Spoilage.Storage room = RoomClimates.at(level, worldPosition, RoomClimate.AVERAGE_SUN).storage();
        long day = Spoilage.leaveStorage(st.batchDay(), days, Spoilage.rate(room, Spoilage.Container.CROCK));
        s.set(ExileFood.STAMP.get(), new FoodStamp(day, st.grade(), st.cookLevel(), st.freshDays(), st.rotDays(), st.rots()));
        return s;
    }

    /** The batch out of the brine: renamed where the rules say, marked pickled, stamped today and paid as a dish. */
    private ItemStack pickle(ItemStack in, @Nullable ServerPlayer cook) {
        ItemStack out = becomes(in);
        out.set(PickleRegistry.PICKLED.get(), Unit.INSTANCE);
        Cooking.dishCooked(cook, out, level, null);
        if (cook != null) {
            com.cybersicilian.exile_core.food.FoodStacks.preserved(cook, out);
            NicheActs.credit(cook, NicheMakes.PRESERVE, BuiltInRegistries.ITEM.getKey(out.getItem()), 0);
            com.cybersicilian.exile_core.hints.ExileHints.fire(cook, "exile_core:pickled", out);   // Kitchen's Pickling
        }
        Food f = FoodStacks.food(out);
        FoodStamp s = out.get(ExileFood.STAMP.get());
        if (s != null && f != null) out.set(ExileFood.STAMP.get(), s.withShelf(FoodStacks.shelf(out, f)));
        return out;
    }

    /** {@code in} as the item it pickles into, when that item is in the pack; else the same stack. */
    private static ItemStack becomes(ItemStack in) {
        String id = BuiltInRegistries.ITEM.getKey(in.getItem()).toString();
        String to = Pickling.becomes(id);
        if (to.equals(id)) return in.copy();
        ResourceLocation rl = ResourceLocation.tryParse(to);
        Item target = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
        if (target == null) return in.copy();
        ItemStack out = new ItemStack(target, in.getCount());
        com.cybersicilian.exile_core.contamination.LandContamination.carryBatch(out,
                com.cybersicilian.exile_core.contamination.LandContamination.total(java.util.List.of(in)), out.getCount());   // hot stays hot (#2797)
        return out;
    }

    /** A new crock state: saved, synced, and the lid on the block state matching it. */
    private void set(Pickling.Crock next) {
        crock = next;
        setChanged();
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (state.hasProperty(PicklingCrockBlock.SEALED) && state.getValue(PicklingCrockBlock.SEALED) != next.sealed()) {
            level.setBlock(worldPosition, state.setValue(PicklingCrockBlock.SEALED, next.sealed()), Block.UPDATE_ALL);
        } else {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!food.isEmpty()) tag.put("food", food.save(registries));
        tag.putInt("brine", crock.brine());
        tag.putLong("sealed", crock.sealedDay());
        tag.putLong("filled", filledDay);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        food = tag.contains("food") ? ItemStack.parseOptional(registries, tag.getCompound("food")) : ItemStack.EMPTY;
        long sealed = tag.contains("sealed") ? tag.getLong("sealed") : Pickling.Crock.OPEN;
        // the pieces are the batch's count, so the two can never disagree
        crock = new Pickling.Crock(food.getCount(), tag.getInt("brine"), food.isEmpty() ? Pickling.Crock.OPEN : sealed);
        filledDay = tag.getLong("filled");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
