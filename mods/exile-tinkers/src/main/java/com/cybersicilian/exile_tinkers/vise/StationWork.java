package com.cybersicilian.exile_tinkers.vise;

import java.util.ArrayList;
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
import slimeknights.tconstruct.library.tools.definition.module.material.ToolPartsHook;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IToolPart;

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
    /** Tinkers' placeholder for a part with no material: there is no such part to hand back. */
    private static final String UNKNOWN = "tconstruct:unknown";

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
        ItemStack before = bench.getTinkerableStack().copy();
        List<ItemStack> consumed = new ArrayList<>();
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            for (int i=0;i<bench.getInputCount();i++) consumed.add(bench.getInput(i).copy());
        }
        recipe.updateInputs(made, bench, true);
        for (int i=0;i<consumed.size();i++) {
            var left=bench.getInput(i);
            if (left.getCount()>=consumed.get(i).getCount() && ItemStack.isSameItemSameComponents(left,consumed.get(i)))
                consumed.set(i,ItemStack.EMPTY);
        }
        bench.finish();
        ItemStack worked = made.getStack();
        var swapped=com.cybersicilian.exile_tinkers.forge.PartState.replaceFromVise(before,worked,consumed,
                recipe instanceof slimeknights.tconstruct.tables.recipe.TinkerStationPartSwapping);
        cameOff(before, worked, swapped).forEach(part -> HandBench.give(smith, part));
        return Optional.of(worked);
    }

    /**
     * The parts a swap took off the piece: for each part whose material changed, that part in the material it had,
     * as salvage would give it ({@code station/Salvage}: each part of its own material, and a broken piece loses its
     * first part, the one that broke). Tinkers' own part swap spends the old part, so the vise hands it back itself.
     */
    private static List<ItemStack> cameOff(ItemStack before, ItemStack after, java.util.Set<Integer> swapped) {
        if (!(before.getItem() instanceof IModifiable modifiable) || before.getItem() != after.getItem()
                || !ToolStack.isInitialized(before) || !ToolStack.isInitialized(after)) {
            return List.of();
        }
        List<IToolPart> parts = ToolPartsHook.parts(modifiable.getToolDefinition());
        ToolStack was = ToolStack.from(before);
        MaterialNBT old = was.getMaterials();
        MaterialNBT now = ToolStack.from(after).getMaterials();
        List<ItemStack> off = new ArrayList<>();
        for (int i = 0; i < Math.min(parts.size(), Math.min(old.size(), now.size())); i++) {
            String had = old.get(i).getVariant().toString();
            if ((!swapped.contains(i) && had.equals(now.get(i).getVariant().toString())) || had.equals(UNKNOWN)
                    || i == 0 && was.isBroken()) {
                continue;
            }
            off.add(com.cybersicilian.exile_tinkers.forge.PartState.recover(before,was,i,
                    parts.get(i).withMaterial(old.get(i).getVariant())));
        }
        return off;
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

    /**
     * The ids of the station recipes that take the fitting on this item, and how (whole, or as a listed input): what a
     * test names when the vise takes something it should refuse.
     */
    public static List<String> takers(ItemStack held, ItemStack fitting) {
        Level level = level();
        List<String> out = new ArrayList<>();
        if (level == null || held.isEmpty() || fitting.isEmpty()) {
            return out;
        }
        HandBench probe = HandBench.probe(held, fitting.copyWithCount(1), level);
        for (RecipeHolder<ITinkerStationRecipe> holder : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            ITinkerStationRecipe recipe = holder.value();
            if (recipe instanceof ToolBuildingRecipe) {
                continue;
            }
            if (recipe.matches(probe, level)) {
                out.add(holder.id() + " (whole)");
            } else if (keySlot(recipe, fitting) >= 0) {
                out.add(holder.id() + " (input " + keySlot(recipe, fitting) + ")");
            }
        }
        return out;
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
