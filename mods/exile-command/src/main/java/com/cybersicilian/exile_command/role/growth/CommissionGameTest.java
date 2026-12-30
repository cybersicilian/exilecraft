package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.ExileCommand;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Buildings by outline (docs/commissions.md, #3618), the parts that need the game's registries and recipes: the
 * stores' blocks become the planner's dress; a bill's stairs resolve to a recipe from the wood in stock, and logs to
 * planks one step down; a commissioned plan is kept as a blueprint that houses its trades and is not offered in the
 * tray; every trade with a building is housed by exactly one kind.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CommissionGameTest {
    private CommissionGameTest() {
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theStoresDressTheBuilding(GameTestHelper h) {
        Map<ResourceLocation, Long> stock = Map.of(mc("bricks"), 300L, mc("spruce_log"), 40L, mc("oak_planks"), 70L, mc("wheat"), 500L,
                mc("blue_stained_glass_pane"), 8L);
        List<Commission.Family> families = Dressing.families(stock);
        h.assertTrue(families.stream().anyMatch(f -> f.id().equals("minecraft:spruce") && f.wood() && f.units() == 160),
                "forty spruce logs should count as 160 of the spruce family: " + families);
        String roles = Dressing.roles(Commission.dress(families), stock);
        h.assertTrue(roles.contains("wall=minecraft:bricks"), "the commonest masonry should wall it: " + roles);
        h.assertTrue(roles.contains("frame=minecraft:spruce_log") && roles.contains("pitch=minecraft:spruce_stairs"),
                "the commonest wood should frame and roof it: " + roles);
        h.assertTrue(roles.contains("floor=minecraft:oak_planks"), "the second wood should floor it: " + roles);
        h.assertTrue(roles.contains("pane=minecraft:blue_stained_glass_pane"), "use the stocked pane: " + roles);
        String empty = Dressing.roles(Commission.dress(Dressing.families(Map.of())), Map.of());
        h.assertTrue(empty.startsWith("pane=") && !empty.contains(","),
                "empty stores supply only the fallback pane and keep the traditional materials: " + empty);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aBillsGoodsResolveToRecipesFromTheStock(GameTestHelper h) {
        Map<ResourceLocation, Long> stock = Map.of(mc("spruce_planks"), 12L, mc("spruce_log"), 9L);
        Optional<Commission.Recipe> stairs = BuildCrafts.plain(h.getLevel(), Items.SPRUCE_STAIRS, stock);
        h.assertTrue(stairs.isPresent() && stairs.get().gives() == 4 && stairs.get().inputs().getOrDefault("minecraft:spruce_planks", 0) == 6,
                "spruce stairs should be six spruce planks for four: " + stairs);
        Optional<Commission.Recipe> planks = BuildCrafts.plain(h.getLevel(), Items.SPRUCE_PLANKS, stock);
        h.assertTrue(planks.isPresent() && planks.get().gives() == 4 && planks.get().inputs().getOrDefault("minecraft:spruce_log", 0) == 1,
                "spruce planks should come from the log in stock: " + planks);
        var sticks = BuildCrafts.plain(h.getLevel(), Items.STICK, stock);
        h.assertTrue(sticks.isPresent() && sticks.get().inputs().equals(Map.of("minecraft:spruce_planks", 2)),
                "a missing saw must not hide the hand recipe " + sticks);
        h.assertFalse(BuildCrafts.makeable(h.getLevel(), Items.SPRUCE_LOG), "a log is brought, not made");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aCommissionedPlanIsKeptAsItsTownsBlueprint(GameTestHelper h) {
        TownTemplates kept = TownTemplates.get(h.getLevel());
        UUID town = UUID.randomUUID();
        Commission.Kind smithy = Commissions.kindOf("smith").orElseThrow();
        Blueprint bp = kept.commission(town, ExileCommand.id("empty"), new BlockPos(13, 13, 12), 3, smithy.id(), smithy.trades(),
                Optional.of(new BlockPos(5, 1, 5)));
        h.assertTrue(Blueprints.INSTANCE.get(bp.id()).isPresent(), "the commissioned blueprint should be found by id");
        h.assertTrue(bp.trades().contains("smith") && kept.kind(bp.id()).equals("smithy"), "it should house the smith as a smithy");
        h.assertTrue(bp.variants().get(0).stages().get(0).points().stream().anyMatch(p -> p.kind().equals("work")), "it should carry its work spot");
        h.assertTrue(kept.of(town).isEmpty(), "a commissioned plan is not offered in the tray");
        TownTemplates again = TownTemplates.load(kept.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(again.kind(bp.id()).equals("smithy"), "it should be the same building after a save and load");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void everyTradeHasOneBuilding(GameTestHelper h) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Commission.Kind k : Commissions.KINDS) {
            for (String t : k.trades()) h.assertTrue(seen.add(t), t + " is housed by two kinds");
        }
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            for (String trade : com.cybersicilian.exile_commons.world.DailyTick.professions.keySet()) {
                boolean bench = !BuildCrafts.CRAFTSFOLK.contains(trade) || Commissions.kindOf(trade).isPresent();
                h.assertTrue(bench, "the craft trade " + trade + " has no building to work in");
            }
        }
        h.succeed();
    }
}
