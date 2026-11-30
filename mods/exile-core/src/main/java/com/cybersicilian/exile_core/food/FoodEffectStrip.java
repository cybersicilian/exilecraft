package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * Mods whose foods give no mob effects when eaten (food family hook 1, #84; Cultural Delights #660): the pack's food
 * gives calories, nutrients and a table effect, not buffs. One file per mod, {@code data/<ns>/exile/food_effect_strip/
 * <mod>.json}: {@code {"keep": ["<mod>:<item>", ...]}}, the file name naming the mod and {@code keep} the foods
 * exempt (none by default). {@code mixin/EatEffectMixin} skips the eat effects of every other food of that mod.
 */
public final class FoodEffectStrip extends SimpleJsonResourceReloadListener {
    public static final FoodEffectStrip INSTANCE = new FoodEffectStrip();

    private volatile Set<String> mods = Set.of();
    private volatile Set<ResourceLocation> keep = Set.of();

    private FoodEffectStrip() { super(new Gson(), "exile/food_effect_strip"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Set<String> m = new HashSet<>();
        Set<ResourceLocation> k = new HashSet<>();
        files.forEach((file, json) -> {
            m.add(file.getPath());
            for (JsonElement id : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "keep", new com.google.gson.JsonArray())) {
                ResourceLocation rl = ResourceLocation.tryParse(id.getAsString());
                if (rl != null) k.add(rl);
            }
        });
        mods = Set.copyOf(m);
        keep = Set.copyOf(k);
        ExileCore.LOGGER.info("Exile Core: eat effects stripped from {} mods' foods", mods.size());
    }

    /** True when eating {@code stack} should apply none of its food's mob effects. */
    public static boolean strips(ItemStack stack) {
        if (INSTANCE.mods.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return INSTANCE.mods.contains(id.getNamespace()) && !INSTANCE.keep.contains(id);
    }
}
