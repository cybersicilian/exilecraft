package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.hunt.pelt.SaltRecipe;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks;
import java.util.UUID;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Hooks that cure (rules: {@link Curing}), shared by the larder's four and the curing chamber's chains (#2374). Each
 * hook holds one salted raw cut, or a cheese wheel in a net (#2362), with its {@link Curing.Hook}. A cut taken down
 * cured is stamped through {@link Cooking#dishCooked} (Cooking XP, the cook's grade plus the Curing Chamber's aged
 * grades) and marked {@link ExileFood#CURED}; one taken down early only has its batch day settled for the rooms it hung
 * in. A wheel is never salted and never cured: it only ages, and comes down graded up only with the perk.
 */
public final class CuringRack {
    /** The Cooking perk that ages cured cuts and cheese (Cellar branch, Cooking 5). */
    public static final String CURING_CHAMBER = "cooking.curing_chamber";
    /** Cheese wheels that age on a hook (Expanded Delight's cask wheels). */
    public static final TagKey<Item> AGEABLE_CHEESE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ageable_cheese"));

    /**
     * One hook as the look-at panel shows it (#2363): what hangs, its whole cool days, the cool days of its next step
     * ({@link Curing#nextStep}; 0 when nothing more comes) and whether it is cured.
     */
    public record Mark(ItemStack item, int days, int next, boolean cured) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Mark::item, ByteBufCodecs.VAR_INT, Mark::days,
                ByteBufCodecs.VAR_INT, Mark::next, ByteBufCodecs.BOOL, Mark::cured, Mark::new);
        public static final StreamCodec<RegistryFriendlyByteBuf, List<Mark>> LIST = STREAM_CODEC.apply(ByteBufCodecs.list());
    }

    private final ItemStack[] cuts;
    private final Curing.Hook[] hooks;
    private final UUID[] stockedBy;

    public CuringRack(int size) {
        cuts = new ItemStack[size];
        hooks = new Curing.Hook[size];
        stockedBy = new UUID[size];
        Arrays.fill(cuts, ItemStack.EMPTY);
    }

    public int size() { return hooks.length; }

    /** What hangs on hook {@code i} (empty when none), for the renderers. */
    public ItemStack cut(int i) { return cuts[i]; }

    /** Raw elapsed days and measured effective cool days. Detached racks are outside the
     * chamber view. A wheel or waxed cut keeps the original rest and grade rules. */
    public long daysOnHook(int i) { return hooks[i]==null ? 0 : hooks[i].hungDays(); }
    public double coolDays(int i) { return hooks[i]==null ? 0 : hooks[i].coolDays(); }
    public long lastSampleDay(int i) { return hooks[i]==null ? 0 : hooks[i].lastDay(); }

    /** Whether hook {@code i}'s cut is still curing: it turns in the draught; a cured cut and a heavy wheel hang still. */
    public boolean curing(int i) { return hooks[i] != null && !hooks[i].cured() && !rests(cuts[i]); }

    /** How far hook {@code i}'s cut has cured, 0 to 1; 0 for none and for a wheel, which only ages. */
    public float cure(int i) { return hooks[i] == null || rests(cuts[i]) ? 0 : (float) hooks[i].progress(); }

    /** A cheese wheel that ages on a hook. */
    public static boolean cheese(ItemStack s) { return !s.isEmpty() && s.is(AGEABLE_CHEESE); }

    public static boolean waxable(ItemStack cut) {
        if (cut.isEmpty()) return false;
        if (cheese(cut)) return true;
        String name = BuiltInRegistries.ITEM.getKey(cut.getItem()).getPath();
        return cut.has(net.minecraft.core.component.DataComponents.FOOD)
                && (name.equals("cheese") || name.endsWith("_cheese_wheel") || name.equals("sausage")
                || name.endsWith("_sausage") || name.equals("sausage_with_cheese"));
    }

    public static boolean waxed(ItemStack cut) {
        return OddJobsWaveNinePerks.isPreserved(cut,OddJobsWaveNinePerks.WAXED_RIND_KEY) && waxable(cut);
    }

    private static boolean rests(ItemStack cut) { return cheese(cut) || waxed(cut); }

    /** What hangs: a salted raw cut of meat or fish, not yet cured, or a cheese wheel. */
    public static boolean hangable(ItemStack s) {
        if (waxed(s)) return true;
        if (s.isEmpty() || s.has(ExileFood.CURED.get())) return false;
        return cheese(s) || s.has(Pelts.SALTED.get()) && (s.is(SaltRecipe.RAW_MEAT) || s.is(SaltRecipe.RAW_FISH));
    }

    /**
     * Why {@code held} won't hang, cued to {@code player} at {@code at} (#2549): an unsalted raw cut wants salt (a ghost
     * of the salts), a cut already cured is done. False, with no cue, for anything that is no cut at all, so a block
     * still places against the frame.
     */
    public static boolean refuse(ServerPlayer player, BlockPos at, ItemStack held) {
        if (!refused(held)) return false;
        if (held.has(ExileFood.CURED.get())) Cue.no(player, at, Why.DONE);
        else Cue.want(player, at, salts());
        return true;
    }

    /** A raw cut a hook turns away with a reason: unsalted, or cured already. Both sides ask, so they agree. */
    public static boolean refused(ItemStack held) {
        if (held.isEmpty() || !(held.is(SaltRecipe.RAW_MEAT) || held.is(SaltRecipe.RAW_FISH))) return false;
        return held.has(ExileFood.CURED.get()) || !held.has(Pelts.SALTED.get());
    }

    /** The salts a cut takes, for the ghost: the {@code c:dusts/salt} tag's, then Core's rock salt. */
    private static ItemStack[] salts() {
        List<ItemStack> out = new ArrayList<>(Arrays.asList(Cue.of(SaltRecipe.SALT)));
        out.add(new ItemStack(com.cybersicilian.exile_core.alchemy.AlchemyRegistry.ROCK_SALT.get()));
        return out.toArray(ItemStack[]::new);
    }

    /** Brings every hook up to {@code today}; the room is asked once, and only when a hook needs it. True when any moved. */
    public boolean advance(long today, Supplier<Spoilage.Storage> roomNow) {
        return advance(today, roomNow, 1);
    }

    boolean advance(long today, Supplier<Spoilage.Storage> roomNow, double speed) {
        Spoilage.Storage room = null;
        boolean changed = false;
        for (int i = 0; i < hooks.length; i++) {
            Curing.Hook h = hooks[i];
            if (h == null || h.lastDay() >= today) continue;
            if (room == null) room = roomNow.get();
            var elapsed = h.advance(today, room);
            // Only cool time accelerates. Spoilage and time actually hung stay on the calendar.
            hooks[i] = new Curing.Hook(today, h.coolDays() + (elapsed.coolDays() - h.coolDays()) * speed,
                    waxed(cuts[i]) ? h.keptDays() : elapsed.keptDays(), elapsed.hungDays());
            changed = true;
        }
        return changed;
    }

    /** Hangs one of {@code held} on the first free hook; false when every hook is full or it doesn't hang. */
    public boolean hang(ItemStack held, long today) {
        return hang(held,today,null);
    }

    boolean hang(ItemStack held, long today, @Nullable UUID stocker) {
        int i = Curing.free(hooks);
        if (i < 0 || !hangable(held)) return false;
        cuts[i] = held.split(1);
        stockedBy[i] = stocker;
        hooks[i] = Curing.Hook.hung(today);
        return true;
    }

    /** A single trained character supplied every hook. Never spend an unfinished or spoiled portion. */
    boolean stocked(long today) {
        if (hooks.length != Curing.HOOKS || stockedBy[0] == null) return false;
        for (int i=0;i<hooks.length;i++) {
            var h = hooks[i];
            if (h == null || !stockedBy[0].equals(stockedBy[i])) return false;
            if (!rests(cuts[i]) && !h.cured()) return false;
            if (waxed(cuts[i]) && cuts[i].is(SaltRecipe.RAW_MEAT)) return false;
            if (FoodStacks.stage(settle(cuts[i].copy(),h),today).ordinal() >= Spoilage.Stage.SPOILING.ordinal()) return false;
        }
        return true;
    }

    /** Takes down the most-cured cut for {@code cook} (null: nobody, as when the rack breaks); empty when none hangs. */
    public ItemStack takeDown(Level level, @Nullable ServerPlayer cook) {
        int i = Curing.pick(hooks);
        return i < 0 ? ItemStack.EMPTY : unhook(i, level, cook);
    }

    /**
     * Takes down the most-cured cut that {@code which} accepts (#2582, the curing chamber's panel and its "cured only"
     * setting); with {@code readyOnly}, only a cured cut or a wheel (a wheel never cures, it only ages). Empty when none.
     */
    public ItemStack takeDown(Level level, @Nullable ServerPlayer cook, Predicate<ItemStack> which, boolean readyOnly) {
        int best = -1;
        for (int i = 0; i < hooks.length; i++) {
            Curing.Hook h = hooks[i];
            if (h == null || !which.test(cuts[i]) || readyOnly && !cheese(cuts[i]) && (waxed(cuts[i]) || !h.cured())) continue;
            if (best < 0 || h.coolDays() > hooks[best].coolDays()) best = i;
        }
        return best < 0 ? ItemStack.EMPTY : unhook(best, level, cook);
    }

    /** Everything on the hooks, taken down with no cook. */
    public List<ItemStack> release(Level level) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < hooks.length; i++) if (hooks[i] != null) out.add(unhook(i, level, null));
        return out;
    }

    /** Each filled hook as the look-at panel shows it to a looker with or without the perk. */
    public List<Mark> marks(boolean curingChamber) {
        List<Mark> out = new ArrayList<>();
        for (int i = 0; i < hooks.length; i++) {
            Curing.Hook h = hooks[i];
            if (h == null) continue;
            boolean wheel = rests(cuts[i]);
            out.add(new Mark(cuts[i].copyWithCount(1), (int) Math.floor(h.coolDays()),
                    waxed(cuts[i]) && !cheese(cuts[i]) ? 0 : Curing.nextStep(h.coolDays(), wheel, curingChamber), !wheel && h.cured()));
        }
        return out;
    }

    private ItemStack unhook(int i, Level level, @Nullable ServerPlayer cook) {
        ItemStack cut = cuts[i];
        Curing.Hook h = hooks[i];
        cuts[i] = ItemStack.EMPTY;
        hooks[i] = null;
        stockedBy[i] = null;
        if (cheese(cut)) return age(cut, h, level, cook);
        return !waxed(cut) && h.cured() ? cure(cut, h, level, cook) : settle(cut, h);
    }

    /** An uncured cut or a wheel: its batch day catches up with the rooms it hung in. */
    private static ItemStack settle(ItemStack cut, Curing.Hook h) {
        FoodStamp s = cut.get(ExileFood.STAMP.get());
        if (s != null) {
            cut.set(ExileFood.STAMP.get(),
                    new FoodStamp(h.settledBatchDay(s.batchDay()), s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
        }
        return cut;
    }

    /** A cured cut: marked, stamped today with the cook's grade (and the aged grades), and paid as a dish. */
    private static ItemStack cure(ItemStack cut, Curing.Hook h, Level level, @Nullable ServerPlayer cook) {
        cut.set(ExileFood.CURED.get(), Unit.INSTANCE);
        if (cook == null) {
            Cooking.dishCooked(null, cut, level, null);
        } else {
            int aged = Curing.agedGrades(h.coolDays(), ExileSkills.has(cook, CURING_CHAMBER));
            int flavoured = Cooking.withFlavor(Cooking.rollGrade(cook), java.util.List.of(cut));   // a savoury or spiced cut (#3032)
            int grade = Math.min(ExileFood.CFG.maxGrade(), flavoured + aged);
            Cooking.dishCooked(cook, cut, level, null, grade, Cooking.baseLevel(cook));
            com.cybersicilian.exile_core.food.FoodStacks.preserved(cook, cut);
            NicheActs.credit(cook, NicheMakes.PRESERVE, BuiltInRegistries.ITEM.getKey(cut.getItem()), 0);
            com.cybersicilian.exile_core.hints.ExileHints.fire(cook, "exile_core:cured", cut);   // Kitchen's The larder
        }
        Food food = FoodStacks.food(cut);
        FoodStamp s = cut.get(ExileFood.STAMP.get());
        if (s != null && food != null) cut.set(ExileFood.STAMP.get(), s.withShelf(FoodStacks.shelf(cut, food)));
        return cut;
    }

    /** A wheel: settled like an uncured cut, then, with the perk, its own grade raised by the aged grades. No XP. */
    private static ItemStack age(ItemStack wheel, Curing.Hook h, Level level, @Nullable ServerPlayer cook) {
        settle(wheel, h);
        int aged = cook == null ? 0 : Curing.agedCheeseGrades(h.coolDays(), ExileSkills.has(cook, CURING_CHAMBER));
        if (aged <= 0) return wheel;
        FoodStamp s = wheel.get(ExileFood.STAMP.get());
        int grade = Math.min(ExileFood.CFG.maxGrade(), (s == null ? 0 : s.grade()) + aged);
        if (s == null) FoodStacks.stampCooked(wheel, level, grade, 0);
        else wheel.set(ExileFood.STAMP.get(), new FoodStamp(s.batchDay(), grade, s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
        com.cybersicilian.exile_core.food.FoodStacks.preserved(cook, wheel);
        NicheActs.credit(cook, NicheMakes.PRESERVE, BuiltInRegistries.ITEM.getKey(wheel.getItem()), 0);
        return wheel;
    }

    /** The filled hooks, each with its index, the item and its cure. */
    public ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < hooks.length; i++) {
            Curing.Hook h = hooks[i];
            if (h == null || cuts[i].isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("hook", i);
            if (stockedBy[i] != null) e.putUUID("stocker",stockedBy[i]);
            e.put("item", cuts[i].save(registries));
            e.putLong("last", h.lastDay());
            e.putDouble("cool", h.coolDays());
            e.putDouble("kept", h.keptDays());
            e.putLong("hung", h.hungDays());
            list.add(e);
        }
        return list;
    }

    /** Replaces every hook with {@code list} ({@link #save}'s form). */
    public void load(ListTag list, HolderLookup.Provider registries) {
        Arrays.fill(cuts, ItemStack.EMPTY);
        Arrays.fill(hooks, null);
        Arrays.fill(stockedBy, null);
        for (Tag t : list) {
            CompoundTag e = (CompoundTag) t;
            int i = e.getInt("hook");
            if (i < 0 || i >= hooks.length) continue;
            ItemStack cut = ItemStack.parseOptional(registries, e.getCompound("item"));
            if (cut.isEmpty()) continue;
            cuts[i] = cut;
            stockedBy[i] = e.hasUUID("stocker") ? e.getUUID("stocker") : null;
            hooks[i] = new Curing.Hook(e.getLong("last"), e.getDouble("cool"), e.getDouble("kept"), e.getLong("hung"));
        }
    }
}
