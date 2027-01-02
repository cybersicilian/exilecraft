package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyConfig;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.AlchemyStep;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyPerks;
import com.cybersicilian.exile_core.chemistry.ChemistryPerks;
import com.cybersicilian.exile_core.food.CookingPerks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Make perk verbs wired in #1819: Cooking, Smithing, Enchanting, Alchemy, and Chemistry helpers. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MakePerksWaveGameTest {
    private MakePerksWaveGameTest() {}

    @GameTest(template = "empty")
    public static void eternaSenseReadsBookshelfPower(GameTestHelper h) {
        BlockPos table = new BlockPos(3, 2, 3);
        h.setBlock(table, Blocks.ENCHANTING_TABLE);
        h.assertFalse(EnchantingPerks.arcanaBench(h.getLevel().getBlockState(h.absolutePos(table))),
                "The retired table must not run bench perks");
        h.setBlock(table, com.cybersicilian.exile_core.crafting.CraftingRegistry.STATIONS.get(
                com.cybersicilian.exile_core.crafting.StationKind.ARCANA_BENCH).get());
        h.assertTrue(EnchantingPerks.arcanaBench(h.getLevel().getBlockState(h.absolutePos(table))),
                "The bench runs shelf and curse perks");
        h.assertTrue(EnchantingPerks.scanPower(h.getLevel(), h.absolutePos(table), false) == 0f,
                "Bare Arcana bench should read 0 shelf power");
        h.setBlock(table.offset(2, 0, 0), Blocks.BOOKSHELF);
        h.setBlock(table.offset(-2, 0, 0), Blocks.BOOKSHELF);
        float power = EnchantingPerks.scanPower(h.getLevel(), h.absolutePos(table), false);
        h.setBlock(table.offset(2, 0, 1), Blocks.CHISELED_BOOKSHELF);
        var at = h.absolutePos(table);
        float mirrored = EnchantingPerks.scanPower(h.getLevel(), at, false, true);
        h.assertTrue(mirrored > power, "A chiseled shelf can borrow the adjacent shelf's power");
        h.setBlock(table.offset(1, 0, 0), Blocks.STONE);
        h.assertTrue(EnchantingPerks.scanPower(h.getLevel(), at, false, true) < mirrored,
                "An obstructed path must also block the mirror");
        h.assertTrue(power >= 2.0f, "Two bookshelves should contribute at least 2.0 enchant power");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void smithingAndCookingMarkersRoundTrip(GameTestHelper h) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        h.assertFalse(SmithingMakePerks.layered(chest), "Fresh armour should not be layered");
        CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> {
            tag.putBoolean(SmithingMakePerks.LAYERED_KEY, true);
            tag.putString(SmithingMakePerks.MAKER_NAME_KEY, "TestSmith");
        });
        h.assertTrue(SmithingMakePerks.layered(chest), "Layered flag should be read back");
        h.assertTrue("TestSmith".equals(SmithingMakePerks.makerName(chest)), "Maker's Mark name should be read back");

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        h.assertFalse(SmithingMakePerks.forgeWelded(sword), "Fresh sword should not be forge-welded");
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> tag.putBoolean(SmithingMakePerks.FORGE_WELDED_KEY, true));
        h.assertTrue(SmithingMakePerks.forgeWelded(sword), "Forge-welded edge should read back");

        ItemStack bread = new ItemStack(Items.BREAD);
        h.assertFalse(CookingPerks.seasoned(bread), "Fresh bread should not be seasoned");
        h.assertFalse(CookingPerks.canned(bread), "Fresh bread should not be canned");
        h.assertFalse(CookingPerks.clamped(new ItemStack(Items.CARROT)), "Fresh carrot should not be clamped");
        h.assertFalse(CookingPerks.isLiveCulture(new ItemStack(Items.GLASS_BOTTLE)), "Plain bottle should not be a live culture");
        h.assertFalse(AlchemyPerks.isMotherLiquor(new ItemStack(Items.GLASS_BOTTLE)),
                "Plain glass bottle should not be mother liquor");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void alchemyCounterStirEssencesAndChemistryGrades(GameTestHelper h) {
        AlchemyMap map = new AlchemyMap("test", "water", 5, 10, 5, List.of(), List.of(), List.of());
        AlchemyIngredient bendy = new AlchemyIngredient("bendy", List.of(new Vec3(2, 2, 0), new Vec3(-2, 2, 0)), null);

        // Essences: straight-line displacement (0, 4, 0) with zero x-drift mid-stir
        AlchemyCauldron essencePot = new AlchemyCauldron(map, AlchemyConfig.DEFAULTS, AlchemySkill.Brewer.of(65));
        essencePot.addEssence(bendy);
        essencePot.stir(2.0);
        h.assertTrue(Math.abs(essencePot.marker().x()) < 1e-6 && Math.abs(essencePot.marker().y() - 2.0) < 1e-6,
                "Essence should move straight along net displacement without side drift");

        // Counter-stir: reverses a leg and round-trips through AlchemyStep encode/decode
        AlchemyCauldron revPot = new AlchemyCauldron(map, AlchemyConfig.DEFAULTS, AlchemySkill.Brewer.of(25));
        revPot.add(new AlchemyIngredient("east", List.of(new Vec3(3, 0, 0)), null), 1.0);
        revPot.counterStir(2.0);
        h.assertTrue(Math.abs(revPot.marker().x() + 2.0) < 1e-6, "Counter-stir should move marker west along reversed east leg");
        List<AlchemyStep> roundTrip = AlchemyStep.decodeAll(AlchemyStep.encodeAll(revPot.steps()));
        h.assertTrue(roundTrip.equals(revPot.steps()), "CounterStir steps should round-trip cleanly");

        ItemStack essence = AlchemyPerks.makeEssence("sunwort");
        h.assertTrue(AlchemyPerks.isEssence(essence) && "sunwort".equals(AlchemyPerks.essenceIngredient(essence)),
                "Distilled essence bottle should preserve ingredient id");

        ItemStack powder = new ItemStack(Items.GUNPOWDER);
        h.assertTrue(ChemistryPerks.powderGrade(powder) >= 1, "Gunpowder should have at least grade 1 on flash test");
        h.assertTrue(ChemistryPerks.assayGrade(new ItemStack(Items.IRON_INGOT)) == 0, "Unrefined ingot has assay grade 0");

        ItemStack graded = TailoringPerks.makeGradedLeather(2);
        h.assertTrue(TailoringPerks.tanGrade(graded) == 2, "Tanning Pits graded leather should read back grade 2");
        h.assertTrue(TailoringPerks.woolColour(new ItemStack(Items.RED_WOOL)) != null, "Red wool resolves dye colour for Upholstery");
        h.assertFalse(GemcuttingPerks.isCleaved(new ItemStack(Items.DIAMOND)), "Fresh diamond is not cleaved");
        h.assertTrue(GemcuttingPerks.isFurniture(Blocks.BOOKSHELF.defaultBlockState()), "Bookshelf counts as inlayable furniture");

        // Make Wave 4: Enchanting, Tailoring, Smithing completion helpers
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        h.assertTrue("edge".equals(EnchantingPerks.cycleBridgeTrait(sword)), "First Bridgework cycle should select edge");
        h.assertTrue("ward".equals(EnchantingPerks.cycleBridgeTrait(sword)), "Second Bridgework cycle should select ward");
        h.assertTrue("swift".equals(TailoringPerks.beastTraitOf(new ItemStack(Items.RABBIT_HIDE))), "Rabbit hide maps to swift beast trait");
        h.assertTrue("precious".equals(SmithingMakePerks.sparkClass(new ItemStack(Items.GOLD_INGOT))), "Gold ingot sparks as precious");
        h.assertTrue(SmithingMakePerks.remeltYield(new ItemStack(Items.IRON_PICKAXE)).is(Items.IRON_INGOT), "Iron pickaxe remelts to iron ingots");

        // Make Wave 5: Gemcutting & Gunsmithing completion helpers
        ItemStack gem = new ItemStack(Items.DIAMOND);
        h.assertTrue("vitality".equals(GemcuttingPerks.cycleFacet(gem)), "First Facet Choice cycle selects vitality");
        h.assertTrue("swiftness".equals(GemcuttingPerks.cycleFacet(gem)), "Second Facet Choice cycle selects swiftness");
        ItemStack hc = GunsmithingPerks.makeHandCannon();
        h.assertTrue(GunsmithingPerks.isHandCannon(hc) && GunsmithingPerks.isFirearm(hc), "Hand Cannon registers as a firearm");
        h.assertTrue("tight".equals(GunsmithingPerks.toggleChoke(hc)), "First Choke Bore toggle sets tight");
        h.assertTrue("wide".equals(GunsmithingPerks.toggleChoke(hc)), "Second Choke Bore toggle sets wide");
        h.assertTrue("light".equals(GunsmithingPerks.cycleLoad(hc)), "First Loads cycle sets light");
        h.assertTrue("heavy".equals(GunsmithingPerks.cycleLoad(hc)), "Second Loads cycle sets heavy");
        h.assertTrue("gold".equals(GunsmithingPerks.metalTraitOf(new ItemStack(Items.GOLD_INGOT))), "Gold ingot resolves gold metal round trait");

        // Make Wave 6: Arcana & Construction completion helpers
        ItemStack crystal = new ItemStack(Items.AMETHYST_SHARD);
        h.assertTrue("bolt".equals(ArcanaCraftPerks.cycleFocusShape(crystal)), "First Focus Cutting cycle selects bolt");
        h.assertTrue("cone".equals(ArcanaCraftPerks.cycleFocusShape(crystal)), "Second Focus Cutting cycle selects cone");
        h.assertTrue(ArcanaCraftPerks.isScroll(ArcanaCraftPerks.makeScroll()), "Arcane Scroll carries scroll marker");
        h.assertTrue(ArcanaCraftPerks.flawGrade(Blocks.AMETHYST_CLUSTER.defaultBlockState()) == 4, "Cluster reads flaw grade 4");
        if (net.neoforged.fml.ModList.get().isLoaded("handcrafted")) {
            var oak = new ItemStack(Items.OAK_PLANKS,4);
            var seat = BuilderPlans.furniture(oak, new ItemStack(Items.STICK), false);
            var desk = BuilderPlans.furniture(oak, new ItemStack(Items.BOOK), true);
            h.assertTrue(!seat.isEmpty() && !ConstructionCraftPerks.isMasterwork(seat) && ConstructionCraftPerks.isMasterwork(desk)
                    && seat.getItem()!=desk.getItem(), "Parts change the actual furniture");
        }
        h.assertTrue(ConstructionCraftPerks.isOneWayPane(ConstructionCraftPerks.makeOneWayPane(2)), "One-Way Pane carries marker");
        h.assertTrue(ConstructionCraftPerks.mouldingFor(Blocks.OAK_PLANKS.defaultBlockState()) == Blocks.OAK_STAIRS, "Oak planks carve oak stairs moulding");

        // Make Wave 7: Engineering completion helpers (100% of Make live)
        h.assertTrue(EngineeringWavePerks.isAutomaton(EngineeringWavePerks.makeAutomaton()), "Clockwork Automaton carries marker");
        h.assertTrue(EngineeringWavePerks.isBlueprint(EngineeringWavePerks.makeBlueprint(net.minecraft.core.BlockPos.ZERO, 4)), "Machine Blueprint carries marker");
        h.assertTrue(!EngineeringWavePerks.isConduit(Blocks.HOPPER.defaultBlockState()), "An inert hopper has no throughput");
        h.assertTrue(EngineeringWavePerks.isMachine(Blocks.CRAFTER.defaultBlockState()), "Crafter counts as an engineering machine");

        // Super & Fight Wave 1 helpers
        ItemStack pot = new ItemStack(Items.POTION);
        ItemStack before = pot.copy();
        h.assertTrue(FinePrint.readable(pot) && ItemStack.matches(pot, before)
                && FinePrint.readable(ArcanaCraftPerks.makeScroll()) && !FinePrint.readable(new ItemStack(Items.STICK)),
                "Fine Print accepts magic without altering the stack");
        h.assertTrue(FieldLab.sediment(new ItemStack(Items.COBBLESTONE)).is(Items.SAND)
                && FieldLab.sediment(new ItemStack(Items.GRAVEL)).is(Items.CLAY_BALL)
                && FieldLab.sediment(new ItemStack(Items.SAND)).isEmpty(), "spoil yields and no sand loop");
        h.assertTrue(SuperAndFightWaveOnePerks.isFocusTool(new ItemStack(Items.BLAZE_ROD)), "Blaze rod counts as focus tool");
        h.assertFalse(SuperAndFightWaveOnePerks.isHeavyWeapon(new ItemStack(Items.IRON_AXE)), "Iron Grip only accepts hammers");

        // Fight Wave 2 helpers (100% of Fight live)
        h.assertTrue(FightWaveTwoPerks.isInstrument(new ItemStack(Items.GOAT_HORN)), "Goat horn counts as an instrument");
        h.assertTrue(FightWaveTwoPerks.isCannonOrSentry(Blocks.DISPENSER.defaultBlockState()), "Dispenser counts as sentry/cannon");
        h.assertTrue("scout".equals(FightWaveTwoPerks.chassisRoleFor(new ItemStack(Items.SPYGLASS))), "Spyglass fits scout chassis");
        h.assertTrue("brawler".equals(FightWaveTwoPerks.chassisRoleFor(new ItemStack(Items.IRON_AXE))), "Axe fits brawler chassis");
        h.succeed();
    }
}
