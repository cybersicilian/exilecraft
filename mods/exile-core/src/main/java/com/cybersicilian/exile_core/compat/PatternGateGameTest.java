package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Learned patterns (#2570): an owned mechanical crafter refuses a crafting recipe its owner has never made by hand,
 * still refuses it one hand craft short, and crafts it once the owner has hand-crafted it as often as
 * {@link Patterns#rule} asks. The hand crafts go through your own grid's craft event, as a player's would; the crafter's
 * tick is stood in for as in {@link CrafterFirstRunGameTest}. A refused run pays no first run. Needs Create in the dev
 * run ({@code -PwithIntegratedFarming}); registered by {@link CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class PatternGateGameTest {
    private static final BlockPos CRAFTER = new BlockPos(1, 2, 1);

    private PatternGateGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void crafterNeedsItsOwnersPattern(GameTestHelper h) {
        h.setBlock(CRAFTER, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "mechanical_crafter")));
        BlockEntity crafter = h.getBlockEntity(CRAFTER);
        ServerPlayer p = MockPlayers.join(h, "pattern_owner");
        try {
            crafter.setData(CompatAttachments.MACHINE_OWNER, Characters.id(p));
            ResourceLocation recipe = logRecipe(h);
            if (recipe == null) { h.fail("no crafting recipe takes a lone oak log"); return; }
            if (Patterns.rule(recipe).crafts() <= 0) { h.fail("the pattern rules ask no hand crafts of " + recipe); return; }
            if (craft(h, crafter) != null) { h.fail("the crafter ran " + recipe + " before its owner made it by hand"); return; }
            if (!MachineBuilding.ledger(p).recipesRun().isEmpty()) { h.fail("a refused run paid its first run"); return; }
            RecipeSkills.Rule skilled = RecipeSkills.INSTANCE.rule(recipe);
            int needed = Patterns.left(p, recipe, skilled == null ? null : skilled.skill());
            if (needed <= 0) { h.fail("a new character already knows " + recipe); return; }
            for (int i = 0; i < needed - 1; i++) handCraft(p);
            if (Patterns.left(p, recipe, skilled == null ? null : skilled.skill()) != 1) {
                h.fail("hand crafts did not count toward " + recipe + " (Patterns.onCrafted)"); return;
            }
            if (craft(h, crafter) != null) { h.fail("the crafter ran " + recipe + " one hand craft short"); return; }
            handCraft(p);
            if (!Patterns.knows(h.getLevel().getServer(), Characters.id(p), recipe)) {
                h.fail(needed + " hand crafts did not teach " + recipe); return;
            }
            ItemStack made = craft(h, crafter);
            if (made == null || made.isEmpty()) { h.fail("the crafter refused " + recipe + " after its owner learned it"); return; }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    /** The crafting recipe a lone oak log makes here (the pack may rename it), or null. */
    @Nullable
    static ResourceLocation logRecipe(GameTestHelper h) {
        CraftingInput input = CraftingInput.of(1, 1, List.of(new ItemStack(Items.OAK_LOG)));
        return h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                .map(RecipeHolder::id).orElse(null);
    }

    /** One hand craft of a lone oak log in the player's own grid: the craft event fires while the grid holds the log. */
    private static void handCraft(ServerPlayer p) {
        CraftingContainer grid = p.inventoryMenu.getCraftSlots();
        grid.setItem(0, new ItemStack(Items.OAK_LOG));
        EventHooks.firePlayerCraftingEvent(p, new ItemStack(Items.OAK_PLANKS, 4), grid);
        grid.setItem(0, ItemStack.EMPTY);
    }

    @Nullable
    private static ItemStack craft(GameTestHelper h, BlockEntity crafter) {
        MachineRuns.ticking(crafter);
        try {
            return RecipeGridHandler.tryToApplyRecipe(h.getLevel(), new RecipeGridHandler.GroupedItems(new ItemStack(Items.OAK_LOG)));
        } finally {
            MachineRuns.ticking(null);
        }
    }
}
