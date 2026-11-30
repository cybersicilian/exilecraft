package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Food taken off a Twilight Forest drying rack is a dish like any other (#169): the taker gets Cooking XP and the
 * stack its batch stamp, through {@link Cooking#dishCooked}. The rack's own code hands the item over, so a use on a
 * rack names its player here and {@code mixin/DryingRackTakeMixin} claims that name at the take, on the same tick and
 * at the same rack (a hopper's take names no one). Only a drying recipe's own product, not yet stamped, counts: so
 * hanging up jerky again pays nothing.
 */
public final class DryingRackTakes {
    private DryingRackTakes() {}

    private static final ResourceLocation DRYING = ResourceLocation.fromNamespaceAndPath("twilightforest", "drying");

    private record Taker(ServerPlayer player, BlockPos pos, long tick) {}

    private static final ThreadLocal<Taker> TAKER = new ThreadLocal<>();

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
        if (stack.has(ExileFood.STAMP.get()) || FoodTable.INSTANCE.entry(stack.getItem()) == null || !dried(level, stack)) return;
        NicheActs.credit(t.player(), NicheMakes.PRESERVE, BuiltInRegistries.ITEM.getKey(stack.getItem()), 0);
        Cooking.dishCooked(t.player(), stack, level, null);
    }

    private static boolean dried(Level level, ItemStack stack) {
        return level.getRecipeManager().getRecipes().stream().anyMatch(r ->
                DRYING.equals(BuiltInRegistries.RECIPE_TYPE.getKey(r.value().getType()))
                        && r.value().getResultItem(level.registryAccess()).is(stack.getItem()));
    }
}
