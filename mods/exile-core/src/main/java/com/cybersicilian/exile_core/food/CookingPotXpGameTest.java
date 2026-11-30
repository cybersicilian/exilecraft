package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A Farmer's Delight pot meal pays its cook Cooking XP (#497, CookingPotMealMixin). Run with -PwithFarmersDelight; without
 * the mod it passes as skipped. A pot over magma cooks a beef stew the cook loaded; the cook is credited when it is done.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CookingPotXpGameTest {
    private static final ResourceLocation POT = ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot");

    private CookingPotXpGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void potMealTrainsCooking(GameTestHelper helper) {
        if (!ModList.get().isLoaded("farmersdelight")) {
            helper.succeed(); // Optional dependency; the integration run must use -PwithFarmersDelight.
            return;
        }
        BlockPos pot = new BlockPos(1, 2, 1);
        helper.setBlock(pot.below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(pot, BuiltInRegistries.BLOCK.get(POT));
        BlockEntity be = helper.getBlockEntity(pot);
        IItemHandler in = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pot), Direction.UP);
        if (be == null || in == null) { helper.fail("No cooking pot block entity or input handler"); return; }
        for (ItemStack s : new ItemStack[] {new ItemStack(Items.BEEF), new ItemStack(Items.CARROT), new ItemStack(Items.POTATO)}) {
            if (!insert(in, s).isEmpty()) { helper.fail("Pot refused " + s); return; }
        }
        ServerPlayer cook = MockPlayers.join(helper, "pot_cook");
        be.setData(ExileFood.VESSEL_COOK, cook.getUUID()); // what Vessels.onUse records when the cook opens the pot
        long before = ExileXp.of(cook).xp(Skill.COOKING);
        helper.runAfterDelay(260, () -> {
            try {
                long after = ExileXp.of(cook).xp(Skill.COOKING);
                if (after <= before) helper.fail("A finished pot meal paid no Cooking XP (" + before + " -> " + after + ")");
                else helper.succeed();
            } finally {
                MockPlayers.leave(cook);
            }
        });
    }

    private static ItemStack insert(IItemHandler handler, ItemStack stack) {
        for (int i = 0; i < handler.getSlots() && !stack.isEmpty(); i++) stack = handler.insertItem(i, stack, false);
        return stack;
    }

    /**
     * #1085: a fine-dining meal (a pacing key, Cooking 15) cooked in a vessel by a Cooking 1 cook can botch, and by a
     * Cooking 15 cook never does. Reads the shipped key file, so it also checks pacing.py wrote the pot's recipes in.
     */
    @GameTest(template = "empty")
    public static void fineDiningBotchesBelowItsCookingLevel(GameTestHelper helper) {
        ResourceLocation potroast = ResourceLocation.parse("farm_and_charm:exile/pot_cooking/potroast");
        RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(potroast);
        if (rule == null || rule.skill() != Skill.COOKING) { helper.fail("no Cooking rule names " + potroast); return; }
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.CHEST); // any block entity stands in for the pot: the gate reads only its brewer
        BlockEntity pot = helper.getBlockEntity(at);
        ServerPlayer novice = MockPlayers.join(helper, "novice_cook");
        ServerPlayer chef = MockPlayers.join(helper, "chef_cook");
        try {
            ExileXp.of(chef).progress().addXp(Skill.COOKING, XpCurve.xpForLevel(rule.level()));
            int novices = batches(pot, novice, potroast), chefs = batches(pot, chef, potroast);
            if (novices == 0) helper.fail("a Cooking " + ExileXp.of(novice).level(Skill.COOKING) + " cook never botched in 100 meals");
            else if (chefs > 0) helper.fail("a Cooking " + rule.level() + " cook botched " + chefs + " of 100 meals");
            else helper.succeed();
        } finally {
            MockPlayers.leave(novice);
            MockPlayers.leave(chef);
        }
    }

    /** #1085: the stove's fine-dining dishes and the stockpot's broths are keyed, so their hooks have a rule to pay. */
    @GameTest(template = "empty")
    public static void stoveAndStockpotDishesAreKeyed(GameTestHelper helper) {
        for (String id : new String[] {"farm_and_charm:stove/chicken_alfredo", "farm_and_charm:stove/chicken_with_vegetables",
                "kaleidoscope_cookery:flex_stockpot/borscht",
                "kaleidoscope_cookery:stockpot/beef_noodle"}) {
            RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(ResourceLocation.parse(id));
            if (rule == null || rule.skill() != Skill.COOKING) { helper.fail("no Cooking rule names " + id); return; }
        }
        helper.succeed();
    }

    private static int batches(BlockEntity pot, ServerPlayer cook, ResourceLocation recipe) {
        pot.setData(ExileFood.VESSEL_COOK, cook.getUUID());
        int botched = 0;
        for (int i = 0; i < 100; i++) if (Vessels.botches(pot, recipe)) botched++;
        return botched;
    }
}
