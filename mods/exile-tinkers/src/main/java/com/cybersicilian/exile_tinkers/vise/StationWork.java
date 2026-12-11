package com.cybersicilian.exile_tinkers.vise;

import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.IDisplayTinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;

/**
 * The Tinker Station's work on a finished piece at the gunsmith's vise, by hand (#2559; the station's menu, and the
 * Tinkers and scorched anvils', is retired by Exile Core's {@code RetiredStations}). Every {@code
 * tconstruct:tinker_station} recipe but tool building (that is assembly on a bench) runs here as it is, so a pack or
 * mod recipe joins without code: clamp a Tinkers tool or armour piece, lay one thing on it and strike with a hammer.
 * <ul>
 *   <li>a material or a repair kit mends it, as far as the stack it came from goes;</li>
 *   <li>a modifier's item (a reinforcement, a crystal, an upgrade or ability item, redstone for Haste) seats that
 *       modifier; a modifier that takes several items finds the rest in the smith's inventory;</li>
 *   <li>a part swaps the piece's part of that kind for it, keeping every modifier (the part comes off in its place).</li>
 * </ul>
 * A stackable fitting brings the smith's matching stack with it, as a full station slot would ({@link HandBench}).
 * Registered after the worktable's work, so a wet sponge still strips and a sky slime crystal still extracts.
 */
public final class StationWork implements ItemFitter {
    public static final StationWork INSTANCE = new StationWork();

    private StationWork() {
    }

    @Override
    public boolean handles(ItemStack held) {
        return held.getItem() instanceof IModifiable && !com.cybersicilian.exile_tinkers.bridge.Hollowing.isHollowed(held);
    }

    /**
     * Whether some station recipe takes the fitting: on its own (repair, part swap, most modifiers), or as one of the
     * inputs of a modifier whose other inputs come from the inventory on the strike.
     */
    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        Level level = level();
        if (level == null || !handles(held) || fitting.isEmpty()) {
            return false;
        }
        HandBench probe = HandBench.probe(held, fitting.copyWithCount(1), level);
        for (ITinkerStationRecipe recipe : recipes(level)) {
            if (recipe.matches(probe, level) || keySlot(recipe, fitting) >= 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        return false;   // a part swap gives back the old part, and the worked piece is a new stack: seatInto does it
    }

    @Override
    public Optional<ItemStack> seatInto(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!handles(held) || fitting.isEmpty()) {
            return Optional.empty();
        }
        Level level = smith.level();
        List<ITinkerStationRecipe> recipes = recipes(level);
        for (ITinkerStationRecipe recipe : recipes) {
            HandBench alone = HandBench.alone(held, fitting.copy(), smith);
            if (recipe.matches(alone, level)) {
                Optional<ItemStack> done = work(recipe, alone, smith);
                if (done.isPresent()) {
                    return done;
                }
            }
        }
        for (ITinkerStationRecipe recipe : recipes) {   // modifiers of several inputs, the rest from the inventory
            int key = keySlot(recipe, fitting);
            if (key < 0 || !(recipe instanceof IDisplayTinkerStationRecipe display)) {
                continue;
            }
            HandBench bench = HandBench.gather(display.getInputCount(), display::getDisplayItems, held, fitting.copy(),
                    key, smith);
            if (bench != null && recipe.matches(bench, level)) {
                Optional<ItemStack> done = work(recipe, bench, smith);
                if (done.isPresent()) {
                    return done;
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        return ItemStack.EMPTY;   // taking a modifier off is the worktable's work: a wet sponge laid and struck
    }

    /** The recipe's result for this bench, its inputs spent and its leftovers given back; empty if it fails. */
    private static Optional<ItemStack> work(ITinkerStationRecipe recipe, HandBench bench, ServerPlayer smith) {
        RecipeResult<LazyToolStack> result = recipe.getValidatedResult(bench, smith.level().registryAccess());
        if (!result.isSuccess()) {
            return Optional.empty();
        }
        LazyToolStack made = result.getResult();
        recipe.updateInputs(made, bench, true);
        bench.finish();
        return Optional.of(made.getStack());
    }

    /**
     * The input a fitting fills in a recipe of several inputs that lists its items (a modifier of two or more
     * ingredients), or -1. Recipes of one input are matched whole, with the fitting alone.
     */
    private static int keySlot(ITinkerStationRecipe recipe, ItemStack fitting) {
        if (!(recipe instanceof IDisplayTinkerStationRecipe display) || display.getInputCount() < 2) {
            return -1;
        }
        for (int i = 0; i < display.getInputCount(); i++) {
            if (HandBench.accepts(display.getDisplayItems(i), fitting, 1)) {
                return i;
            }
        }
        return -1;
    }

    /** The station's recipes the vise runs: all but tool building, which is assembly on a bench. */
    private static List<ITinkerStationRecipe> recipes(Level level) {
        return level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get()).stream()
                .map(RecipeHolder::value).filter(r -> !(r instanceof ToolBuildingRecipe)).toList();
    }

    private static @Nullable Level level() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.overworld();
    }
}
