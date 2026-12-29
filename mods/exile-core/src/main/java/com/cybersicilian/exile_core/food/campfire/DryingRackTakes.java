package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Food taken off a Twilight Forest drying rack is a dish like any other (#169): the taker gets Cooking XP and the
 * stack its batch stamp, through {@link Cooking#dishCooked}. The rack's own code hands the item over, so a use on a
 * rack names its player here and {@code mixin/DryingRackTakeMixin} claims that name at the take, on the same tick and
 * at the same rack (a hopper's take names no one). Only a drying recipe's own product, not yet stamped, counts: so
 * hanging up jerky again pays nothing. Herbs dried in the apothecary pay Alchemy XP the same way
 * ({@link com.cybersicilian.exile_core.alchemy.Apothecary#rackTaken}, #1184). Leather fresh off the rack
 * ({@code #exile_core:tanned}) is tanning and pays Tailoring instead ({@code exile_core:tan}, #99).
 */
public final class DryingRackTakes {
    private DryingRackTakes() {}

    private static final ResourceLocation DRYING = ResourceLocation.fromNamespaceAndPath("twilightforest", "drying");

    /** Leather a rack dried from a barked hide: tanning, which trains Tailoring (act_xp {@code exile_core:tan}, #99). */
    static final ResourceLocation TAN = ResourceLocation.fromNamespaceAndPath("exile_core", "tan");
    static final TagKey<Item> TANNED = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "tanned"));

    private record Taker(ServerPlayer player, BlockPos pos, long tick) {}

    private static final ThreadLocal<Taker> TAKER = new ThreadLocal<>();

    /** Products a rack has just dried (the very stacks, so one hung up again is not among them); kept weakly. */
    private static final Set<ItemStack> FRESH = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    /** A rack finished drying {@code product} ({@code mixin/DryingRackKeepsMixin}). */
    public static ItemStack dried(ItemStack product) {
        FRESH.add(product);
        return product;
    }

    /** Whether {@code stack} is a product a rack dried, not one hung up already dry. */
    public static boolean fresh(ItemStack stack) { return FRESH.contains(stack); }

    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(e.getLevel().getBlockState(e.getPos()).getBlock());
        if (block.getNamespace().equals("twilightforest") && block.getPath().endsWith("_drying_rack")) {
            TAKER.set(new Taker(p, e.getPos().immutable(), e.getLevel().getGameTime()));
        }
    }

    /** The rack at {@code pos} is handing over {@code stack} (not drying): credit the player using it, if any. */
    public static void taken(Level level, BlockPos pos, ItemStack stack) {
        Taker t = TAKER.get();
        TAKER.remove();
        if (t == null || !t.pos().equals(pos) || t.tick() != level.getGameTime() || stack.isEmpty()) return;
        com.cybersicilian.exile_core.alchemy.Apothecary.rackTaken(t.player(), level, pos, stack);
        if (tanned(t.player(), stack)) return;
        if (stack.has(ExileFood.STAMP.get()) || FoodTable.INSTANCE.entry(stack.getItem()) == null || !dried(level, stack)) return;
        NicheActs.credit(t.player(), NicheMakes.PRESERVE, BuiltInRegistries.ITEM.getKey(stack.getItem()), 0);
        Cooking.dishCooked(t.player(), stack, level, null);
        com.cybersicilian.exile_core.food.FoodStacks.preserved(t.player(), stack);
    }

    /** Leather fresh off a rack ({@code #exile_core:tanned}) pays its taker Tailoring; returns whether it was leather. */
    public static boolean tanned(ServerPlayer player, ItemStack stack) {
        if (!stack.is(TANNED) || !fresh(stack)) return false;
        ActXpTable.award(player, TAN, null, 0);
        return true;
    }

    private static boolean dried(Level level, ItemStack stack) {
        return level.getRecipeManager().getRecipes().stream().anyMatch(r ->
                DRYING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(r.value().getType()))
                        && r.value().getResultItem(level.registryAccess()).is(stack.getItem()));
    }
}
