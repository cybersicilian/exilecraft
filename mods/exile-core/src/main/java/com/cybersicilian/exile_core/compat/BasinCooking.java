package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Create's mixer and press cook (#2924): food a basin recipe makes is a dish like any kitchen's, stamped with today's
 * batch day as it goes into the basin's output and credited to the player who last loaded the basin, by hand or by an
 * item thrown in ({@code create.BasinLoadMixin}), if they are online. That cook gets the grade and Cooking XP through
 * {@link Cooking#dishCooked}, the grade flavoured by what the recipe used up ({@link Cooking#withFlavor}, #3032). The
 * loader must be at hand ({@link #NEAR} blocks, same dimension): a basin left running on funnels while its loader is
 * away is a machine on its own, so its food is stamped at grade 0 and trains nothing, as with no loader at all. The
 * loader is kept in the basin's persistent data, so it outlasts a reload. Server thread only.
 */
public final class BasinCooking {
    private static final String COOK = "exile_core:cook";
    /** How near the loader must stand for the basin's food to count as their cooking. */
    public static final int NEAR = 32;
    /** The basin a recipe is being applied to now and its input stacks before it began ({@code BasinRecipeCookMixin}). */
    @Nullable
    private static BasinBlockEntity applying;
    private static List<ItemStack> before = List.of();

    private BasinCooking() {}

    /** {@code player} loaded the basin: they cook what it makes next. Fake players (deployers) are not cooks. */
    public static void loaded(BasinBlockEntity basin, ServerPlayer player) {
        if (player instanceof FakePlayer) return;
        CompoundTag data = basin.getPersistentData();
        if (data.hasUUID(COOK) && data.getUUID(COOK).equals(player.getUUID())) return;
        data.putUUID(COOK, player.getUUID());
        basin.setChanged();
    }

    /** The player who last loaded the basin, if online and at hand. */
    @Nullable
    public static ServerPlayer cook(BasinBlockEntity basin) {
        CompoundTag data = basin.getPersistentData();
        if (!data.hasUUID(COOK) || !(basin.getLevel() instanceof ServerLevel level)) return null;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(data.getUUID(COOK));
        return p != null && p.level() == level && p.blockPosition().closerThan(basin.getBlockPos(), NEAR) ? p : null;
    }

    /** A recipe starts using up the basin's inputs (not a test run). */
    public static void applying(BasinBlockEntity basin) {
        applying = basin;
        before = stacks(basin.getInputInventory());
    }

    /** The recipe is done. */
    public static void applied() {
        applying = null;
        before = List.of();
    }

    /** The basin takes {@code outputs} for real: each food among them is cooked, in place, before it goes in. */
    public static void outputs(BasinBlockEntity basin, List<ItemStack> outputs) {
        Level level = basin.getLevel();
        if (level == null || level.isClientSide()) return;
        ServerPlayer cook = null;
        List<ItemStack> used = null;
        for (ItemStack out : outputs) {
            if (out.isEmpty() || FoodStacks.food(out) == null) continue;
            if (used == null) {
                cook = cook(basin);
                used = basin == applying ? used(before, basin.getInputInventory()) : List.of();
            }
            if (cook == null) Cooking.dishCooked(null, out, level, null);
            else Cooking.dishCooked(cook, out, level, null, Cooking.withFlavor(Cooking.rollGrade(cook), used),
                    Cooking.baseLevel(cook));
        }
    }

    /** What went out of each slot between {@code before} and now. */
    static List<ItemStack> used(List<ItemStack> before, IItemHandler now) {
        List<ItemStack> used = new ArrayList<>();
        for (int i = 0; i < before.size(); i++) {
            ItemStack was = before.get(i);
            if (was.isEmpty()) continue;
            ItemStack is = i < now.getSlots() ? now.getStackInSlot(i) : ItemStack.EMPTY;
            int gone = ItemStack.isSameItemSameComponents(was, is) ? was.getCount() - is.getCount() : was.getCount();
            if (gone > 0) used.add(was.copyWithCount(gone));
        }
        return used;
    }

    private static List<ItemStack> stacks(IItemHandler inv) {
        List<ItemStack> out = new ArrayList<>(inv.getSlots());
        for (int i = 0; i < inv.getSlots(); i++) out.add(inv.getStackInSlot(i).copy());
        return out;
    }
}
