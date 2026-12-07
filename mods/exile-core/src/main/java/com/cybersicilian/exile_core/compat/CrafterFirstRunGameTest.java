package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create's mechanical crafter pays its owner's first run of a recipe once (#1378, #1383). An owned crafter is marked as
 * the ticking machine (what {@code create.SmartTickerMixin} does each tick) while Create's
 * {@code RecipeGridHandler.tryToApplyRecipe} crafts a one-cell grid, so {@code create.CrafterFirstRunMixin}'s lambda
 * injection is what pays. The second craft of the same recipe pays nothing. Then the mixin audit must list the crafter
 * mixin as applied with no handler missed. Needs Create in the dev run ({@code -PwithIntegratedFarming}); registered
 * by {@link CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class CrafterFirstRunGameTest {
    private static final BlockPos CRAFTER = new BlockPos(1, 2, 1);
    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.create.CrafterFirstRunMixin";

    private CrafterFirstRunGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void crafterPaysItsFirstRunOnce(GameTestHelper h) {
        h.setBlock(CRAFTER, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "mechanical_crafter")));
        BlockEntity crafter = h.getBlockEntity(CRAFTER);
        ServerPlayer p = MockPlayers.join(h, "crafter_owner");
        try {
            crafter.setData(CompatAttachments.MACHINE_OWNER, Characters.id(p));
            // the owner knows the log's pattern already, so the crafter may run it (#2570; PatternGateGameTest)
            ResourceLocation log = PatternGateGameTest.logRecipe(h);
            if (log == null) { h.fail("no crafting recipe takes a lone oak log"); return; }
            Patterns.learn(h.getLevel().getServer(), Characters.id(p), log);
            long before = ExileXp.of(p).xp(Skill.ENGINEERING);
            ItemStack first = craft(h, crafter);
            if (first.isEmpty()) { h.fail("a lone oak log crafted nothing in the crafter"); return; }
            long paid = ExileXp.of(p).xp(Skill.ENGINEERING);
            if (paid <= before) { h.fail("the crafter's first run paid no Engineering (CrafterFirstRunMixin did not fire)"); return; }
            if (MachineBuilding.ledger(p).recipesRun().isEmpty()) { h.fail("the first run was not recorded"); return; }
            craft(h, crafter);
            if (ExileXp.of(p).xp(Skill.ENGINEERING) != paid) { h.fail("the second craft of the same recipe paid again"); return; }
            Set<String> missed = MixinAudit.missed(MIXIN);
            if (missed == null) { h.fail("the mixin audit never saw " + MIXIN); return; }
            if (!missed.isEmpty()) { h.fail("CrafterFirstRunMixin handlers found no target: " + missed); return; }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    private static ItemStack craft(GameTestHelper h, BlockEntity crafter) {
        MachineRuns.ticking(crafter);
        try {
            return RecipeGridHandler.tryToApplyRecipe(h.getLevel(), new RecipeGridHandler.GroupedItems(new ItemStack(Items.OAK_LOG)));
        } finally {
            MachineRuns.ticking(null);
        }
    }
}
