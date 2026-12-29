package com.cybersicilian.exile_core.compat.mysticalagriculture;

import com.blakebr0.mysticalagriculture.api.IMysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.MysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.crop.CropTextures;
import com.blakebr0.mysticalagriculture.api.crop.CropTier;
import com.blakebr0.mysticalagriculture.api.crop.CropType;
import com.blakebr0.mysticalagriculture.api.lib.LazyIngredient;
import com.blakebr0.mysticalagriculture.api.lib.PluginConfig;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Registers {@link MysticalCrops}' table with Mystical Agriculture. MA finds this class by its annotation in the mod
 * scan, so it is never loaded when MA is absent. The items are MA's own ({@code mysticalagriculture:<name>_seeds},
 * {@code _essence}, {@code _crop}); the crop's name key is {@code crop.exile_core.<name>}.
 *
 * <p>MA builds each crop's seed infusion itself (four of the material and four of its grade's grist around a seed
 * blank). Seed crafting and the reprocessor are cut in the pack, so their dynamic recipes are off here too.
 *
 * <p>Grade 6 is Mystical Agradditions' insanium, which that mod registers in its own plugin, in whatever order the
 * mod scan gives. Those crops are made on grade 5 and moved to the grade of value 6 once every plugin has run; without
 * Agradditions they are disabled.
 */
@MysticalAgriculturePlugin
public final class ExileCropsPlugin implements IMysticalAgriculturePlugin {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int INSANIUM = 6;
    private final List<Crop> insanium = new ArrayList<>();

    @Override
    public void configure(PluginConfig config) {
        config.setModId(ExileCore.MODID);
        config.disableDynamicSeedCraftingRecipes();
        config.disableDynamicSeedReprocessingRecipes();
    }

    @Override
    public void onRegisterCrops(ICropRegistry registry) {
        int n = 0;
        for (MysticalCrops.Spec spec : MysticalCrops.load()) {
            if (!ModList.get().isLoaded(spec.requires())) continue;
            LazyIngredient material = spec.isTag() ? LazyIngredient.tag(spec.materialId()) : LazyIngredient.item(spec.materialId());
            Crop crop = new Crop(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, spec.name()), tier(spec.tier()),
                    CropType.RESOURCE, textures(spec.look()), material);
            // The item textures carry their own highlights and leaf colours. Only the flower uses MA tint.
            crop.setFlowerColor(spec.color());
            registry.register(crop);
            if (spec.tier() == INSANIUM) insanium.add(crop);
            n++;
        }
        LOG.info("Exile Core: {} resource crops for Mystical Agriculture", n);
    }

    @Override
    public void onPostRegisterCrops(ICropRegistry registry) {
        // Agradditions resolves these by id before ordinary recipe ingredient swaps can help.
        bossMaterial(registry, "gaia_spirit", "botania", "gaia_spirit");
        bossMaterial(registry, "dragon_egg", "tconstruct", "dragon_scale");
        CropTier six = registry.getTiers().stream().filter(t -> t.getValue() == INSANIUM).findFirst().orElse(null);
        for (Crop crop : insanium) {
            if (six != null) crop.setTier(six);
            else crop.setEnabled(false);
        }
        if (six == null && !insanium.isEmpty()) LOG.info("Exile Core: no insanium grade (Mystical Agradditions), {} crops off", insanium.size());
    }

    private static void bossMaterial(ICropRegistry registry, String cropName, String owner, String itemName) {
        if (!ModList.get().isLoaded(owner)) return;
        Crop crop = registry.getCropById(ResourceLocation.fromNamespaceAndPath("mysticalagradditions", cropName));
        if (crop != null) crop.setCraftingMaterial(LazyIngredient.item(owner + ":" + itemName));
    }

    private static CropTier tier(int grade) {
        return switch (grade) {
            case 1 -> CropTier.ONE;
            case 2 -> CropTier.TWO;
            case 3 -> CropTier.THREE;
            case 4 -> CropTier.FOUR;
            default -> CropTier.FIVE;  // 5, and 6 until onPostRegisterCrops
        };
    }

    private static CropTextures textures(MysticalCrops.Look look) {
        return switch (look) {
            case INGOT -> CropTextures.INGOT_CROP_TEXTURES;
            case ROCK -> CropTextures.ROCK_CROP_TEXTURES;
            case DUST -> CropTextures.DUST_CROP_TEXTURES;
            case GEM -> CropTextures.GEM_CROP_TEXTURES;
        };
    }
}
