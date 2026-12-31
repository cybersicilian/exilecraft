package com.cybersicilian.exile_core.multiblock.form;

import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Exercise the real registered legacy recipes, stores and machines before
 * pairing them with fitted installations. A skipped test fails this suite. */
@GameTestHolder("exile_drawing")
@PrefixGameTestTemplate(false)
public final class DrawingTest {
    @GameTest(template="empty",batch="drawing_01",timeoutTicks=300)
    public static void aWeirFormsTrapsAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aWeirFormsTrapsAndUnforms");
        com.cybersicilian.exile_core.fishing.weir.FishWeirGameTest.aWeirFormsTrapsAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_02",timeoutTicks=300)
    public static void aParlourFormsMilksAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aParlourFormsMilksAndUnforms");
        com.cybersicilian.exile_core.food.husbandry.parlour.MilkingParlourGameTest.aParlourFormsMilksAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_03",timeoutTicks=300)
    public static void anAbattoirFormsButchersAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING anAbattoirFormsButchersAndUnforms");
        com.cybersicilian.exile_core.food.husbandry.abattoir.AbattoirGameTest.anAbattoirFormsButchersAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_04",timeoutTicks=300)
    public static void aBoreFormsCutsByLensAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aBoreFormsCutsByLensAndUnforms");
        com.cybersicilian.exile_core.geo.bore.DeepBoreGameTest.aBoreFormsCutsByLensAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_05",timeoutTicks=300)
    public static void aGantryFormsReapsResowsAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aGantryFormsReapsResowsAndUnforms");
        com.cybersicilian.exile_core.soil.gantry.FieldGantryGameTest.aGantryFormsReapsResowsAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_06",timeoutTicks=300)
    public static void theGantryWorksOtherCropKinds(GameTestHelper h) {
        System.out.println("M3845-DRAWING theGantryWorksOtherCropKinds");
        com.cybersicilian.exile_core.soil.gantry.FieldGantryGameTest.theGantryWorksOtherCropKinds(h);
    }
    @GameTest(template="empty",batch="drawing_07",timeoutTicks=300)
    public static void aChamberFormsCuresAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aChamberFormsCuresAndUnforms");
        com.cybersicilian.exile_core.food.larder.CuringChamberGameTest.aChamberFormsCuresAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_08",timeoutTicks=300)
    public static void aBeesSampleForgetsItsFlower(GameTestHelper h) {
        System.out.println("M3845-DRAWING aBeesSampleForgetsItsFlower");
        com.cybersicilian.exile_core.critters.vat.CloningVatGameTest.aBeesSampleForgetsItsFlower(h);
    }
    @GameTest(template="empty",batch="drawing_09",timeoutTicks=300)
    public static void aVatFormsGrowsACalfAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aVatFormsGrowsACalfAndUnforms");
        com.cybersicilian.exile_core.critters.vat.CloningVatGameTest.aVatFormsGrowsACalfAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_10",timeoutTicks=300)
    public static void aGreatCauldronFormsBrewsATripleBatchAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aGreatCauldronFormsBrewsATripleBatchAndUnforms");
        com.cybersicilian.exile_core.alchemy.GreatCauldronGameTest.aGreatCauldronFormsBrewsATripleBatchAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_11",timeoutTicks=300)
    public static void aLineFormsCuresLatexIntoPlasticAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aLineFormsCuresLatexIntoPlasticAndUnforms");
        com.cybersicilian.exile_core.latex.LatexWorksGameTest.aLineFormsCuresLatexIntoPlasticAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_12",timeoutTicks=300)
    public static void aDigesterFormsRotsAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aDigesterFormsRotsAndUnforms");
        com.cybersicilian.exile_core.power.digester.BiogasDigesterGameTest.aDigesterFormsRotsAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_13",timeoutTicks=300)
    public static void aReclaimerFormsPressesAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aReclaimerFormsPressesAndUnforms");
        com.cybersicilian.exile_core.soil.reclaimer.ReclaimerGameTest.aReclaimerFormsPressesAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_14",timeoutTicks=300)
    public static void aSiloFormsHoldsAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aSiloFormsHoldsAndUnforms");
        com.cybersicilian.exile_core.food.silo.GrainSiloGameTest.aSiloFormsHoldsAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_15",timeoutTicks=300)
    public static void aStokedGreenhouseGrowsThroughFrost(GameTestHelper h) {
        System.out.println("M3845-DRAWING aStokedGreenhouseGrowsThroughFrost");
        com.cybersicilian.exile_core.greenhouse.GreenhouseGameTest.aStokedGreenhouseGrowsThroughFrost(h);
    }
    @GameTest(template="empty",batch="drawing_18",timeoutTicks=300)
    public static void aSpringHouseFormsSeepsAndUnforms(GameTestHelper h) {
        System.out.println("M3845-DRAWING aSpringHouseFormsSeepsAndUnforms");
        com.cybersicilian.exile_core.world.capture.SpringHouseGameTest.aSpringHouseFormsSeepsAndUnforms(h);
    }
    @GameTest(template="empty",batch="drawing_19",timeoutTicks=300)
    public static void aDaylightBreederTurnsLithiumIntoTritium(GameTestHelper h) {
        System.out.println("M3845-DRAWING aDaylightBreederTurnsLithiumIntoTritium");
        com.cybersicilian.exile_core.power.fusion.FusionGameTest.aDaylightBreederTurnsLithiumIntoTritium(h);
    }
    @GameTest(template="empty",batch="drawing_20",timeoutTicks=300)
    public static void aFusionReactorNeedsTheBeamAndTritiumToLight(GameTestHelper h) {
        System.out.println("M3845-DRAWING aFusionReactorNeedsTheBeamAndTritiumToLight");
        com.cybersicilian.exile_core.power.fusion.FusionGameTest.aFusionReactorNeedsTheBeamAndTritiumToLight(h);
    }
}
