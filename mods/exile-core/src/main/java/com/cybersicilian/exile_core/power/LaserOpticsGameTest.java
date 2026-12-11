package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The laser grid's two gem jobs (#1516, {@link LaserOptics}). A beam crosses what {@code #oritech:laser_passthrough}
 * holds and cuts the rest, so sapphire glass and its pane are the window a beam enters a sealed room by; where the
 * exile-progression datapack replaces the tag (the pack), plain glass is cut. And no Enderic Laser is made without a
 * ruby rod, its gain medium. The beam itself is Oritech's (the pack runs the upstream jar), so this checks what decides
 * it, the tag and the recipe, rather than a fired beam.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LaserOpticsGameTest {
    static final TagKey<Block> PASSTHROUGH = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("oritech", "laser_passthrough"));
    private static final ResourceLocation LASER_ARM = ResourceLocation.fromNamespaceAndPath("oritech", "laser_arm_block");

    private LaserOpticsGameTest() {}

    @GameTest(template = "empty")
    public static void aBeamCrossesSapphireGlass(GameTestHelper h) {
        h.assertTrue(LaserOptics.SAPPHIRE_GLASS.get().defaultBlockState().is(PASSTHROUGH), "sapphire glass stops a beam");
        h.assertTrue(LaserOptics.SAPPHIRE_GLASS_PANE.get().defaultBlockState().is(PASSTHROUGH), "a sapphire pane stops a beam");
        boolean packData = h.getLevel().getServer().getPackRepository().getSelectedIds().stream()
                .anyMatch(id -> id.contains("exile-progression") || id.contains("exile_progression"));
        if (packData) {   // the pack's datapack replaces Oritech's tag; a bare dev run keeps Oritech's glass in it
            h.assertFalse(Blocks.GLASS.defaultBlockState().is(PASSTHROUGH), "plain glass lets a beam through uncut");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theEndericLaserTakesARubyRod(GameTestHelper h) {
        if (!ModList.get().isLoaded("oritech")) {
            ExileCore.LOGGER.info("LaserOpticsGameTest: Oritech isn't loaded; the laser arm's recipe is skipped");
            h.succeed();
            return;
        }
        var arm = BuiltInRegistries.ITEM.get(LASER_ARM);
        int found = 0;
        for (RecipeHolder<?> r : h.getLevel().getRecipeManager().getRecipes()) {
            ItemStack out = r.value().getResultItem(h.getLevel().registryAccess());
            if (!out.is(arm) || r.value().getIngredients().isEmpty()) continue;   // a recipe that lists none can't be read
            found++;
            boolean rod = false;
            for (Ingredient i : r.value().getIngredients()) rod |= i.test(new ItemStack(LaserOptics.RUBY_ROD.get()));
            h.assertTrue(rod, "the recipe " + r.id() + " makes an Enderic Laser without a ruby rod");
        }
        h.assertTrue(found > 0, "no recipe makes the Enderic Laser");
        h.succeed();
    }
}
