package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_core.research.ResearchKits;
import io.github.stainlessstasis.manifold.registry.ManifoldBlocks;
import io.github.stainlessstasis.manifold.research.ManifoldResearch;
import io.github.stainlessstasis.manifold.research.ManifoldTechnologies;
import io.github.stainlessstasis.manifold.research.Technology;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** The body of {@link ManifoldResearchGameTest}; loaded only with Manifold and Exile Core. */
final class ManifoldResearchChecks {
    /** The complete pack can replace a vanilla hand recipe with a machine operation. Test an actual pattern. */
    private static ResourceLocation unlearned(MinecraftServer server) {
        UUID learner = UUID.randomUUID();
        return server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(holder -> !holder.value().isSpecial())
                .map(RecipeHolder::id)
                .sorted()
                .filter(id -> !Patterns.knows(server, learner, id))
                .findFirst().orElseThrow(() -> new IllegalStateException("no unlearned crafting pattern"));
    }

    private ManifoldResearchChecks() {}

    static void brassKitsInALabTeachTheWorldAPattern(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ResourceLocation unlock = unlearned(server);
        // A two-unit Act 1 technology (the pack's live in data/exile/technology, which a GameTest run does not load),
        // new each run, since the research is saved with the world.
        ResourceLocation tech = ResourceLocation.fromNamespaceAndPath("exile_compat", "test/brass_lab_" + System.nanoTime());
        ResourceLocation brass = BuiltInRegistries.ITEM.getKey(ResearchKits.BRASS.get());
        ManifoldTechnologies.define(tech, new Technology(List.of(), List.of(new Technology.Kit(brass, 1)), 2, 5,
                List.of(unlock), 0));
        ManifoldResearch research = ManifoldResearch.get(server);
        research.enqueue(server, tech);
        if (!ManifoldResearch.wants(brass)) {
            helper.fail("the queue does not want brass kits");
            return;
        }

        BlockPos lab = new BlockPos(1, 1, 1);
        helper.setBlock(lab, ManifoldBlocks.LAB.get());
        helper.runAfterDelay(2, () -> {
            IItemHandler edge = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(lab), null);
            if (edge == null) {
                helper.fail("the lab has no item edge");
                return;
            }
            ItemStack left = edge.insertItem(0, new ItemStack(ResearchKits.BRASS.get(), 2), false);
            helper.assertTrue(left.isEmpty(), "the lab should take both kits, left " + left.getCount());
            ItemStack stone = edge.insertItem(0, new ItemStack(Items.STONE), false);
            helper.assertTrue(stone.getCount() == 1, "the lab took stone");
            helper.succeedWhen(() -> {
                helper.assertTrue(research.state().isDone(tech), tech + " is not done");
                helper.assertTrue(Patterns.knows(server, UUID.randomUUID(), unlock), "the world does not know " + unlock);
            });
        });
    }

    static void ledgerQueuesResearchAndShowsUnitsRiseAsLabEatsKits(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        long tag = System.nanoTime();
        ResourceLocation pre = ResourceLocation.fromNamespaceAndPath("exile_compat", "act1/ledger_pre_" + tag);
        ResourceLocation tech = ResourceLocation.fromNamespaceAndPath("exile_compat", "act1/ledger_tech_" + tag);
        ResourceLocation brass = BuiltInRegistries.ITEM.getKey(ResearchKits.BRASS.get());
        ManifoldTechnologies.define(pre, new Technology(List.of(), List.of(new Technology.Kit(brass, 1)), 2, 5,
                List.of(unlearned(server)), 101));
        ManifoldTechnologies.define(tech, new Technology(List.of(pre), List.of(new Technology.Kit(brass, 1)), 2, 5,
                List.of(), 102));

        helper.assertTrue(com.cybersicilian.exile_core.ledger.ResearchPage.service.enqueue(server, tech),
                "Ledger service should queue the technology and its prerequisite");
        com.cybersicilian.exile_core.ledger.ResearchPage synced =
                com.cybersicilian.exile_core.ledger.ResearchPage.read(
                        com.cybersicilian.exile_core.ledger.ResearchPage.service.read(server).tag());
        helper.assertTrue(synced.head().equals(pre.toString()),
                "prerequisite should be the active head, got " + synced.head());
        helper.assertTrue(synced.queue().contains(pre.toString()) && synced.queue().contains(tech.toString()),
                "both prerequisite and target should be queued");

        BlockPos lab = new BlockPos(1, 1, 1);
        helper.setBlock(lab, ManifoldBlocks.LAB.get());
        helper.runAfterDelay(2, () -> {
            IItemHandler edge = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(lab), null);
            if (edge == null) {
                helper.fail("the lab has no item edge");
                return;
            }
            ItemStack left = edge.insertItem(0, new ItemStack(ResearchKits.BRASS.get(), 1), false);
            helper.assertTrue(left.isEmpty(), "the lab should accept one brass kit");
            helper.succeedWhen(() -> {
                com.cybersicilian.exile_core.ledger.ResearchPage now =
                        com.cybersicilian.exile_core.ledger.ResearchPage.read(
                                com.cybersicilian.exile_core.ledger.ResearchPage.service.read(server).tag());
                com.cybersicilian.exile_core.ledger.ResearchPage.Tech row = now.techs().stream()
                        .filter(t -> t.id().equals(pre.toString())).findFirst().orElse(null);
                helper.assertTrue(row != null && row.units() >= 1 && !row.done(),
                        "synced Ledger ResearchPage should show 1/2 units after one brass kit, got " + row);
            });
        });
    }
}
