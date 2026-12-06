package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.hunt.pelt.SaltRecipe;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A larder's four hooks (rules: {@link Curing}). Each hook holds one salted raw cut and its {@link Curing.Hook}: about
 * every ten seconds the hooks are brought up to today, reading the room's storage band once (the season reaches it
 * through the room's outdoor climate), so a shed cures in Salting and not in Highsun. A cut taken down cured is
 * stamped through {@link Cooking#dishCooked} (Cooking XP, the cook's grade plus the Curing Chamber's aged grades) and
 * marked {@link ExileFood#CURED}; one taken down early only has its batch day settled for the rooms it hung in.
 */
public class LarderBlockEntity extends BlockEntity {
    /** The Cooking perk that ages cured cuts (Cellar branch, Cooking 5). */
    public static final String CURING_CHAMBER = "cooking.curing_chamber";
    private static final long CHECK_TICKS = 200;

    private final ItemStack[] cuts = new ItemStack[Curing.HOOKS];
    private final Curing.Hook[] hooks = new Curing.Hook[Curing.HOOKS];

    public LarderBlockEntity(BlockPos pos, BlockState state) {
        super(ExileFood.LARDER_BE.get(), pos, state);
        Arrays.fill(cuts, ItemStack.EMPTY);
    }

    /** What hangs: a salted raw cut of meat or fish, not yet cured. */
    public static boolean hangable(ItemStack s) {
        return !s.isEmpty() && s.has(Pelts.SALTED.get()) && !s.has(ExileFood.CURED.get())
                && (s.is(SaltRecipe.RAW_MEAT) || s.is(SaltRecipe.RAW_FISH));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LarderBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % CHECK_TICKS == 0) be.advance();
    }

    /** The cut on hook {@code i} (empty when none), for the renderer. */
    public ItemStack cut(int i) { return cuts[i]; }

    /** Whether hook {@code i}'s cut is cured, for the renderer. */
    public boolean cured(int i) { return hooks[i] != null && hooks[i].cured(); }

    private long today() { return level == null ? 0L : FoodStacks.today(level); }

    /** Brings every hook up to today; the room is read once, and only when a hook needs it. */
    private void advance() {
        if (level == null) return;
        long today = today();
        Spoilage.Storage room = null;
        boolean changed = false, cureChanged = false;
        for (int i = 0; i < hooks.length; i++) {
            Curing.Hook h = hooks[i];
            if (h == null || h.lastDay() >= today) continue;
            if (room == null) room = RoomClimates.at(level, worldPosition, RoomClimate.AVERAGE_SUN).storage();
            Curing.Hook next = h.advance(today, room);
            cureChanged |= next.cured() != h.cured();
            hooks[i] = next;
            changed = true;
        }
        if (changed) setChanged();
        if (cureChanged) sync();
    }

    /** Hangs one of {@code held} on the first free hook; false when the larder is full. */
    public boolean hang(ItemStack held) {
        int i = Curing.free(hooks);
        if (i < 0 || !hangable(held)) return false;
        cuts[i] = held.split(1);
        hooks[i] = Curing.Hook.hung(today());
        setChanged();
        sync();
        return true;
    }

    /** Takes down the most-cured cut for {@code cook}; empty when nothing hangs. */
    public ItemStack takeDown(ServerPlayer cook) {
        advance();
        int i = Curing.pick(hooks);
        return i < 0 ? ItemStack.EMPTY : unhook(i, cook);
    }

    /** Everything on the hooks, taken down with no cook (the larder is broken). */
    public List<ItemStack> release() {
        advance();
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < hooks.length; i++) if (hooks[i] != null) out.add(unhook(i, null));
        return out;
    }

    private ItemStack unhook(int i, @Nullable ServerPlayer cook) {
        ItemStack cut = cuts[i];
        Curing.Hook h = hooks[i];
        cuts[i] = ItemStack.EMPTY;
        hooks[i] = null;
        setChanged();
        sync();
        return h.cured() ? cure(cut, h, cook) : settle(cut, h);
    }

    /** An uncured cut: its batch day catches up with the rooms it hung in. */
    private static ItemStack settle(ItemStack cut, Curing.Hook h) {
        FoodStamp s = cut.get(ExileFood.STAMP.get());
        if (s != null) {
            cut.set(ExileFood.STAMP.get(),
                    new FoodStamp(h.settledBatchDay(s.batchDay()), s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
        }
        return cut;
    }

    /** A cured cut: marked, stamped today with the cook's grade (and the aged grades), and paid as a dish. */
    private ItemStack cure(ItemStack cut, Curing.Hook h, @Nullable ServerPlayer cook) {
        cut.set(ExileFood.CURED.get(), Unit.INSTANCE);
        if (cook == null) {
            Cooking.dishCooked(null, cut, level, null);
        } else {
            int aged = Curing.agedGrades(h.coolDays(), ExileSkills.has(cook, CURING_CHAMBER));
            int grade = Math.min(ExileFood.CFG.maxGrade(), Cooking.rollGrade(cook) + aged);
            Cooking.dishCooked(cook, cut, level, null, grade, Cooking.baseLevel(cook));
            NicheActs.credit(cook, NicheMakes.PRESERVE, BuiltInRegistries.ITEM.getKey(cut.getItem()), 0);
        }
        Food food = FoodStacks.food(cut);
        FoodStamp s = cut.get(ExileFood.STAMP.get());
        if (s != null && food != null) cut.set(ExileFood.STAMP.get(), s.withShelf(FoodStacks.shelf(cut, food)));
        return cut;
    }

    private void sync() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (int i = 0; i < hooks.length; i++) {
            Curing.Hook h = hooks[i];
            if (h == null || cuts[i].isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("hook", i);
            e.put("item", cuts[i].save(registries));
            e.putLong("last", h.lastDay());
            e.putDouble("cool", h.coolDays());
            e.putDouble("kept", h.keptDays());
            e.putLong("hung", h.hungDays());
            list.add(e);
        }
        tag.put("hooks", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Arrays.fill(cuts, ItemStack.EMPTY);
        Arrays.fill(hooks, null);
        for (Tag t : tag.getList("hooks", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            int i = e.getInt("hook");
            if (i < 0 || i >= hooks.length) continue;
            ItemStack cut = ItemStack.parseOptional(registries, e.getCompound("item"));
            if (cut.isEmpty()) continue;
            cuts[i] = cut;
            hooks[i] = new Curing.Hook(e.getLong("last"), e.getDouble("cool"), e.getDouble("kept"), e.getLong("hung"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
