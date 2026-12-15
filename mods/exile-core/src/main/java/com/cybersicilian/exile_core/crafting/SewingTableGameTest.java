package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The sewing table (#1809): it owns the recipes whose result is in {@code #exile_core:sewn} (a carpet here), so the
 * stump refuses them while a bed, the first night's piece, stays the stump's; a carpet stitched on its tray comes off
 * only after its strokes and pays Tailoring; and the bare table holds four places.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SewingTableGameTest {
    private static final ResourceLocation CARPET = ResourceLocation.withDefaultNamespace("white_carpet");
    private static final ResourceLocation BED = ResourceLocation.withDefaultNamespace("white_bed");
    private static final ResourceLocation STATION = StationKind.SEWING_TABLE.id();

    private SewingTableGameTest() {}

    @GameTest(template = "empty")
    public static void theTableOwnsSewnGoodsAndTheStumpKeepsTheBed(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        var registries = h.getLevel().registryAccess();
        RecipeHolder<?> carpet = recipes.byKey(CARPET).orElse(null);
        h.assertTrue(carpet != null, "the white carpet has a recipe");
        h.assertTrue(StationAssignments.INSTANCE.assign(carpet, registries).station().equals(STATION),
                "a carpet belongs to the sewing table, not " + StationAssignments.INSTANCE.assign(carpet, registries).station());
        h.assertFalse(StationAssignments.INSTANCE.allows(StationAssignments.STUMP, carpet, registries), "the stump doesn't sew a carpet");
        RecipeHolder<?> bed = recipes.byKey(BED).orElse(null);
        if (bed != null) {
            h.assertFalse(StationAssignments.INSTANCE.assign(bed, registries).station().equals(STATION),
                    "a bed is not the sewing table's: the first night needs no textile room");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aCarpetIsStitchedOnTheTrayAndPaysTailoring(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, CraftingRegistry.STATIONS.get(StationKind.SEWING_TABLE).get());
        if (!(h.getBlockEntity(at) instanceof CraftingStumpBlockEntity table)) throw new GameTestAssertException("no sewing table entity");
        BenchTierGameTest.expectPlaces(h, table, 4, "a bare sewing table's tray");
        RecipeHolder<?> carpet = h.getLevel().getRecipeManager().byKey(CARPET).orElse(null);
        if (carpet == null || !(carpet.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe recipe)) {
            throw new GameTestAssertException("the white carpet has no crafting recipe");
        }
        List<int[]> places = RecipeRack.layout(recipe, table);
        if (places == null) throw new GameTestAssertException("the carpet's makings don't fit the tray");
        List<Ingredient> ings = RecipeRack.ingredients(recipe);
        for (int k = 0; k < ings.size(); k++) {
            int[] p = places.get(k);
            ItemStack here = table.at(p[0], p[1]);
            if (here.isEmpty()) table.setAt(p[0], p[1], new ItemStack(Items.WHITE_WOOL));
            else table.setAt(p[0], p[1], here.copyWithCount(here.getCount() + 1));
        }
        TrayWork.Fit fit = TrayWork.match(table);
        if (fit == null) throw new GameTestAssertException("the tray doesn't read the carpet from its places");
        h.assertTrue(fit.holder().id().equals(CARPET), "the tray reads the carpet, not " + fit.holder().id());
        ServerPlayer tailor = MockPlayers.join(h, "seamstress");
        try {
            long before = ExileXp.of(tailor).xp(Skill.TAILORING);
            int strokes = TrayWork.strokesFor(table, fit);
            for (int s = 1; s < strokes; s++) {
                table.craft(tailor, false);
                h.assertTrue(count(tailor) == 0, "the carpet is not done after " + s + " of " + strokes + " strokes");
            }
            table.craft(tailor, false);
            h.assertTrue(count(tailor) > 0, "the carpet comes off the tray after " + strokes + " strokes");
            long after = ExileXp.of(tailor).xp(Skill.TAILORING);
            h.assertTrue(after > before, "sewing pays Tailoring: " + before + " -> " + after);
            h.succeed();
        } finally {
            MockPlayers.leave(tailor);
        }
    }

    private static int count(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(Items.WHITE_CARPET)) n += s.getCount();
        return n;
    }
}
