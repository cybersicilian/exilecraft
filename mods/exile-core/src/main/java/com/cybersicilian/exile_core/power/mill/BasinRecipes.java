package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import net.minecraft.core.registries.BuiltInRegistries;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.millstone.MillingRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/** Read the installed millstone recipes. No copied ore lists, chance rolls during preview or
 * guess at a mod's output. Only the optional provider touches Create's recipe classes. */
final class BasinRecipes {
    private static final boolean CREATE = ModList.get().isLoaded("create");
    private BasinRecipes() {}

    record Plan(ResourceLocation id, int duration, List<ItemStack> ceiling, ItemStack primary,
                Function<RandomSource,List<ItemStack>> roll) {
        // One shaft revolution for a 150-tick grind. Recipes taking longer still need more turns.
        double cost() { return Math.max(1,duration)*8.0; }

        int ticks(float rpm) {
            return rpm == 0 ? 0 : (int)Math.ceil(cost()/Math.abs(rpm));
        }
    }

    @Nullable static Plan get(Level level, ItemStack feed) {
        return CREATE && !feed.isEmpty() ? Provider.get(level,feed) : null;
    }

    static void record(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos shaft,
                       List<ItemStack> results) {
        if (CREATE && !results.isEmpty()) Provider.record(level,shaft,results);
    }

    private static final class Provider {
        static void record(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos shaft,
                           List<ItemStack> results) {
            if (!level.hasChunkAt(shaft) ||
                    !(level.getBlockEntity(shaft) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity drive)
                    || drive.getSpeed()==0 || !drive.hasNetwork()) return;
            if (results.stream().anyMatch(s->BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals("create:wheat_flour")))
                WorkEvidence.nearby(level,shaft.below(),"flour");
            for (var source:drive.getOrCreateNetwork().sources.keySet()) {
                if (source.isRemoved() || !level.hasChunkAt(source.getBlockPos()) || source.getGeneratedSpeed()==0
                        || source.getSpeed()!=source.getGeneratedSpeed()) continue;
                String action=switch(BuiltInRegistries.BLOCK.getKey(source.getBlockState().getBlock()).toString()) {
                    case "create:water_wheel","create:large_water_wheel","create:windmill_bearing" -> "mill";
                    case "createhorsepower:horse_crank" -> "horse_mill";
                    default -> "";
                };
                if (!action.isEmpty()) {
                    WorkEvidence.nearby(level,shaft.below(),action);
                    return;
                }
            }
        }

        @Nullable static Plan get(Level level, ItemStack feed) {
            var tray = new ItemStackHandler(1);
            tray.setStackInSlot(0,feed.copyWithCount(1));
            var input = new RecipeWrapper(tray);
            net.minecraft.world.item.crafting.RecipeHolder<?> holder = AllRecipeTypes.MILLING.find(input,level).orElse(null);
            if (holder == null || !(holder.value() instanceof MillingRecipe recipe)
                    || !recipe.matches(input,level) || recipe.getIngredients().size()!=1
                    || !recipe.getFluidIngredients().isEmpty() || !recipe.getFluidResults().isEmpty()) return null;
            var ceiling = new ArrayList<ItemStack>();
            ItemStack primary = ItemStack.EMPTY;
            for (var out : recipe.getRollableResults()) {
                var stack = out.getStack();
                if (stack.isEmpty() || out.getChance() <= 0) continue;
                ceiling.add(stack.copy());
                if (primary.isEmpty() && out.getChance() >= 1) primary = stack.copy();
            }
            if (ceiling.isEmpty()) return null;
            int time = recipe.getProcessingDuration();
            return new Plan(holder.id(),time>0 ? time : 100,List.copyOf(ceiling),primary,recipe::rollResults);
        }
    }
}
