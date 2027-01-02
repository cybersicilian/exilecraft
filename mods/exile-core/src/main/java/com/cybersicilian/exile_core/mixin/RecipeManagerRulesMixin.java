package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.recipes.RecipeRules;
import com.cybersicilian.exile_core.crafting.rules.RecipeRuleFiles;
import com.cybersicilian.exile_core.smelting.ThermalRecipe;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The pack's recipe rules ({@link RecipeRuleFiles}) applied inside the recipe load. Before parsing, every recipe whose
 * id a {@code remove} rule names is dropped from the loaded JSON, which is what a {@code neoforge:false} override of
 * that id did. After parsing, type and output rules drop what they match. Both happen before the load returns, so no
 * other mod's reload listener or the client sync sees a removed recipe.
 */
@Mixin(RecipeManager.class)
abstract class RecipeManagerRulesMixin {
    @Shadow @Final private HolderLookup.Provider registries;

    @ModifyVariable(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"), argsOnly = true)
    private Map<ResourceLocation, JsonElement> exile$removeById(Map<ResourceLocation, JsonElement> recipes,
            Map<ResourceLocation, JsonElement> same, ResourceManager resources, ProfilerFiller profiler) {
        RecipeRules rules = RecipeRuleFiles.load(resources).rules();
        Map<ResourceLocation, JsonElement> kept = new HashMap<>(recipes.size());
        var shelter = com.cybersicilian.exile_core.crafting.rules.ShelterUpgrades.forPack();
        for (Map.Entry<ResourceLocation, JsonElement> e : recipes.entrySet()) {
            if (!rules.removesById(e.getKey().toString())) kept.put(e.getKey(), shelter.apply(e.getValue()));
        }
        RecipeRuleFiles.removedById(recipes.size() - kept.size());
        var mods = net.neoforged.fml.ModList.get();
        if (mods.isLoaded("exile_tinkers") && mods.isLoaded("exile_wilderness")) {
            com.cybersicilian.exile_core.crafting.rules.ConstructionRecipes.apply(kept, ResourceLocation::parse,
                    item -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(item)), mods.isLoaded("create"));
        }
        com.cybersicilian.exile_core.multiblock.installation.Installation.apply(kept);
        // Fit after installation parts so the Sail Boss stays in both versions of the bearing.
        if (mods.isLoaded("exile_tinkers") && mods.isLoaded("exile_wilderness") && mods.isLoaded("createaddition")) {
            com.cybersicilian.exile_core.crafting.rules.WorkshopRecipes.apply(kept, ResourceLocation::parse,
                    item -> {
                        ResourceLocation id = ResourceLocation.tryParse(item);
                        return id != null && BuiltInRegistries.ITEM.containsKey(id);
                    }, mods.isLoaded("create"));
            com.cybersicilian.exile_core.crafting.rules.MaterialFittings.apply(kept, ResourceLocation::parse,
                    item -> {
                        ResourceLocation id = ResourceLocation.tryParse(item);
                        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return 0;
                        return BuiltInRegistries.ITEM.get(id).getDefaultInstance().getMaxDamage();
                    });
        }
        if (mods.isLoaded("create")) {
            com.cybersicilian.exile_core.crafting.rules.LargeGridRecipes.apply(kept, ResourceLocation::parse, rules::removesById);
        }
        return kept;
    }

    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("TAIL"))
    private void exile$removeParsed(Map<ResourceLocation, JsonElement> recipes, ResourceManager resources,
            ProfilerFiller profiler, CallbackInfo ci) {
        RecipeRules rules = RecipeRuleFiles.last().rules();
        RecipeManager self = (RecipeManager) (Object) this;
        List<RecipeHolder<?>> kept = new ArrayList<>();
        int removed = 0;
        boolean migrated = false;
        for (RecipeHolder<?> holder : self.getRecipes()) {
            Recipe<?> recipe = holder.value();
            ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            if (rules.hasParsedRules() && rules.removesParsed(holder.id().toString(),
                    type == null ? null : type.toString(), exile$output(recipe))) {
                removed++;
                continue;
            }
            RecipeHolder<?> active = ThermalRecipe.migrate(holder, registries);
            migrated |= active != holder;
            kept.add(active);
        }
        if (removed > 0 || migrated) self.replaceRecipes(kept);
        RecipeRuleFiles.removedParsed(removed);
    }

    /** The recipe's result item id, or null when it reports none (or can't say without a level). */
    private String exile$output(Recipe<?> recipe) {
        try {
            ItemStack out = recipe.getResultItem(registries);
            return out.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(out.getItem()).toString();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
